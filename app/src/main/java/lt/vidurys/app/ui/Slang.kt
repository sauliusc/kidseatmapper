package lt.vidurys.app.ui

import java.time.LocalDate
import java.time.LocalTime

/**
 * Paaugliškas slengas. Papildyti lengva – tiesiog pridėk eilutę į sąrašą.
 *
 * Frazės parenkamos per [pick]: tas pats „seed“ (pvz. vaikas + diena) duoda tą pačią frazę,
 * todėl tekstas nesikeičia kas sekundę, bet kitą dieną būna naujas.
 */
object Slang {

    // ------------------------------------------------------------------ pasisveikinimai

    private val morning = listOf(
        "Labas rytas, {name} ☀️", "Rise and shine, {name} 🌅", "Yo, {name}! Kava ar kakava? ☕",
        "Ryto vibe'as, {name} 🥱", "{name} pabudo – pasaulis dreba 🌍", "Gm, {name} 🫡",
        "Ankstyvas paukštis {name} 🐦", "Labas, {name}. Mokykla laukia 💀",
    )
    private val day = listOf(
        "Yo, {name} 😎", "Sveikas, {name} 👋", "Kas tas, {name}? 🔥", "Wassup, {name} 🤙",
        "{name} prisijungė. Respect 🫡", "Hey hey, {name} ✌️", "Ooo, {name}! Legenda grįžo 🏆",
        "Main character {name} ✨", "{name} in da house 🏠", "Ką čia, {name}? 👀",
        "Bro {name}, sveikas 🤝", "{name}, tu W 💯",
    )
    private val evening = listOf(
        "Labas vakaras, {name} 🌆", "Vakaro vibe'as, {name} 🌙", "Chill vakaras, {name}? 🛋️",
        "Yo, {name}. Namų darbai padaryti? 🤨", "{name}, saulė leidžiasi, o tu – ne 😎",
        "Evening, {name} 🍕",
    )
    private val night = listOf(
        "{name}, kodėl dar nemiegi? 🦉", "Naktinis {name} 🌚", "Miegot, {name}! 😴",
        "{name}, telefonas irgi nori miego 🔋", "Night owl {name} 🦉",
    )

    /** Pasisveikinimas pagal paros laiką; keičiasi kasdien. */
    fun greeting(name: String, now: LocalTime = LocalTime.now()): String {
        val list = when (now.hour) {
            in 5..10 -> morning
            in 11..17 -> day
            in 18..22 -> evening
            else -> night
        }
        return pick(list, name, LocalDate.now(), now.hour / 6).replace("{name}", name)
    }

    // ------------------------------------------------------------------ eilė

    val yourTurn = listOf(
        "Bro, tavo eilė į vidurį 💀", "No cap – šiandien viduryje TU 🫵", "Skill issue. Vidurys tavo 😭",
        "Sėdynės loterija prakalbo: TU 🎰", "Ratas apsisuko. Vidurys = tu. L 🫠",
        "Sorry not sorry – vidurys tavo 🤷", "Tavo eilė kentėti, karžygy ⚔️",
        "It's giving… vidurys 💅", "Universe said: TU per vidurį 🌌", "Pasiruošk alkūnėms 💪",
        "Vidurio misija priimta? 🫡", "Plot twist: viduryje – tu 🎬", "RIP lango vieta. Tavo eilė 🪦",
        "Algoritmas nemeluoja – tavo eilė 🤖", "Kūno rengyba: išsėdėk viduryje 🏋️",
    )
    val notYourTurn = listOf(
        "Chill, šiandien ne tu 😎", "W. Sėdi prie lango 🪟", "Ramiai, tavo eilė dar neatėjo 🧘",
        "Lango vieta – tavo. Main character energy ✨", "Tu šiandien VIP 💎",
        "Langas + muzika + vibe 🎧", "Lucky you. Ne tavo eilė 🍀", "Relax mode: ON 🛋️",
        "Gali žiūrėt pro langą ir svajot ☁️", "Vidurys – kitam. Tau – W 🏆",
        "Ne tavo problema šiandien 😌", "Erdvė kojom – tavo 🦵", "GG, šiandien ilsiesi 🎮",
    )
    val startCta = "AŠ VIDURYJE 🫠"
    val stopCta = "IŠLIPAU, LAISVAS 🕊️"

    // ------------------------------------------------------------------ sėdėjimo metu

    val sittingNow = listOf(
        "sėdi viduryje… stiprybės 💪", "kenčia viduryje 🥲", "atlieka savo pareigą 🫡",
        "laikosi kaip tikras čempionas 🏆", "spaudžiamas iš abiejų pusių 🥪", "tapo sumuštinio vidurys 🥪",
        "medituoja tarp alkūnių 🧘", "renka vidurio taškus 📈", "nebejaučia kojų 🦵",
        "yra tikras herojus 🦸", "turi geriausią vaizdą į kelią 🛣️", "nesiskundžia (beveik) 😤",
        "kraunasi karmos taškus ✨", "rašo istoriją 📜",
    )

    fun sittingNow(seed: Any): String = pick(sittingNow, seed)

    // ------------------------------------------------------------------ rezultatai

