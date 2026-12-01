package cz.olda.doday.ui.icon

import cz.olda.doday.ui.format.folded

/** What an event turned out to be about, as far as its own title says. */
enum class EventIcon { SPORT, BIRTHDAY, MUSIC, STUDY, MONEY, WORK, TRAVEL, FOOD, HEALTH, CALL, PHOTO, HOME, MEETING }

/**
 * The icon an event's title earns, or null when nothing in it is recognised.
 *
 * Null rather than a general-purpose glyph: a column of identical placeholder marks is noise,
 * and the ones that do appear only mean something because most rows have none.
 *
 * Czech, because the calendar is. Matched on the title with its accents stripped and folded to
 * lower case, so "Účetnictví", "ucetnictvi" and "UCETNICTVI" are one word. First match in the
 * table wins, which keeps an event's icon the same wherever it is drawn.
 */
fun iconFor(title: String): EventIcon? {
    val haystack = title.folded()
    return keywords.firstOrNull { (word, _) -> haystack.hasWordStartingWith(word) }?.second
}

/**
 * Whether [keyword] appears in this title as the start of a word.
 *
 * A plain `in` was sending "balet" to the aeroplane and "rozhovor" to the telephone: Czech is
 * full of words that contain other words, and no amount of writing the table more carefully
 * fixes a substring match. A keyword still matches the start of a longer word, because that is
 * what the table is built on — "narozenin" has to catch "narozeniny" and "ucetnictv" has to
 * catch "účetnictví".
 *
 * A keyword written with a trailing space means the whole word and nothing longer: "let" is a
 * flight, "letní" is a summer, and only one of them belongs to travel.
 */
private fun String.hasWordStartingWith(keyword: String): Boolean {
    val wholeWord = keyword.endsWith(' ')
    val word = keyword.trim()
    var from = 0
    while (from <= length - word.length) {
        val at = indexOf(word, from)
        if (at < 0) return false
        val startsAWord = at == 0 || !this[at - 1].isLetter()
        val end = at + word.length
        val endsTheWord = !wholeWord || end == length || !this[end].isLetter()
        if (startsAWord && endsTheWord) return true
        from = at + 1
    }
    return false
}

/**
 * One keyword per line, in the order they are tried.
 *
 * Specific before general: "narozeniny" has to beat "rozen", and a title with two matches takes
 * whichever appears here first.
 */
private val keywords: List<Pair<String, EventIcon>> = listOf(
    "narozenin" to EventIcon.BIRTHDAY,
    "svatek" to EventIcon.BIRTHDAY,
    "oslava" to EventIcon.BIRTHDAY,
    "gym" to EventIcon.SPORT,
    "trenink" to EventIcon.SPORT,
    "beh" to EventIcon.SPORT,
    "posilovn" to EventIcon.SPORT,
    "plavan" to EventIcon.SPORT,
    "koncert" to EventIcon.MUSIC,
    "hudb" to EventIcon.MUSIC,
    "ucetnictv" to EventIcon.MONEY,
    "finance" to EventIcon.MONEY,
    "faktur" to EventIcon.MONEY,
    "platb" to EventIcon.MONEY,
    "matematik" to EventIcon.STUDY,
    "ekonomie" to EventIcon.STUDY,
    "pravo" to EventIcon.STUDY,
    "jazyk" to EventIcon.STUDY,
    "prednask" to EventIcon.STUDY,
    "zkous" to EventIcon.STUDY,
    "ucen" to EventIcon.STUDY,
    "skol" to EventIcon.STUDY,
    "porada" to EventIcon.MEETING,
    "schuzk" to EventIcon.MEETING,
    "pohovor" to EventIcon.MEETING,
    "zavolat" to EventIcon.CALL,
    "telefon" to EventIcon.CALL,
    "hovor" to EventIcon.CALL,
    "fotk" to EventIcon.PHOTO,
    "foto" to EventIcon.PHOTO,
    "dovolen" to EventIcon.TRAVEL,
    "cesta" to EventIcon.TRAVEL,
    "vylet" to EventIcon.TRAVEL,
    "let " to EventIcon.TRAVEL,
    "vlak" to EventIcon.TRAVEL,
    "obed" to EventIcon.FOOD,
    "vecere" to EventIcon.FOOD,
    "snidan" to EventIcon.FOOD,
    "restaurac" to EventIcon.FOOD,
    "kava" to EventIcon.FOOD,
    "doktor" to EventIcon.HEALTH,
    "lekar" to EventIcon.HEALTH,
    "zubar" to EventIcon.HEALTH,
    "ordinac" to EventIcon.HEALTH,
    "uklid" to EventIcon.HOME,
    "nakup" to EventIcon.HOME,
    "pradl" to EventIcon.HOME,
    "opravit" to EventIcon.HOME,
    // An audit of his is a morning on his own with a checklist, not a room full of people.
    "audit" to EventIcon.WORK,
    "prace" to EventIcon.WORK,
    "projekt" to EventIcon.WORK,
    "deadline" to EventIcon.WORK,
)
