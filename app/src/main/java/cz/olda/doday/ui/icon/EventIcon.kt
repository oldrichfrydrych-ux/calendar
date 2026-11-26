package cz.olda.doday.ui.icon

import java.text.Normalizer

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
    val haystack = title.fold()
    return keywords.firstOrNull { (word, _) -> word in haystack }?.second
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
    "audit" to EventIcon.MEETING,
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
    "prace" to EventIcon.WORK,
    "projekt" to EventIcon.WORK,
    "deadline" to EventIcon.WORK,
)

/** Lower case with the accents taken off, so one keyword covers every way of writing it. */
private fun String.fold(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(ACCENTS, "")

private val ACCENTS = Regex("\\p{Mn}+")
