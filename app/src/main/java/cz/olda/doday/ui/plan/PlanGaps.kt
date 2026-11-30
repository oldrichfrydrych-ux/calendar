package cz.olda.doday.ui.plan

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.isAway
import cz.olda.doday.ui.day.SNAP_MINUTES
import cz.olda.doday.ui.day.snappedMinute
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
 * Where a *tapped* chip goes: the start of the earliest stretch that can hold it, or null.
 *
 * The earliest rather than the best. A tap says "somewhere sensible, you choose", and the
 * earliest free stretch is the only answer that needs no opinion about his day — anything
 * cleverer would be the app rearranging a week he never asked it to read. Exactly here is what
 * the drag is for, and [dropAt] is how that one answers.
 */
fun firstFit(gaps: List<PlanGap>, lengthMinutes: Int): Int? {
    val gap = gaps.firstOrNull { holds(it, lengthMinutes) } ?: return null
    // Rounded up to the next quarter, because on today a stretch starts at the clock and nobody
    // plans anything for 14:07. Up rather than down: down is a minute that has already gone. The
    // drag gets this for free from the snap under the finger; a tap has no finger to snap.
    val tidy = ((gap.startMinute + SNAP_MINUTES - 1) / SNAP_MINUTES) * SNAP_MINUTES
    return tidy.takeIf { it + lengthMinutes <= gap.endMinute } ?: gap.startMinute
}

/**
 * The minute a thing dropped on the raw [minute] would start at, or null when nothing can.
 *
 * Takes the minute the finger is really on and does the quarter-hour snap itself, because the
 * snap and the stretch have to be decided together. Snapped first and looked up afterwards, a
 * point in the first few minutes of a stretch rounded *backwards*, out of the stretch and into
 * the event before it, and the drop was refused on the very top of the outline — on today, where
 * every stretch starts at the clock rather than on a quarter, that is most of them.
 *
 * Inside the stretch he is pointing at, the start is kept where it can hold the whole thing: at
 * the stretch's own start when the snap fell short of it, and at the last minute that fits when
 * it fell too late. It used to refuse that instead, on the grounds that a slot he did not choose
 * is one he would not notice until the reminder fired — but the ghost sits in the slot it will
 * take for the whole of the drag, so what he lets go of is exactly what he has been looking at.
 * A lit outline now takes the thing anywhere inside it, which is what being lit says.
 *
 * It still refuses a point in no free stretch at all, and a stretch too short for the thing —
 * and that one is already dimmed before he lets go.
 */
fun dropAt(minute: Int, lengthMinutes: Int, gaps: List<PlanGap>): Int? {
    val gap = gaps.firstOrNull { minute >= it.startMinute && minute < it.endMinute } ?: return null
    if (!holds(gap, lengthMinutes)) return null
    return snappedMinute(minute).coerceIn(gap.startMinute, gap.endMinute - lengthMinutes)
}

private fun minutesOf(time: LocalTime): Int = time.hour * 60 + time.minute
