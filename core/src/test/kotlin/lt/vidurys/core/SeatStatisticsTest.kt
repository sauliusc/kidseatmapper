package lt.vidurys.core

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeatStatisticsTest {
    private val zone = ZoneId.of("Europe/Vilnius")
    // 2026-12-05 – šeštadienis; savaitė prasideda 2026-11-30 (Pr), mėnuo – 2026-12-01
    private val now = ZonedDateTime.of(LocalDateTime.of(2026, 12, 5, 18, 0), zone)
    private fun at(y: Int, m: Int, d: Int, h: Int = 12) =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, 0), zone).toInstant().toEpochMilli()

    private val records = listOf(
        SitRecord("ema", at(2026, 11, 20), 3 * 3600),   // praeitas mėnuo
        SitRecord("ema", at(2026, 11, 30, 8), 1800),     // šios savaitės pirmadienis (bet lapkritis)
        SitRecord("ema", at(2026, 12, 4), 5400),         // penktadienis
        SitRecord("ema", at(2026, 12, 5), -900),         // admin bauda – ne „kartas“
        SitRecord("jonas", at(2026, 12, 2), 600),
        SitRecord("buves", at(2026, 12, 3), 9999),       // išmestas narys
    )
    private val kids = listOf("ema", "jonas", "luka")

    @Test
    fun `kartai ir laikai vienam vaikui`() {
        val ema = SeatStatistics.perKid(records, kids, now).getValue("ema")
        assertEquals(3, ema.times)
        assertEquals(3 * 3600L + 1800 + 5400, ema.totalSeconds)
        assertEquals(3 * 3600L, ema.longestSeconds)
        assertEquals((3 * 3600L + 1800 + 5400) / 3, ema.averageSeconds)
        assertEquals(2, ema.weekTimes)
        assertEquals(1800L + 5400, ema.weekSeconds)
        assertEquals(1, ema.monthTimes)
        assertEquals(5400L, ema.monthSeconds)
        assertEquals(at(2026, 12, 4) + 5400 * 1000, ema.lastAtMillis)
    }

    @Test
    fun `vaikas be sedejimu turi nulius`() {
        val luka = SeatStatistics.perKid(records, kids, now).getValue("luka")
        assertEquals(KidSitStats("luka"), luka)
        assertEquals(0L, luka.averageSeconds)
    }

    @Test
    fun `seimos rekordai ignoruoja ismestus ir baudas`() {
        val r = SeatStatistics.records(records, kids)
        assertEquals(SitRecord("ema", at(2026, 11, 20), 3 * 3600), r.longest)
        assertEquals("ema" to 3, r.mostTimes)
        assertEquals(4, r.totalTimes)
        assertEquals(3 * 3600L + 1800 + 5400 + 600, r.totalSeconds)
    }

    @Test
    fun `lygiosios - nera vieno rekordininko`() {
        val r = SeatStatistics.records(listOf(SitRecord("ema", 0, 60), SitRecord("jonas", 0, 60)), kids)
        assertNull(r.mostTimes)
    }
}
