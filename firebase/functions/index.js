/**
 * Webhook automatiniam fiksavimui iš išorės (Home Assistant + Life360 / HA Companion app, iOS Shortcuts,
 * Tasker, automobilio Bluetooth ir t.t.).
 *
 *   POST https://<region>-<project>.cloudfunctions.net/trip
 *   Header: Authorization: Bearer <WEBHOOK_TOKEN>
 *   Body:   { "familyId": "...", "action": "start" | "stop" }
 *
 * start → pasodina į vidurį tą vaiką, kurio dabar eilė (ta pati logika kaip app'e, core/MiddleSeatQueue.kt)
 * stop  → užbaigia sėdėjimą ir prideda laiką prie sumos.
 *
 * Reikia Firebase Blaze plano (Functions), bet tokiam kiekiui kaina ~0 €.
 * Tokenas: `firebase functions:secrets:set WEBHOOK_TOKEN`
 */
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");

initializeApp();
const db = getFirestore();
const WEBHOOK_TOKEN = defineSecret("WEBHOOK_TOKEN");
const MIN_SESSION_SECONDS = 60;

/** JS kopija core/MiddleSeatQueue.kt logikos (laikyti sinchronizuotą!). */
function nextUp(kids, order, mode, toleranceSeconds) {
  if (kids.length === 0) return null;
  const ids = new Set(kids.map((k) => k.id));
  const known = [...new Set(order.filter((id) => ids.has(id)))];
  const effOrder = known.concat([...ids].filter((id) => !known.includes(id)).sort());
  const idx = (id) => effOrder.indexOf(id);

  if (mode === "ROTATION") {
    const sat = kids.filter((k) => k.lastSatAt != null);
    if (sat.length === 0) return effOrder[0];
    const last = sat.reduce((a, b) => (b.lastSatAt > a.lastSatAt ? b : a));
    return effOrder[(idx(last.id) + 1) % effOrder.length];
  }
  const min = Math.min(...kids.map((k) => k.totalSeconds));
  return kids
    .filter((k) => k.totalSeconds <= min + toleranceSeconds)
    .sort((a, b) =>
      (a.lastSatAt ?? -Infinity) - (b.lastSatAt ?? -Infinity) || idx(a.id) - idx(b.id))[0].id;
}

exports.trip = onRequest({ secrets: [WEBHOOK_TOKEN], region: "europe-west1" }, async (req, res) => {
  if (req.method !== "POST") return res.status(405).send("POST only");
  if (req.get("Authorization") !== `Bearer ${WEBHOOK_TOKEN.value()}`) return res.status(401).send("nope");

  const { familyId, action } = req.body || {};
  if (!familyId || !["start", "stop"].includes(action)) return res.status(400).send("bad body");
  const famRef = db.collection("families").doc(familyId);

  try {
    const result = await db.runTransaction(async (tx) => {
      const fam = await tx.get(famRef);
      if (!fam.exists) throw new Error("no family");
      const f = fam.data();

      if (action === "start") {
        if (f.active) return { status: "already-active", uid: f.active.uid };
        const members = await tx.get(famRef.collection("members").where("role", "==", "kid"));
        const kids = members.docs.map((d) => ({
          id: d.id,
          totalSeconds: d.get("totalSeconds") || 0,
          lastSatAt: d.get("lastSatAt") ? d.get("lastSatAt").toMillis() : null,
        }));
        const uid = nextUp(kids, f.order || [], f.mode || "ROTATION", (f.toleranceMin ?? 10) * 60);
        if (!uid) return { status: "no-kids" };
        tx.update(famRef, { active: { uid, startedAt: Timestamp.now(), source: "WEBHOOK" } });
        return { status: "started", uid };
      }

      // stop
      if (!f.active) return { status: "nothing-active" };
      const now = Timestamp.now();
      const seconds = Math.max(0, Math.floor((now.toMillis() - f.active.startedAt.toMillis()) / 1000));
      tx.update(famRef, { active: null });
      if (seconds < MIN_SESSION_SECONDS) return { status: "too-short", seconds };
      tx.set(famRef.collection("sessions").doc(), {
        uid: f.active.uid, startedAt: f.active.startedAt, endedAt: now,
        seconds, source: f.active.source || "WEBHOOK", note: null,
      });
      tx.update(famRef.collection("members").doc(f.active.uid), {
        totalSeconds: FieldValue.increment(seconds),
        sessions: FieldValue.increment(1),
        lastSatAt: now,
      });
      return { status: "stopped", uid: f.active.uid, seconds };
    });
    res.json(result);
  } catch (e) {
    res.status(500).send(String(e.message || e));
  }
});

module.exports.nextUp = nextUp; // testams
