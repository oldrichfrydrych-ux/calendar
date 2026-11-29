package cz.olda.doday.ui.inbox

import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.span
import cz.olda.doday.ui.free.usableStart
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The stretches of [day] inside [window] that nothing is booked over, counting from [from].
 *
 * `freeMinutesOn` answers how much of a day is left; this answers where, which is what a
 * suggestion needs. Deliberately the same rules, through the same two helpers: the clock cuts
 * today short, a day already over has nothing, and all-day events take no time at all, because
 * a birthday is not a commitment.
 *
 * Earliest first, and never an empty sliver: two events that touch leave one gap between the
 * pair, not a zero-length one between them.
 */
fun gaps(
    day: LocalDate,
    instances: List<EventInstance>,
    from: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): List<ClosedRange<LocalTime>> {
    val start = usableStart(day, from, window) ?: return emptyList()
    val end = window.endMinute
    val booked = instances
        .filter { !it.allDay && it.occursOn(day) }
        .map { span(it, day, window) }
        .map { (s, e) -> maxOf(s, start) to minOf(e, end) }
        .filter { (s, e) -> e > s }
        .sortedBy { it.first }

    val free = mutableListOf<ClosedRange<LocalTime>>()
    var open = start
    for ((s, e) in booked) {
        if (s > open) free += at(open)..at(s)
        open = maxOf(open, e)
    }
    if (end > open) free += at(open)..at(end)
    return free
}

/**
 * The time of day a goal has actually been happening, or null when it never has.
 *
 * The median rather than the mean, so one Saturday morning does not pull every suggestion
 * earlier; of an even number the later of the two middles, because a goal that has drifted later
 * is more likely still drifting. Only occurrences that have already started count — one Olda has
 * booked ahead is where he was put, not where he goes — and all-day ones are left out, since they
 * start at midnight and would drag the answer there.
 *
 * A time, not a whole hour: he is as likely to go at half past, and the Day grid snaps to
 * quarters anyway.
 */
fun preferredHour(past: List<EventInstance>, from: LocalDateTime): LocalTime? {
    val starts = past
        .filter { !it.allDay && it.start < from }
        .map { it.start.toLocalTime() }
        .sorted()
    if (starts.isEmpty()) return null
    return starts[starts.size / 2]
}

private fun at(minutes: Int): LocalTime = LocalTime.of(minutes / 60, minutes % 60)
