package lt.vidurys.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class TripNotificationDaysTest {
    private val vilnius = ZoneId.of("Europe/Vilnius")

    // 2026-11-30 – pirmadienis
    private fun at(date: String, time: String = "12:00") =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), vilnius)

    @Test
    fun `notifikacija tik penktadieni seštadieni ir sekmadieni`() {
        val expected = mapOf(
            "2026-11-30" to false, // pirmadienis
            "2026-12-01" to false, // antradienis
            "2026-12-02" to false, // trečiadienis
            "2026-12-03" to false, // ketvirtadienis
            "2026-12-04" to true,  // penktadienis
            "2026-12-05" to true,  // šeštadienis
            "2026-12-06" to true,  // sekmadienis
        )
        assertEquals(expected, expected.keys.associateWith { TripNotificationDays.shouldNotify(at(it)) })
    }

    @Test
    fun `ribos pagal vietini laika`() {
        assertEquals(false, TripNotificationDays.shouldNotify(at("2026-12-03", "23:59")))
        assertEquals(true, TripNotificationDays.shouldNotify(at("2026-12-04", "00:00")))
        assertEquals(true, TripNotificationDays.shouldNotify(at("2026-12-06", "23:59")))
        assertEquals(false, TripNotificationDays.shouldNotify(at("2026-12-07", "00:00")))
    }
}
