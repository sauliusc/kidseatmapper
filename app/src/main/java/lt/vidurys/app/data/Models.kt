package lt.vidurys.app.data

import lt.vidurys.core.KidStats
import lt.vidurys.core.QueueMode

/*
 * Firestore struktūra:
 *
 * users/{uid}                         { familyId }
 * invites/{CODE}                      { familyId }
 * families/{fid}                      { name, inviteCode, adminUids[], order[], mode, toleranceMin, tripNotifications, active{...}|null, activeFront{...}|null }
 * families/{fid}/members/{uid}        { name, emoji, role: "kid"|"admin", totalSeconds, sessions, lastSatAt }
 * families/{fid}/sessions/{autoId}    { uid, startedAt, endedAt, seconds, source, note, seat? (nėra = MIDDLE) }
 */

enum class Role { KID, ADMIN }

/**
 * Sėdynė, kurios laikas skaičiuojamas. Vidurio ir priekio statistikos visiškai atskiros.
 * Vidurio laukų vardai – istoriniai (be priešdėlio), kad tiktų esami duomenys.
 */
enum class Seat(
    val activeField: String,
    val totalField: String,
    val countField: String,
    val lastField: String,
) {
    MIDDLE("active", "totalSeconds", "sessions", "lastSatAt"),
    FRONT("activeFront", "frontTotalSeconds", "frontSessions", "frontLastSatAt"),
}

/** Iš kur atėjo start/stop – naudinga statistikai ir debug'ui. */
enum class Source { MANUAL, NFC, AUTO, ADMIN, WEBHOOK }

data class ActiveSession(
    val uid: String,
    val startedAtMillis: Long,
    val source: Source,
)

data class Family(
    val id: String,
    val name: String,
    val inviteCode: String,
    val adminUids: List<String>,
    val order: List<String>,
    val mode: QueueMode,
    val toleranceMin: Int,
    /** Važiavimo notifikacijos (aptikus važiavimą). Pagal nutylėjimą išjungtos. */
    val tripNotifications: Boolean = false,
    val active: ActiveSession?,
    val activeFront: ActiveSession? = null,
) {
    fun active(seat: Seat) = if (seat == Seat.FRONT) activeFront else active
}

data class Member(
    val uid: String,
    val name: String,
    val emoji: String,
    val role: Role,
    val totalSeconds: Long,
    val sessions: Int,
    val lastSatAtMillis: Long?,
    val frontTotalSeconds: Long = 0,
    val frontSessions: Int = 0,
    val frontLastSatAtMillis: Long? = null,
) {
    fun toStats(seat: Seat = Seat.MIDDLE) = when (seat) {
        Seat.MIDDLE -> KidStats(uid, totalSeconds, sessions, lastSatAtMillis)
        Seat.FRONT -> KidStats(uid, frontTotalSeconds, frontSessions, frontLastSatAtMillis)
    }
}

data class SeatSession(
    val id: String,
    val uid: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val seconds: Long,
    val source: Source,
    val note: String?,
    val seat: Seat = Seat.MIDDLE,
)
