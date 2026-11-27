package cz.olda.doday.ui.format

/**
 * The three forms a Czech noun takes after a number: "1 volný den", "2 volné dny", "5 volných
 * dnů".
 *
 * Not a `<plurals>` resource: Android chooses the form by the rules of the *device's* locale,
 * and Olda's phone is set to en-CZ — English language, Czech region. English has two forms, so
 * a plurals block there answers the genitive for two. Do-day pins its language in
 * [DayFormats], so it pins this with it.
 *
 * Pure Kotlin, so it travels to Windows with the rest of the core.
 */
enum class CzechCount { ONE, FEW, MANY }

/** Which form [count] takes. */
fun czechCount(count: Int): CzechCount = when {
    count == 1 -> CzechCount.ONE
    count in 2..4 -> CzechCount.FEW
    else -> CzechCount.MANY
}
