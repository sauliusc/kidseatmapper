package lt.vidurys.core

import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** Vienas sėdėjimo įrašas statistikai. */
data class SitRecord(val kidId: String, val startedAtMillis: Long, val seconds: Long)

/** Vieno vaiko statistika (vienai sėdynei – viduriui arba priekiui). */
data class KidSitStats(
    val kidId: String,
    val times: Int = 0,
    val totalSeconds: Long = 0,
    val longestSeconds: Long = 0,
    val weekTimes: Int = 0,
    val weekSeconds: Long = 0,
    val monthTimes: Int = 0,
    val monthSeconds: Long = 0,
    val lastAtMillis: Long? = null,
) {
    val averageSeconds: Long get() = if (times == 0) 0 else totalSeconds / times
}

/** Šeimos rekordai. */
data class FamilyRecords(
    /** Ilgiausias vienas sėdėjimas. */
    val longest: SitRecord?,
    /** Kas sėdėjo daugiausia kartų (id, kartai). Lygiosios → null (nėra vieno rekordininko). */
    val mostTimes: Pair<String, Int>?,
    val totalTimes: Int,
    val totalSeconds: Long,
)

/**
 * Statistika iš sėdėjimų istorijos. Įskaitomi tik tikri sėdėjimai (seconds > 0) –
 * admin baudos (-15 min) į „kartus“ neįeina.
 */
object SeatStatistics {

    fun perKid(records: List<SitRecord>, kidIds: List<String>, now: ZonedDateTime): Map<String, KidSitStats> {
        val weekStart = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(now.zone).toInstant().toEpochMilli()
        val monthStart = now.toLocalDate().withDayOfMonth(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val real = records.filter { it.seconds > 0 }
        return kidIds.associateWith { id ->
            val mine = real.filter { it.kidId == id }
            val week = mine.filter { it.startedAtMillis >= weekStart }
            val month = mine.filter { it.startedAtMillis >= monthStart }
            KidSitStats(
                kidId = id,
                times = mine.size,
                totalSeconds = mine.sumOf { it.seconds },
                longestSeconds = mine.maxOfOrNull { it.seconds } ?: 0,
                weekTimes = week.size,
                weekSeconds = week.sumOf { it.seconds },
                monthTimes = month.size,
                monthSeconds = month.sumOf { it.seconds },
                lastAtMillis = mine.maxOfOrNull { it.startedAtMillis + it.seconds * 1000 },
            )
        }
    }

    fun records(records: List<SitRecord>, kidIds: List<String>): FamilyRecords {
        val real = records.filter { it.seconds > 0 && it.kidId in kidIds }
        val counts = real.groupingBy { it.kidId }.eachCount()
        val top = counts.maxOfOrNull { it.value }
        val leaders = counts.filterValues { it == top }
        return FamilyRecords(
            longest = real.maxByOrNull { it.seconds },
            mostTimes = leaders.entries.singleOrNull()?.toPair(),
            totalTimes = real.size,
            totalSeconds = real.sumOf { it.seconds },
        )
    }
}