    val notYourTurnWarning = "Ei, ne tavo eilė 🤨 Tikrai sėdi viduryje? (Gal apsikeitėt?)"

    private val tooShortList = listOf(
        "Per trumpai, neįskaityta. Nice try 😏", "Mažiau nei minutė? Nesiskaito 🙅",
        "Speedrun'as neįskaitytas ⏱️", "Ups, per greitai. Neįskaityta 😅",
    )
    val tooShort: String get() = tooShortList.random()

    fun saved(minutes: Long): String = when {
        minutes >= 180 -> listOf(
            "+$minutes min. Legenda. Tau medalis 🏅", "+$minutes min. Tu – geležinis 🦾",
            "+$minutes min. Paminklą tau statysim 🗿",
        )
        minutes >= 60 -> listOf(
            "+$minutes min. Respect 🫡", "+$minutes min. Tikras karys ⚔️", "+$minutes min. GG WP 🎮",
            "+$minutes min. Šeima didžiuojasi 🥹",
        )
        else -> listOf(
            "+$minutes min į banką 💰", "+$minutes min. Kiekviena minutė skaičiuojasi 📈",
            "+$minutes min. Ez 😎", "+$minutes min. Lengvai 🍃",
        )
    }.random()

    // ------------------------------------------------------------------ titulai (statistika)

    private val leaderTitles = listOf(
        "👑 Vidurio karalius", "🦾 Vidurio legenda", "🏆 Vidurio čempionas", "🥪 Sumuštinio meistras",
        "🗿 Nepalaužiamas", "💪 Alkūnių imunitetas",
    )
    private val laziestTitles = listOf(
        "🛋️ Lango gyventojas", "🪟 Lango VIP", "😴 Komforto zonos karalius", "🎧 Lango DJ",
        "☁️ Svajotojas prie lango", "🦥 Tinginių klubo prezidentas",
    )

    /** Titulai keičiasi kasdien, bet ne kas sekundę. */
    fun leader(seed: Any = LocalDate.now()): String = pick(leaderTitles, seed)
    fun laziest(seed: Any = LocalDate.now()): String = pick(laziestTitles, seed)

    // ------------------------------------------------------------------ PRIEKIO KARALIUS 👑

    val frontYourTurn = listOf(
        "Tavo eilė sėst priekyje 👑 W", "Priekis tavo, karaliau 👑", "Shotgun – TU! 🔫",
        "VIP vieta priekyje laukia 💎", "DJ pultas tavo – priekis! 🎧", "Main character sėdi priekyje ✨",
        "Šiandien tu – co-pilot ✈️", "Kelias tavo, vaizdas tavo 🛣️", "Priekio sostas laisvas – sėsk 🪑👑",
        "No cap – priekis tavo 🧢",
    )
    val frontNotYourTurn = listOf(
        "Šiandien priekyje ne tu. L 😤", "Priekis – kitam. Kantrybės 🧘", "Galinė sėdynė gang 🪑",
        "Nėra shotgun'o šiandien 🙅", "Priekio sostas užimtas kitam 👑", "Kitą kartą – tavo eilė 🤞",
        "Sėdi gale ir valdai vibe'ą 😎",
    )
    val frontSittingNow = listOf(
        "karaliauja priekyje 👑", "valdo muzikos pultą 🎧", "yra co-pilot'as ✈️", "mėgaujasi vaizdu 🛣️",
        "sėdi soste 🪑👑", "turi geriausią vietą mašinoje 💎", "navigatoriaus pareigose 🗺️",
    )
    val frontStartCta = "AŠ PRIEKYJE 👑"
    val frontStopCta = "IŠLIPAU 🚪"
    val frontNotYourTurnWarning = "Ei, ne tavo eilė priekyje 🤨 Tikrai sėdi priekyje? (Gal apsikeitėt?)"

    fun frontSittingNow(seed: Any): String = pick(frontSittingNow, seed)

    fun savedFront(minutes: Long): String = listOf(
        "+$minutes min priekyje 👑", "+$minutes min karaliavimo 👑", "+$minutes min. Sostas atlaisvintas 🪑",
        "+$minutes min. Kitas karalius – kitą kartą 😎",
    ).random()

    private val frontLeaderTitles = listOf(
        "👑 Priekio karalius", "🏎️ Co-pilot'ų čempionas", "🎧 Amžinas DJ", "💎 Priekio VIP",
    )
    private val frontLaziestTitles = listOf(
        "🪑 Galinės sėdynės nuolatinis", "🙈 Priekio dar nematęs", "⏳ Laukia savo sosto", "🦗 Galo gyventojas",
    )

    fun frontLeader(seed: Any = LocalDate.now()): String = pick(frontLeaderTitles, seed)
    fun frontLaziest(seed: Any = LocalDate.now()): String = pick(frontLaziestTitles, seed)

    // ------------------------------------------------------------------ helpers

    fun random(list: List<String>) = list.random()

    /** Stabilus pasirinkimas pagal seed'ą (tas pats seed → ta pati frazė). */
    fun pick(list: List<String>, vararg seed: Any?): String =
        list[Math.floorMod(seed.contentHashCode(), list.size)]
}
