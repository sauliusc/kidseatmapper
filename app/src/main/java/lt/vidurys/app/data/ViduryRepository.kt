package lt.vidurys.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import lt.vidurys.core.QueueMode
import java.util.Date

/** Visas darbas su Firebase vienoje vietoje. */
object ViduryRepository {

    /** Trumpiausias sėdėjimas, kuris įskaitomas (apsauga nuo atsitiktinių paspaudimų). */
    const val MIN_SESSION_SECONDS = 60L

    private val auth get() = Firebase.auth
    private val db get() = Firebase.firestore

    val currentUid: String? get() = auth.currentUser?.uid

    // ------------------------------------------------------------------ Auth

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun signUp(email: String, password: String) {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    fun signOut() = auth.signOut()

    /** Slaptažodžio keitimas: Firebase reikalauja neseniai patvirtinti tapatybę dabartiniu slaptažodžiu. */
    suspend fun changePassword(current: String, new: String) {
        val user = auth.currentUser ?: error("Neprisijungęs 🤷")
        val email = user.email ?: error("Paskyra be el. pašto 🤷")
        try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, current)).await()
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            throw IllegalArgumentException("Neteisingas dabartinis slaptažodis 🙅")
        }
        user.updatePassword(new).await()
    }

    /** Slaptažodžio atkūrimo laiškas (lietuviškai). Firebase neatskleidžia, ar paskyra egzistuoja. */
    suspend fun sendPasswordReset(email: String) {
        auth.setLanguageCode("lt")
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    suspend fun myFamilyId(): String? =
        currentUid?.let { db.collection("users").document(it).get().await().getString("familyId") }

    // ------------------------------------------------------------------ Šeima

    /** Admin (tėtis/mama) sukuria šeimą ir gauna kvietimo kodą vaikams. */
    suspend fun createFamily(familyName: String, adminName: String): String {
        val uid = requireNotNull(currentUid)
        val code = generateCode()
        val famRef = db.collection("families").document()
        db.runBatch { b ->
            b.set(
                famRef, mapOf(
                    "name" to familyName,
                    "inviteCode" to code,
                    "adminUids" to listOf(uid),
                    "order" to emptyList<String>(),
                    "mode" to QueueMode.ROTATION.name,
                    "toleranceMin" to 10,
                    "active" to null,
                )
            )
            b.set(db.collection("invites").document(code), mapOf("familyId" to famRef.id))
            b.set(famRef.collection("members").document(uid), memberMap(adminName, "🛡️", Role.ADMIN, code))
            b.set(db.collection("users").document(uid), mapOf("familyId" to famRef.id))
        }.await()
        return famRef.id
    }

    /** Vaikas įveda kodą iš admino. */
    suspend fun joinFamily(code: String, name: String, emoji: String): String {
        val uid = requireNotNull(currentUid)
        val normalized = code.trim().uppercase()
        val familyId = db.collection("invites").document(normalized).get().await().getString("familyId")
            ?: error("Kodas negalioja, bro 🤨")
        val famRef = db.collection("families").document(familyId)
        db.runBatch { b ->
            b.set(famRef.collection("members").document(uid), memberMap(name, emoji, Role.KID, normalized))
            b.set(db.collection("users").document(uid), mapOf("familyId" to familyId))
        }.await()
        return familyId
    }

    private fun memberMap(name: String, emoji: String, role: Role, code: String) = mapOf(
        "name" to name.trim(),
        "emoji" to emoji,
        "role" to role.name.lowercase(),
        "totalSeconds" to 0L,
        "sessions" to 0,
        "lastSatAt" to null,
        "joinedWithCode" to code,
    )

    private fun generateCode(): String {
        val alphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet.random() }.joinToString("")
    }

    // ------------------------------------------------------------------ Stebėjimas (realtime)

    fun observeFamily(familyId: String): Flow<Family?> = callbackFlow {
        val reg = db.collection("families").document(familyId).addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.toFamily())
        }
        awaitClose { reg.remove() }
    }

    fun observeMembers(familyId: String): Flow<List<Member>> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("members")
            .addSnapshotListener { snap, err ->
                if (err != null) { close(err); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toMember() }.orEmpty())
            }
        awaitClose { reg.remove() }
    }

    fun observeSessions(familyId: String, limit: Long = 1000): Flow<List<SeatSession>> = callbackFlow {
        val reg = db.collection("families").document(familyId).collection("sessions")
            .orderBy("endedAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { close(err); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toSession() }.orEmpty())
            }
        awaitClose { reg.remove() }
    }

    // ------------------------------------------------------------------ Sėdėjimas

    /** Pradėti sėdėjimą viduryje. Jei kažkas jau sėdi – klaida. */
    private fun seatWord(seat: Seat) = if (seat == Seat.FRONT) "priekyje" else "viduryje"

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.activeMap(seat: Seat) = get(seat.activeField) as? Map<String, Any?>

    /** Pradėti sėdėjimą. Jei toje sėdynėje kažkas sėdi arba aš sėdžiu kitoje – klaida. */
    suspend fun startSitting(familyId: String, uid: String, source: Source, seat: Seat = Seat.MIDDLE) {
        val famRef = db.collection("families").document(familyId)
        val other = if (seat == Seat.FRONT) Seat.MIDDLE else Seat.FRONT
        db.runTransaction { tx ->
            val fam = tx.get(famRef)
            if (fam.activeMap(seat) != null) error("Kažkas jau sėdi ${seatWord(seat)} 👀")
            if (fam.activeMap(other)?.get("uid") == uid) error("Tu jau sėdi ${seatWord(other)} – pirma sustabdyk 🤨")
            tx.update(
                famRef, seat.activeField, mapOf(
                    "uid" to uid,
                    // Serverio laikas – taisyklės tikrina, kad pradžia būtų „dabar“ (anti-cheat)
                    "startedAt" to FieldValue.serverTimestamp(),
                    "source" to source.name,
                )
            )
        }.await()
    }

    /**
     * Baigti sėdėjimą: įrašom sesiją, pridedam laiką prie tos sėdynės sumos, nuimam aktyvų sėdėjimą.
     * @return kiek sekundžių įskaityta (0 – jei per trumpa ir atmesta).
     */
    suspend fun stopSitting(familyId: String, seat: Seat = Seat.MIDDLE): Long {
        val famRef = db.collection("families").document(familyId)
        return db.runTransaction { tx ->
            val fam = tx.get(famRef)
            val active = fam.activeMap(seat) ?: return@runTransaction 0L
            val uid = active["uid"] as String
            val started = (active["startedAt"] as Timestamp).toDate()
            val now = Timestamp.now()
            val seconds = ((now.toDate().time - started.time) / 1000).coerceAtLeast(0)
            val memberRef = famRef.collection("members").document(uid)
            tx.get(memberRef) // transakcijoje visi read'ai turi būti prieš write'us

            tx.update(famRef, seat.activeField, null)
            if (seconds < MIN_SESSION_SECONDS) return@runTransaction 0L

            tx.set(
                famRef.collection("sessions").document(), mapOf(
                    "uid" to uid,
                    "startedAt" to Timestamp(started),
                    "endedAt" to now,
                    "seconds" to seconds,
                    "source" to (active["source"] ?: Source.MANUAL.name),
                    "note" to null,
                    "seat" to seat.name,
                )
            )
            tx.update(
                memberRef, mapOf(
                    seat.totalField to FieldValue.increment(seconds),
                    seat.countField to FieldValue.increment(1),
                    seat.lastField to now,
                )
            )
            seconds
        }.await()
    }

    /** Kas šiuo metu sėdi viduryje (null – niekas). */
    suspend fun activeSitter(familyId: String): String? {
        val fam = db.collection("families").document(familyId).get().await()
        @Suppress("UNCHECKED_CAST")
        return (fam.get("active") as? Map<String, Any?>)?.get("uid") as? String
    }

    /** Atšaukti einamą sėdėjimą be įskaitymo (pvz. netyčia paspaudė). */
    suspend fun cancelSitting(familyId: String, seat: Seat = Seat.MIDDLE) {
        db.collection("families").document(familyId).update(seat.activeField, null).await()
    }

    // ------------------------------------------------------------------ Admin

    suspend fun setMode(familyId: String, mode: QueueMode) {
        db.collection("families").document(familyId).update("mode", mode.name).await()
    }

    suspend fun setTolerance(familyId: String, minutes: Int) {
        db.collection("families").document(familyId).update("toleranceMin", minutes).await()
    }

    suspend fun setTripNotifications(familyId: String, enabled: Boolean) {
        db.collection("families").document(familyId).update("tripNotifications", enabled).await()
    }

    /** Fono receiver'iui: ar šeimoje įjungtos važiavimo notifikacijos ir kas dabar sėdi. */
    suspend fun tripState(familyId: String): Pair<Boolean, String?> {
        val fam = db.collection("families").document(familyId).get().await()
        @Suppress("UNCHECKED_CAST")
        val sitter = (fam.get("active") as? Map<String, Any?>)?.get("uid") as? String
        return (fam.getBoolean("tripNotifications") ?: false) to sitter
    }

    suspend fun setOrder(familyId: String, order: List<String>) {
        db.collection("families").document(familyId).update("order", order).await()
    }

    /**
     * Rankinė korekcija (bonusas / bauda): teigiamas – prideda, neigiamas – atima laiko.
     */
    suspend fun addManualSession(familyId: String, uid: String, seconds: Long, note: String) {
        val famRef = db.collection("families").document(familyId)
        val now = Timestamp.now()
        db.runBatch { b ->
            b.set(
                famRef.collection("sessions").document(), mapOf(
                    "uid" to uid,
                    "startedAt" to Timestamp(Date(now.toDate().time - seconds.coerceAtLeast(0) * 1000)),
                    "endedAt" to now,
                    "seconds" to seconds,
                    "source" to Source.ADMIN.name,
                    "note" to note,
                )
            )
            val update = mutableMapOf<String, Any>("totalSeconds" to FieldValue.increment(seconds))
            if (seconds > 0) {
                update["sessions"] = FieldValue.increment(1)
                update["lastSatAt"] = now
            }
            b.update(famRef.collection("members").document(uid), update)
        }.await()
    }

    /**
     * Admin sukuria (original == null) arba pataiso įrašą. Narių statistika pakoreguojama
     * toje pačioje transakcijoje: atimamas senas įrašas, pridedamas naujas
     * (gali keistis ir vaikas, ir sėdynė).
     */
    suspend fun saveSession(
        familyId: String,
        original: SeatSession?,
        uid: String,
        startedAtMillis: Long,
        seconds: Long,
        note: String?,
        seat: Seat = Seat.MIDDLE,
    ) {
        require(seconds > 0) { "Trukmė turi būti teigiama" }
        val famRef = db.collection("families").document(familyId)
        val sessions = famRef.collection("sessions")
        val ref = original?.let { sessions.document(it.id) } ?: sessions.document()
        val endMillis = startedAtMillis + seconds * 1000
        db.runTransaction { tx ->
            val uids = listOfNotNull(original?.uid, uid).distinct()
            val snaps = uids.associateWith { tx.get(famRef.collection("members").document(it)) }
            if (snaps.getValue(uid).exists().not()) error("Toks narys nebeegzistuoja 🤷")

            // (narys, sėdynė) → pokytis
            val deltaSeconds = mutableMapOf<Pair<String, Seat>, Long>()
            val deltaCount = mutableMapOf<Pair<String, Seat>, Long>()
            original?.let {
                val k = it.uid to it.seat
                deltaSeconds[k] = (deltaSeconds[k] ?: 0) - it.seconds
                if (it.seconds > 0) deltaCount[k] = (deltaCount[k] ?: 0) - 1
            }
            val newKey = uid to seat
            deltaSeconds[newKey] = (deltaSeconds[newKey] ?: 0) + seconds
            deltaCount[newKey] = (deltaCount[newKey] ?: 0) + 1

            tx.set(
                ref, mapOf(
                    "uid" to uid,
                    "startedAt" to Timestamp(Date(startedAtMillis)),
                    "endedAt" to Timestamp(Date(endMillis)),
                    "seconds" to seconds,
                    "source" to (original?.source ?: Source.ADMIN).name,
                    "note" to note?.takeIf { it.isNotBlank() },
                    "seat" to seat.name,
                    "editedAt" to Timestamp.now(),
                )
            )
            uids.forEach { u ->
                val snap = snaps.getValue(u)
                if (!snap.exists()) return@forEach // išmestas narys – jo statistikos nebėra
                val upd = mutableMapOf<String, Any>()
                Seat.entries.forEach { st ->
                    val k = u to st
                    if (k !in deltaSeconds && k !in deltaCount) return@forEach
                    upd[st.totalField] = FieldValue.increment(deltaSeconds[k] ?: 0)
                    upd[st.countField] = FieldValue.increment(deltaCount[k] ?: 0)
                    if (k == newKey) {
                        val last = snap.getTimestamp(st.lastField)?.toDate()?.time ?: 0
                        if (endMillis > last) upd[st.lastField] = Timestamp(Date(endMillis))
                    }
                }
                if (upd.isNotEmpty()) tx.update(snap.reference, upd)
            }
        }.await()
    }

    suspend fun deleteSession(familyId: String, session: SeatSession) {
        val famRef = db.collection("families").document(familyId)
        val memberRef = famRef.collection("members").document(session.uid)
        db.runTransaction { tx ->
            val member = tx.get(memberRef)
            tx.delete(famRef.collection("sessions").document(session.id))
            // Išmesto nario įrašą galima ištrinti – jo statistikos nebėra
            if (member.exists()) {
                val update = mutableMapOf<String, Any>(session.seat.totalField to FieldValue.increment(-session.seconds))
                if (session.seconds > 0) update[session.seat.countField] = FieldValue.increment(-1)
                tx.update(memberRef, update)
            }
        }.await()
    }

    /** Naujas sezonas – visiems nuliai (sesijų istorija lieka). */
    suspend fun resetTotals(familyId: String, kidUids: List<String>) {
        val famRef = db.collection("families").document(familyId)
        db.runBatch { b ->
            kidUids.forEach {
                b.update(
                    famRef.collection("members").document(it),
                    Seat.entries.flatMap { st -> listOf(st.totalField to 0L, st.countField to 0, st.lastField to null) }.toMap()
                )
            }
        }.await()
    }

    /**
     * Admin išmeta vaiką: narys ištrinamas, išimamas iš sekos, o jei tuo metu sėdi viduryje –
     * sėdėjimas atšaukiamas. Sesijų istorija lieka.
     */
    suspend fun removeMember(familyId: String, uid: String) {
        val famRef = db.collection("families").document(familyId)
        db.runTransaction { tx ->
            val fam = tx.get(famRef)
            @Suppress("UNCHECKED_CAST")
            val updates = mutableMapOf<String, Any?>("order" to FieldValue.arrayRemove(uid))
            Seat.entries.forEach { st ->
                if ((fam.get(st.activeField) as? Map<String, Any?>)?.get("uid") == uid) updates[st.activeField] = null
            }
            tx.update(famRef, updates)
            tx.delete(famRef.collection("members").document(uid))
        }.await()
    }

    /** Naujas kvietimo kodas; senas nebegalioja (išmestas narys su juo nebegrįš). */
    suspend fun regenerateInviteCode(familyId: String): String {
        val famRef = db.collection("families").document(familyId)
        val old = famRef.get().await().getString("inviteCode")
        val code = generateCode()
        db.runBatch { b ->
            b.set(db.collection("invites").document(code), mapOf("familyId" to familyId))
            b.update(famRef, "inviteCode", code)
            if (!old.isNullOrBlank() && old != code) b.delete(db.collection("invites").document(old))
        }.await()
        return code
    }

    /**
     * Ar dar esu šeimos narys – tikrinama serveryje.
     * @return false – nebe narys, true – narys, null – nežinoma (pvz. nėra interneto).
     */
    suspend fun membershipOnServer(familyId: String): Boolean? {
        val uid = currentUid ?: return false
        return try {
            db.collection("families").document(familyId).collection("members").document(uid)
                .get(com.google.firebase.firestore.Source.SERVER).await().exists()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false else null
        }
    }

    /** Pamiršti šeimą (po išmetimo) – kitą kartą rodomas „prisijungti prie šeimos“ ekranas. */
    suspend fun forgetFamily() {
        val uid = currentUid ?: return
        db.collection("users").document(uid).set(mapOf("familyId" to null)).await()
    }

    // ------------------------------------------------------------------ Mapping

    private fun DocumentSnapshot.toFamily(): Family? {
        if (!exists()) return null
        fun activeOf(seat: Seat) = activeMap(seat)?.let {
            ActiveSession(
                uid = it["uid"] as String,
                startedAtMillis = (it["startedAt"] as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis(),
                source = runCatching { Source.valueOf(it["source"] as String) }.getOrDefault(Source.MANUAL),
            )
        }
        @Suppress("UNCHECKED_CAST")
        return Family(
            id = id,
            name = getString("name").orEmpty(),
            inviteCode = getString("inviteCode").orEmpty(),
            adminUids = (get("adminUids") as? List<String>).orEmpty(),
            order = (get("order") as? List<String>).orEmpty(),
            mode = runCatching { QueueMode.valueOf(getString("mode")!!) }.getOrDefault(QueueMode.ROTATION),
            toleranceMin = getLong("toleranceMin")?.toInt() ?: 10,
            tripNotifications = getBoolean("tripNotifications") ?: false,
            active = activeOf(Seat.MIDDLE),
            activeFront = activeOf(Seat.FRONT),
        )
    }

    private fun DocumentSnapshot.toMember(): Member? {
        if (!exists()) return null
        return Member(
            uid = id,
            name = getString("name").orEmpty(),
            emoji = getString("emoji") ?: "😎",
            role = if (getString("role") == "admin") Role.ADMIN else Role.KID,
            totalSeconds = getLong("totalSeconds") ?: 0,
            sessions = getLong("sessions")?.toInt() ?: 0,
            lastSatAtMillis = getTimestamp("lastSatAt")?.toDate()?.time,
            frontTotalSeconds = getLong("frontTotalSeconds") ?: 0,
            frontSessions = getLong("frontSessions")?.toInt() ?: 0,
            frontLastSatAtMillis = getTimestamp("frontLastSatAt")?.toDate()?.time,
        )
    }

    private fun DocumentSnapshot.toSession(): SeatSession? {
        if (!exists()) return null
        return SeatSession(
            id = id,
            uid = getString("uid") ?: return null,
            startedAtMillis = getTimestamp("startedAt")?.toDate()?.time ?: 0,
            endedAtMillis = getTimestamp("endedAt")?.toDate()?.time ?: 0,
            seconds = getLong("seconds") ?: 0,
            source = runCatching { Source.valueOf(getString("source")!!) }.getOrDefault(Source.MANUAL),
            note = getString("note"),
            seat = if (getString("seat") == Seat.FRONT.name) Seat.FRONT else Seat.MIDDLE,
        )
    }
}
