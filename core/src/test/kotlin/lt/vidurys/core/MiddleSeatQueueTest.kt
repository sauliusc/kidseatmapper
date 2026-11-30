package lt.vidurys.core

import kotlin.test.Test
import kotlin.test.assertEquals

class MiddleSeatQueueTest {

    private val h = 3600L
    private val order = listOf("ema", "jonas", "luka")

    private fun ids(list: List<QueueEntry>) = list.map { it.kid.id }

    @Test
    fun `naujoje seimoje pirmas eina pirmas pagal seka`() {
        val kids = order.map { KidStats(it) }
        assertEquals("ema", MiddleSeatQueue.nextUp(kids, order, QueueMode.ROTATION)!!.id)
        assertEquals("ema", MiddleSeatQueue.nextUp(kids, order, QueueMode.FAIR_TIME)!!.id)
    }

    @Test
    fun `rotation eina ratu nepaisant laiko`() {
        val kids = listOf(
            KidStats("ema", 3 * h, 1, lastSatAtMillis = 100),
            KidStats("jonas", 10, 1, lastSatAtMillis = 300), // paskutinis sėdėjo
            KidStats("luka", 20, 1, lastSatAtMillis = 200),
        )
        assertEquals(listOf("luka", "ema", "jonas"), ids(MiddleSeatQueue.ranking(kids, order, QueueMode.ROTATION)))
    }

    @Test
    fun `fair time - 3h sedejes nesesa kol kiti neisedes 3h`() {
        // Diena 1: Ema 3 h. Toliau kelionės po 1.5 h.
        var kids = listOf(
            KidStats("ema", 3 * h, 1, lastSatAtMillis = 1),
            KidStats("jonas"),
            KidStats("luka"),
        )
        val sitters = mutableListOf<String>()
        var t = 2L
        repeat(6) {
            val next = MiddleSeatQueue.nextUp(kids, order, QueueMode.FAIR_TIME)!!
            sitters += next.id
            kids = kids.map {
                if (it.id == next.id) it.copy(totalSeconds = it.totalSeconds + 90 * 60, sessions = it.sessions + 1, lastSatAtMillis = t++)
                else it
            }
        }
        // Jonas ir Luka kiekvienas sėdi po 2 kartus (=3 h), tik tada vėl Ema.
        assertEquals(listOf("jonas", "luka", "jonas", "luka", "ema", "jonas"), sitters)
    }

    @Test
    fun `tolerancija - maza skirtuma sprendzia kas seniau sedejo`() {
        val kids = listOf(
            KidStats("ema", 60 * 60, 1, lastSatAtMillis = 500),   // ką tik sėdėjo
            KidStats("jonas", 65 * 60, 1, lastSatAtMillis = 100), // 5 min daugiau, bet seniai
            KidStats("luka", 3 * h, 1, lastSatAtMillis = 50),
        )
        assertEquals("jonas", MiddleSeatQueue.nextUp(kids, order, QueueMode.FAIR_TIME)!!.id)
        // Be tolerancijos – griežtai pagal minutes
        assertEquals("ema", MiddleSeatQueue.nextUp(kids, order, QueueMode.FAIR_TIME, toleranceSeconds = 0)!!.id)
    }

    @Test
    fun `skola skaiciuojama nuo lyderio`() {
        val kids = listOf(KidStats("ema", 3 * h), KidStats("jonas", h), KidStats("luka", 0))
        val r = MiddleSeatQueue.ranking(kids, order, QueueMode.FAIR_TIME).associate { it.kid.id to it.behindLeaderSeconds }
        assertEquals(mapOf("ema" to 0L, "jonas" to 2 * h, "luka" to 3 * h), r)
    }

    @Test
    fun `aktyvus sedejimas iskaiciuojamas gyvai`() {
        val kids = listOf(KidStats("ema", 0), KidStats("jonas", 30 * 60), KidStats("luka", 30 * 60))
        val live = MiddleSeatQueue.withActiveSession(kids, "ema", startedAtMillis = 0, nowMillis = 45 * 60 * 1000L)
        assertEquals(45 * 60L, live.first { it.id == "ema" }.totalSeconds)
        assertEquals("jonas", MiddleSeatQueue.nextUp(live, order, QueueMode.FAIR_TIME)!!.id)
    }

    @Test
    fun `vaikas be sekos pridedamas gale`() {
        val kids = listOf(KidStats("zoja"), KidStats("ema"))
        assertEquals(listOf("ema", "zoja"), ids(MiddleSeatQueue.ranking(kids, listOf("ema"), QueueMode.ROTATION)))
    }
}
