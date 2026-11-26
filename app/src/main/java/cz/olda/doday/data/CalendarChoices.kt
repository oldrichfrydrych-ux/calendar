package cz.olda.doday.data

import androidx.compose.ui.graphics.Color
import cz.olda.doday.ui.theme.CalendarColor
import kotlin.math.abs
import kotlin.math.min

/**
 * One calendar Do-day shows, the colour it wears, and whether it carries Olda's routine.
 *
 * A routine calendar is not drawn differently; it is what the free-day count ignores. A day
 * whose events are all routine is a day that is his, and that is the thing Měsíc exists to show.
 */
data class CalendarChoice(
    val calendarId: Long,
    val color: CalendarColor,
    val routine: Boolean = false,
)

/**
 * The calendars Do-day shows, as an allow-list.
 *
 * An allow-list rather than a list of exclusions, because Google adds and removes calendars on
 * its own — Olda's phone already carries four overlapping holiday ones. A calendar nobody has
 * ticked stays out of his day instead of appearing in it unasked.
 */
data class CalendarChoices(val shown: List<CalendarChoice>) {

    private val byId: Map<Long, CalendarColor> = shown.associate { it.calendarId to it.color }

    fun shows(calendarId: Long): Boolean = calendarId in byId

    fun colorFor(calendarId: Long): CalendarColor? = byId[calendarId]

    /** Whether this calendar is one Olda has marked as carrying his routine. */
    fun isRoutineCalendar(calendarId: Long): Boolean =
        shown.any { it.calendarId == calendarId && it.routine }

    /** The same choices with one calendar's routine tick set. A calendar not shown is unchanged. */
    fun settingRoutine(calendarId: Long, routine: Boolean): CalendarChoices = CalendarChoices(
        shown.map { if (it.calendarId == calendarId) it.copy(routine = routine) else it },
    )

    companion object {
        val none = CalendarChoices(emptyList())
    }
}

/**
 * The calendars Do-day shows on a phone it has never seen, matched by name.
 *
 * This is the one place Olda's own calendars are named in the app. It only decides a first run:
 * from then on the Settings sheet is the authority, and a calendar added later stays hidden
 * until he ticks it.
 */
fun seedChoices(calendars: List<DeviceCalendar>): CalendarChoices = CalendarChoices(
    calendars
        // Only at the seed. Olda's phone carries a second, switched-off calendar under each of
        // the same names, and taking both would show every event twice. What the phone hides on
        // a first run is a fair guess at what he does not use; after that this list is the
        // authority and the phone's own checkbox stops mattering.
        .filter { it.visible }
        .mapNotNull { calendar ->
            seedColor(calendar.name)?.let { CalendarChoice(calendar.id, it) }
        },
)

private val seeds = listOf(
    "oldrich.frydrych" to CalendarColor.PERSONAL,
    "oldassss" to CalendarColor.WORK,
    "our calendar" to CalendarColor.FAMILY,
    "cizikova.viki" to CalendarColor.HOME,
    "rozvrh" to CalendarColor.STUDY,
    "optimální týden" to CalendarColor.TASKS,
)

private fun seedColor(name: String): CalendarColor? {
    val lower = name.lowercase()
    return seeds.firstOrNull { (fragment, _) -> lower.contains(fragment) }?.second
}

/**
 * Starts the seeding over when none of the stored calendars is on the phone any more.
 *
 * Calendar ids are the provider's row ids, and they are not stable: removing and re-adding a
 * Google account, or restoring onto a new phone, renumbers every one of them. Without this,
 * Olda's choices would survive as a list of ids that match nothing and he would open Do-day to
 * an empty day.
 */
fun reseedIfStale(stored: CalendarChoices, calendars: List<DeviceCalendar>): CalendarChoices {
    if (stored.shown.isEmpty()) return stored
    val present = calendars.map { it.id }.toSet()
    val anyLeft = stored.shown.any { it.calendarId in present }
    return if (anyLeft) stored else seedChoices(calendars)
}

/**
 * The closest of the seven to an arbitrary colour, for a calendar nobody has chosen one for.
 *
 * Compared in hue first, since that is what the eye sorts colours by, with saturation and
 * lightness as tie-breakers so that grey does not land on whichever hue happens to sort first.
 */
fun nearestColor(color: Color): CalendarColor {
    val target = hsl(color.red, color.green, color.blue)
    return CalendarColor.entries.minBy { candidate ->
        val strong = candidate.lightStrong
        val c = hsl(strong.red, strong.green, strong.blue)
        val hueGap = abs(c.first - target.first).let { min(it, 360f - it) } / 180f
        val satGap = abs(c.second - target.second)
        val lightGap = abs(c.third - target.third)
        hueGap * 4f + satGap + lightGap
    }
}

/** The same, for the packed colour the calendar provider hands back on an `EventInstance`. */
fun nearestColor(argb: Int): CalendarColor = nearestColor(
    Color(
        red = ((argb shr 16) and 0xFF) / 255f,
        green = ((argb shr 8) and 0xFF) / 255f,
        blue = (argb and 0xFF) / 255f,
    ),
)

/** Hue in degrees, saturation and lightness in 0..1. */
private fun hsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val lightness = (max + min) / 2f
    if (delta == 0f) return Triple(0f, 0f, lightness)
    val hue = when (max) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    val saturation = delta / (1f - abs(2f * lightness - 1f))
    return Triple((hue + 360f) % 360f, saturation, lightness)
}

/** `id:COLOUR` pairs separated by `;`, which is all this needs to be. */
/**
 * `id:COLOUR` per calendar, with `:R` appended for a routine one.
 *
 * The third field is written only when it is true, so every string Phase 1 wrote — and there
 * are some on Olda's phone right now — is still exactly what this produces.
 */
internal fun serializeChoices(choices: CalendarChoices): String =
    choices.shown.joinToString(";") {
        "${it.calendarId}:${it.color.name}" + if (it.routine) ":$ROUTINE_MARK" else ""
    }

private const val ROUTINE_MARK = "R"

/**
 * Reads back what [serializeChoices] wrote, dropping anything it cannot parse.
 *
 * Dropping rather than throwing: a colour renamed in a future version would otherwise make the
 * whole settings store unreadable, and losing one calendar's colour is a far smaller harm than
 * losing every preference at once.
 */
internal fun parseChoices(stored: String): CalendarChoices = CalendarChoices(
    stored.split(';').mapNotNull { entry ->
        val fields = entry.split(':')
        val id = fields.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val color = CalendarColor.entries.firstOrNull { it.name == fields.getOrNull(1) }
            ?: return@mapNotNull null
        CalendarChoice(id, color, routine = fields.getOrNull(2) == ROUTINE_MARK)
    },
)
