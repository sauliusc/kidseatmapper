// Firestore taisyklių testai (anti-cheat). Paleidimas: cd firebase/rules-tests && npm ci && npm test
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  deleteField,
  doc,
  getDoc,
  increment,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  writeBatch,
  collection,
} from "firebase/firestore";

const FID = "fam1";
const ADMIN = "tetis";
const EMA = "ema";
const JONAS = "jonas";
const MIN = 60 * 1000;

let env;

before(async () => {
  const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST ?? "127.0.0.1:8080").split(":");
  env = await initializeTestEnvironment({
    projectId: "demo-vidurys",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host, port: Number(port) },
  });
});

after(async () => env?.cleanup());

/** Šeima: admin + 2 vaikai. activeFor / frontFor – kas sėdi viduryje / priekyje ir prieš kiek minučių pradėjo. */
async function seed(activeFor = null, frontFor = null) {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `families/${FID}`), {
      name: "Test", inviteCode: "ABC234", adminUids: [ADMIN], order: [EMA, JONAS],
      mode: "FAIR_TIME", toleranceMin: 10,
      active: activeFor
        ? { uid: activeFor.uid, startedAt: Timestamp.fromMillis(Date.now() - activeFor.minAgo * MIN), source: "MANUAL" }
        : null,
      activeFront: frontFor
        ? { uid: frontFor.uid, startedAt: Timestamp.fromMillis(Date.now() - frontFor.minAgo * MIN), source: "MANUAL" }
        : null,
    });
    const member = (role) => ({ name: "x", emoji: "😎", role, totalSeconds: 0, sessions: 0, lastSatAt: null, joinedWithCode: "ABC234" });
    await setDoc(doc(db, `families/${FID}/members/${ADMIN}`), member("admin"));
    await setDoc(doc(db, `families/${FID}/members/${EMA}`), member("kid"));
    await setDoc(doc(db, `families/${FID}/members/${JONAS}`), member("kid"));
  });
}

const as = (uid) => env.authenticatedContext(uid).firestore();
const fam = (db) => doc(db, `families/${FID}`);
const member = (db, uid) => doc(db, `families/${FID}/members/${uid}`);
const newSession = (db) => doc(collection(db, `families/${FID}/sessions`));

/** Tas pats, ką daro app'o stopSitting transakcija. */
function stopBatch(db, sitter, seconds) {
  const b = writeBatch(db);
  b.update(fam(db), { active: null });
  b.set(newSession(db), {
    uid: sitter, startedAt: Timestamp.now(), endedAt: Timestamp.now(), seconds, source: "MANUAL", note: null,
  });
  b.update(member(db, sitter), { totalSeconds: increment(seconds), sessions: increment(1), lastSatAt: Timestamp.now() });
  return b.commit();
}

/** Tas pats, ką daro app'o stopSitting(FRONT) transakcija. */
function stopFrontBatch(db, sitter, seconds) {
  const b = writeBatch(db);
  b.update(fam(db), { activeFront: null });
  b.set(newSession(db), {
    uid: sitter, startedAt: Timestamp.now(), endedAt: Timestamp.now(), seconds, source: "MANUAL", note: null, seat: "FRONT",
  });
  b.update(member(db, sitter), {
    frontTotalSeconds: increment(seconds), frontSessions: increment(1), frontLastSatAt: Timestamp.now(),
  });
  return b.commit();
}

const startFront = (uid) => ({ activeFront: { uid, startedAt: serverTimestamp(), source: "MANUAL" } });

describe("pradėti sėdėjimą", () => {
  beforeEach(() => seed());

  test("vaikas gali pasodinti save, kai niekas nesėdi", async () => {
    await assertSucceeds(updateDoc(fam(as(EMA)), { active: { uid: EMA, startedAt: serverTimestamp(), source: "MANUAL" } }));
  });

  test("vaikas negali pasodinti kito", async () => {
    await assertFails(updateDoc(fam(as(EMA)), { active: { uid: JONAS, startedAt: serverTimestamp(), source: "MANUAL" } }));
  });

  test("vaikas negali nurodyti senos pradžios (pasipūsti laiko)", async () => {
    await assertFails(updateDoc(fam(as(EMA)), {
      active: { uid: EMA, startedAt: Timestamp.fromMillis(Date.now() - 120 * MIN), source: "MANUAL" },
    }));
  });

  test("vaikas negali keisti kitų šeimos laukų", async () => {
    await assertFails(updateDoc(fam(as(EMA)), { mode: "ROTATION" }));
  });

  test("vaikas negali įjungti / išjungti važiavimo notifikacijų", async () => {
    await assertFails(updateDoc(fam(as(EMA)), { tripNotifications: false }));
  });

  test("admin gali įjungti / išjungti važiavimo notifikacijas", async () => {
    await assertSucceeds(updateDoc(fam(as(ADMIN)), { tripNotifications: true }));
  });
});

