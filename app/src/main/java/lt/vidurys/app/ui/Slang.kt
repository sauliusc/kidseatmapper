package lt.vidurys.app.ui

/** Paaugliškas slengas. Admin gali lengvai pakeisti / papildyti. */
object Slang {
    val yourTurn = listOf(
        "Bro, tavo eilė į vidurį 💀",
        "No cap – šiandien viduryje TU 🫵",
        "Skill issue. Vidurys tavo 😭",
        "Sėdynės loterija prakalbo: TU 🎰",
        "Ratas apsisuko. Vidurys = tu. L 🫠",
    )
    val notYourTurn = listOf(
        "Chill, šiandien ne tu 😎",
        "W. Sėdi prie lango 🪟",
        "Ramiai, tavo eilė dar neatėjo 🧘",
        "Lango vieta – tavo. Main character energy ✨",
    )
    val startCta = "AŠ VIDURYJE 🫠"
    val stopCta = "IŠLIPAU, LAISVAS 🕊️"
    val sittingNow = listOf(
        "sėdi viduryje… stiprybės 💪",
        "kenčia viduryje 🥲",
        "atlieka savo pareigą 🫡",
    )
    val notYourTurnWarning = "Ei, ne tavo eilė 🤨 Tikrai sėdi viduryje? (Gal apsikeitėt?)"
    val tooShort = "Per trumpai, neįskaityta. Nice try 😏"
    val leader = "👑 Vidurio karalius"
    val laziest = "🛋️ Lango gyventojas"

    fun saved(minutes: Long) = when {
        minutes >= 180 -> "+$minutes min. Legenda. Tau medalis 🏅"
        minutes >= 60 -> "+$minutes min. Respect 🫡"
        else -> "+$minutes min į banką 💰"
    }

    fun random(list: List<String>) = list.random()
}
