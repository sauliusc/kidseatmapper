package lt.vidurys.app.data

import lt.vidurys.core.KidStats
import lt.vidurys.core.QueueMode

/*
 * Firestore struktūra:
 *
 * users/{uid}                         { familyId }
 * invites/{CODE}                      { familyId }
 * families/{fid}                      { name, inviteCode, adminUids[], order[], mode, toleranceMin, active{...}|null }
 * families/{fid}/members/{uid}        { name, emoji, role: "kid"|"admin", totalSeconds, sessions, lastSatAt }
 * families/{fid}/sessions/{autoId}    { uid, startedAt, endedAt, seconds, source, note }
 */

enum class Role { KID, ADMIN }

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
    val active: ActiveSession?,
)

data class Member(
    val uid: String,
    val name: String,
    val emoji: String,
    val role: Role,
    val totalSeconds: Long,
    val sessions: Int,
    val lastSatAtMillis: Long?,
) {
    fun toStats() = KidStats(uid, totalSeconds, sessions, lastSatAtMillis)
}

data class SeatSession(
    val id: String,
    val uid: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val seconds: Long,
    val source: Source,
    val note: String?,
)