describe("kol sėdi kitas", () => {
  beforeEach(() => seed({ uid: EMA, minAgo: 30 }));

  test("kitas vaikas negali perimti sėdėjimo", async () => {
    await assertFails(updateDoc(fam(as(JONAS)), { active: { uid: JONAS, startedAt: serverTimestamp(), source: "MANUAL" } }));
  });

  test("kitas vaikas negali sustabdyti / atšaukti", async () => {
    await assertFails(updateDoc(fam(as(JONAS)), { active: null }));
  });

  test("kitas vaikas negali įrašyti sėdinčiojo sesijos ir statistikos", async () => {
    await assertFails(stopBatch(as(JONAS), EMA, 30 * 60));
  });

  test("sėdintis gali sustabdyti savo sėdėjimą ir gauti išsėdėtą laiką", async () => {
    await assertSucceeds(stopBatch(as(EMA), EMA, 30 * 60));
    let m;
    await env.withSecurityRulesDisabled(async (ctx) => { m = (await getDoc(member(ctx.firestore(), EMA))).data(); });
    if (m.totalSeconds !== 30 * 60 || m.sessions !== 1) throw new Error(`netikėta statistika ${JSON.stringify(m)}`);
  });

  test("sėdintis gali atšaukti savo sėdėjimą (be įskaitymo)", async () => {
    await assertSucceeds(updateDoc(fam(as(EMA)), { active: null }));
  });

  test("sėdintis negali prisirašyti daugiau, nei išsėdėjo", async () => {
    await assertFails(stopBatch(as(EMA), EMA, 3 * 60 * 60));
  });

  test("telefono laikrodžio paklaida iki 10 min leidžiama", async () => {
    await assertSucceeds(stopBatch(as(EMA), EMA, 38 * 60));
  });

  test("admin gali sustabdyti vaiko sėdėjimą", async () => {
    await assertSucceeds(stopBatch(as(ADMIN), EMA, 30 * 60));
  });
});

describe("statistika ir sesijos be sėdėjimo", () => {
  beforeEach(() => seed());

  test("vaikas negali pasididinti savo laiko", async () => {
    await assertFails(updateDoc(member(as(EMA), EMA), { totalSeconds: increment(3600), sessions: increment(1) }));
  });

  test("vaikas negali keisti kito vaiko statistikos", async () => {
    await assertFails(updateDoc(member(as(EMA), JONAS), { totalSeconds: increment(3600) }));
  });

  test("vaikas negali sukurti sesijos be sėdėjimo", async () => {
    await assertFails(setDoc(newSession(as(EMA)), {
      uid: EMA, startedAt: Timestamp.now(), endedAt: Timestamp.now(), seconds: 600, source: "MANUAL", note: null,
    }));
  });

  test("vaikas negali pasikeisti rolės į admin", async () => {
    await assertFails(updateDoc(member(as(EMA), EMA), { role: "admin" }));
  });

  test("admin gali pridėti įrašą rankiniu būdu ir pataisyti statistiką", async () => {
    const db = as(ADMIN);
    const b = writeBatch(db);
    b.set(newSession(db), {
      uid: EMA, startedAt: Timestamp.now(), endedAt: Timestamp.now(), seconds: 3600, source: "ADMIN", note: "pamiršo",
    });
    b.update(member(db, EMA), { totalSeconds: increment(3600), sessions: increment(1) });
    await assertSucceeds(b.commit());
  });

  test("admin gali nunulinti statistiką", async () => {
    await assertSucceeds(updateDoc(member(as(ADMIN), EMA), { totalSeconds: 0, sessions: 0, lastSatAt: deleteField() }));
  });
});

describe("priekio karalius 👑", () => {
  test("vaikas gali sėsti priekyje, kai priekis laisvas", async () => {
    await seed();
    await assertSucceeds(updateDoc(fam(as(EMA)), startFront(EMA)));
  });

  test("vienas viduryje, kitas priekyje – galima", async () => {
    await seed({ uid: EMA, minAgo: 5 });
    await assertSucceeds(updateDoc(fam(as(JONAS)), startFront(JONAS)));
  });

  test("negalima sėsti priekyje, jei pats sėdi viduryje", async () => {
    await seed({ uid: EMA, minAgo: 5 });
    await assertFails(updateDoc(fam(as(EMA)), startFront(EMA)));
  });

  test("negalima sėsti viduryje, jei pats sėdi priekyje", async () => {
    await seed(null, { uid: EMA, minAgo: 5 });
    await assertFails(updateDoc(fam(as(EMA)), { active: { uid: EMA, startedAt: serverTimestamp(), source: "MANUAL" } }));
  });

  test("kitas vaikas negali perimti ar sustabdyti priekio", async () => {
    await seed(null, { uid: EMA, minAgo: 30 });
    await assertFails(updateDoc(fam(as(JONAS)), startFront(JONAS)));
    await assertFails(updateDoc(fam(as(JONAS)), { activeFront: null }));
    await assertFails(stopFrontBatch(as(JONAS), EMA, 30 * 60));
  });

  test("sėdintis priekyje sustabdo ir gauna PRIEKIO laiką (vidurio nepaliečia)", async () => {
    await seed(null, { uid: EMA, minAgo: 30 });
    await assertSucceeds(stopFrontBatch(as(EMA), EMA, 30 * 60));
    let m;
    await env.withSecurityRulesDisabled(async (ctx) => { m = (await getDoc(member(ctx.firestore(), EMA))).data(); });
    if (m.frontTotalSeconds !== 30 * 60 || m.frontSessions !== 1 || m.totalSeconds !== 0 || m.sessions !== 0) {
      throw new Error(`netikėta statistika ${JSON.stringify(m)}`);
    }
  });

  test("stabdant priekį negalima prisirašyti VIDURIO laiko", async () => {
    await seed(null, { uid: EMA, minAgo: 30 });
    const db = as(EMA);
    const b = writeBatch(db);
    b.update(fam(db), { activeFront: null });
    b.update(member(db, EMA), { totalSeconds: increment(1800), sessions: increment(1), lastSatAt: Timestamp.now() });
    await assertFails(b.commit());
  });

  test("negalima prisirašyti daugiau, nei išsėdėta priekyje", async () => {
    await seed(null, { uid: EMA, minAgo: 30 });
    await assertFails(stopFrontBatch(as(EMA), EMA, 3 * 60 * 60));
  });

  test("admin gali sustabdyti kito priekį", async () => {
    await seed(null, { uid: EMA, minAgo: 30 });
    await assertSucceeds(stopFrontBatch(as(ADMIN), EMA, 30 * 60));
  });
});
