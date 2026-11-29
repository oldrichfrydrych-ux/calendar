package cz.olda.doday.ui.plan

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.isAway
import cz.olda.doday.ui.inbox.gaps
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * A stretch of a day with nothing booked over it, in minutes from midnight.
 *
 * Minutes rather than [LocalTime], because that is what the timeline measures in and what the
 * quarter-hour snap works in; turning them into a time is the drawing's job.
 */
data class PlanGap(val startMinute: Int, val endMinute: Int) {
    val minutes: Int get() = endMinute - startMinute
}

/**
 * Where [day] is free, for Plán to draw and to drop onto.
 *
 * `gaps()` with the one thing it does not do: refuse a day Olda is not there for. A non-routine
 * all-day event — leave, a conference — takes the whole day, his call on 29 November, and the
 * free-hour figures already agree. The Inbox's suggester has been filtering those days for
 * itself; this is the same rule in the one place both screens read, so an outline Plán draws and
 * a bar the Inbox draws can never disagree about the same Tuesday.
 *
 * Everything else comes straight from `gaps()`: today starts at the clock, a day that is over
 * has nothing, and nothing outside [window] is ever offered.
 */
fun planGaps(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    from: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): List<PlanGap> {
    if (isAway(day, instances, choices)) return emptyList()
    return gaps(day, instances, from, window).map {
        PlanGap(minutesOf(it.start), minutesOf(it.endInclusive))
    }
}

/** Whether [gap] is long enough to hold something [lengthMinutes] long, end to end. */
fun holds(gap: PlanGap, lengthMinutes: Int): Boolean = gap.minutes >= lengthMinutes

/**
 * The minute a thing dropped at [minute] would start at, or null when it does not fit.
 *
 * It refuses rather than sliding the thing back to where it would fit. A slot that is not where
 * he let go of it is a slot he did not choose, and he would not notice until the reminder fired.
 */
fun dropAt(minute: Int, lengthMinutes: Int, gaps: List<PlanGap>): Int? {
    val gap = gaps.firstOrNull { minute >= it.startMinute && minute < it.endMinute } ?: return null
    return minute.takeIf { it + lengthMinutes <= gap.endMinute }
}

private fun minutesOf(time: LocalTime): Int = time.hour * 60 + time.minute
