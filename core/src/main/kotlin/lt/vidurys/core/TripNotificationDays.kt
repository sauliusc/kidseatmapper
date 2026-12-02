package lt.vidurys.core

import java.time.DayOfWeek
import java.time.ZonedDateTime

/**
 * Kuriomis dienomis siunčiam notifikaciją „Važiuojam! Tu viduryje?“, kai telefonas aptinka važiavimą.
 * Savaitgalio kelionės – penktadienį, šeštadienį ir sekmadienį; darbo dienomis (mokykla, būreliai) – tyliai.
 */
object TripNotificationDays {
    val DAYS: Set<DayOfWeek> = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    /** @param now telefono vietinis laikas */
    fun shouldNotify(now: ZonedDateTime = ZonedDateTime.now()): Boolean = now.dayOfWeek in DAYS
}
