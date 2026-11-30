package lt.vidurys.core

/**
 * Eilės režimai.
 *
 * ROTATION  – 1 etapas: paprasta seka A → B → C → A ... (kas sėdėjo paskutinis, tas eina į galą).
 * FAIR_TIME – 2 etapas: į vidurį sėdasi tas, kurio SUMINIS sėdėjimo viduryje laikas mažiausias.
 *             Jei kas nors išsėdėjo 3 h, jis nesės, kol kiti nepasivys iki ~3 h.
 */
enum class QueueMode { ROTATION, FAIR_TIME }

/** Vieno vaiko statistika, iš kurios skaičiuojama eilė. */
data class KidStats(
    val id: String,
    val totalSeconds: Long = 0,
    val sessions: Int = 0,
    /** Kada paskutinį kartą BAIGĖ sėdėti viduryje (epoch millis), null – dar niekada. */
    val lastSatAtMillis: Long? = null,
)

/**
 * @param position 0 = dabar jo eilė.
 * @param behindLeaderSeconds kiek šiam vaikui trūksta iki daugiausiai išsėdėjusio ("skola").
 */
data class QueueEntry(
    val kid: KidStats,
    val position: Int,
    val behindLeaderSeconds: Long,
)

object MiddleSeatQueue {

    /**
     * Tolerancija FAIR_TIME režimui: jei skirtumas tarp vaikų mažesnis nei tiek,
     * laikom juos "lygiais" ir sprendžiam pagal tai, kas seniau sėdėjo.
     * Taip išvengiam situacijos, kai dėl 2 minučių skirtumo tas pats vaikas sėdasi du kartus iš eilės.
     */
    const val DEFAULT_TOLERANCE_SECONDS: Long = 10 * 60

    /**
     * Grąžina visą eilę: pirmas elementas – kieno eilė sėstis per vidurį.
     *
     * @param kids vaikai (admin/tėvai čia neturi patekti).
     * @param order admino nustatyta seka (tie-break ir ROTATION režimui). Vaikai, kurių nėra
     *              sekoje, pridedami gale abėcėlės tvarka pagal id.
     */
    fun ranking(
        kids: List<KidStats>,
        order: List<String>,
        mode: QueueMode,
        toleranceSeconds: Long = DEFAULT_TOLERANCE_SECONDS,
    ): List<QueueEntry> {
        if (kids.isEmpty()) return emptyList()
        val effectiveOrder = normalizeOrder(kids, order)
        val byId = kids.associateBy { it.id }
        val orderIndex = effectiveOrder.withIndex().associate { it.value to it.index }

        val sorted: List<KidStats> = when (mode) {
            QueueMode.ROTATION -> rotation(effectiveOrder, byId)
            QueueMode.FAIR_TIME -> fairTime(kids, orderIndex, toleranceSeconds)
        }

        val leader = kids.maxOf { it.totalSeconds }
        return sorted.mapIndexed { i, kid ->
            QueueEntry(kid = kid, position = i, behindLeaderSeconds = leader - kid.totalSeconds)
        }
    }

    fun nextUp(
        kids: List<KidStats>,
        order: List<String>,
        mode: QueueMode,
        toleranceSeconds: Long = DEFAULT_TOLERANCE_SECONDS,
    ): KidStats? = ranking(kids, order, mode, toleranceSeconds).firstOrNull()?.kid

    /**
     * Kol vyksta sėdėjimas, įskaičiuojam "gyvą" laiką, kad statistika ir eilė rodytų tikrą vaizdą.
     */
    fun withActiveSession(
        kids: List<KidStats>,
        activeKidId: String?,
        startedAtMillis: Long?,
        nowMillis: Long,
    ): List<KidStats> {
        if (activeKidId == null || startedAtMillis == null) return kids
        val elapsed = ((nowMillis - startedAtMillis) / 1000).coerceAtLeast(0)
        return kids.map {
            if (it.id == activeKidId) {
                it.copy(totalSeconds = it.totalSeconds + elapsed, lastSatAtMillis = nowMillis)
            } else it
        }
    }

    // ---------------------------------------------------------------------------------------------

    private fun normalizeOrder(kids: List<KidStats>, order: List<String>): List<String> {
        val ids = kids.map { it.id }.toSet()
        val known = order.filter { it in ids }.distinct()
        val missing = (ids - known.toSet()).sorted()
        return known + missing
    }

    /** Seka pradedama nuo vaiko, einančio PO paskutinio sėdėjusio. */
    private fun rotation(order: List<String>, byId: Map<String, KidStats>): List<KidStats> {
        val last = byId.values
            .filter { it.lastSatAtMillis != null }
            .maxByOrNull { it.lastSatAtMillis!! }
        val start = if (last == null) 0 else (order.indexOf(last.id) + 1) % order.size
        return order.indices.map { byId.getValue(order[(start + it) % order.size]) }
    }

    /**
     * Godus parinkimas: imam mažiausią sumą m; kandidatai – visi, kurių suma <= m + tolerancija;
     * iš jų renkamės tą, kuris seniausiai sėdėjo (niekada nesėdėjęs – pirmas), tada pagal seką.
     */
    private fun fairTime(
        kids: List<KidStats>,
        orderIndex: Map<String, Int>,
        tolerance: Long,
    ): List<KidStats> {
        val remaining = kids.toMutableList()
        val result = mutableListOf<KidStats>()
        val tieBreak = compareBy<KidStats>(
            { it.lastSatAtMillis ?: Long.MIN_VALUE },
            { orderIndex[it.id] ?: Int.MAX_VALUE },
        )
        while (remaining.isNotEmpty()) {
            val min = remaining.minOf { it.totalSeconds }
            val pick = remaining
                .filter { it.totalSeconds <= min + tolerance }
                .minWith(tieBreak)
            result += pick
            remaining -= pick
        }
        return result
    }
}
