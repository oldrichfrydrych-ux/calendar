package cz.olda.doday.ui.free

import java.time.LocalTime
import kotlin.math.roundToInt

/** How many labels the Týden axis draws under its bands. */
private const val AXIS_LABELS = 5

/** The shortest day worth counting: anything less and every free figure says nothing. */
private const val SHORTEST_HOURS = 2

/** The last hour a day may end at, so a window always sits inside one day. */
private const val LAST_HOUR = 23

/**
 * The hours of a day Do-day counts.
 *
 * The same pair decides four things that must agree: the free hours in Den, the free hours in
 * Týden, the free days in Měsíc, and where a block sits along a Týden band. It is passed into
 * those as a value rather than read from storage inside them, so the arithmetic stays pure and
 * testable at any window — and so there is exactly one place, the Settings sheet, that knows
 * where the real one comes from.
 *
 * 06:00–22:00 is the default because forty of Olda's hundred-odd monthly events start in the
 * six o'clock hour; it was Phase 2's constant and is now only a starting point.
 */
data class FreeWindow(val start: LocalTime, val end: LocalTime) {

    /** How long the window is. */
    val minutes: Int get() = end.toMinutes() - start.toMinutes()

    /** Minutes from midnight to the window's start, which is where a day's arithmetic begins. */
    val startMinute: Int get() = start.toMinutes()

    /** Minutes from midnight to its end. */
    val endMinute: Int get() = end.toMinutes()

    companion object {
        val Default = FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0))
    }
}

/**
 * A window from two hours Olda picked, repaired into one that can be counted with.
 *
 * Whole hours, inside one day, and never ending before it begins: a stored pair can be wrong —
 * written by an older version, or by a picker that let him choose badly — and every screen that
 * reads it would then show nonsense rather than refuse.
 */
fun freeWindowOf(startHour: Int, endHour: Int): FreeWindow {
    val start = startHour.coerceIn(0, LAST_HOUR - SHORTEST_HOURS)
    val end = endHour.coerceIn(start + SHORTEST_HOURS, LAST_HOUR)
    return FreeWindow(LocalTime.of(start, 0), LocalTime.of(end, 0))
}

/**
 * The hours the Týden axis prints, from one end of the window to the other.
 *
 * Computed rather than written out, so the labels cannot drift from the bands above them — the
 * old axis said 6, 10, 14, 18, 22 whatever the window was, which was true only for one.
 */
fun axisHours(window: FreeWindow): List<Int> {
    val span = window.end.hour - window.start.hour
    // Never more labels than the window has hours to label: five across a two-hour day would
    // print "9 10 10 11 11", an axis that counts an hour twice.
    val labels = minOf(AXIS_LABELS, span + 1)
    return List(labels) { label ->
        window.start.hour + (span.toFloat() * label / (labels - 1)).roundToInt()
    }
}

private fun LocalTime.toMinutes(): Int = hour * 60 + minute
