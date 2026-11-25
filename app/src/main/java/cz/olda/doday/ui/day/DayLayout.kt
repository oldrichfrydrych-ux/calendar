package cz.olda.doday.ui.day

import cz.olda.doday.data.EventInstance
import java.time.LocalDate
import java.time.LocalTime

/** Minutes in a day, which is also the height of the grid in grid units. */
const val MINUTES_IN_DAY = 24 * 60

/**
 * One event placed on the hour grid: where it starts and ends in minutes from midnight, and
 * which slice of the width it gets when it overlaps others.
 */
data class PositionedEvent(
    val instance: EventInstance,
    val startMinute: Int,
    val endMinute: Int,
    val column: Int,
    val columnCount: Int,
)

/**
 * Places a day's timed events on the grid.
 *
 * Minutes are counted from this day's own midnight **by the clock**, which is what makes a
 * daylight-saving day need no special case: on the morning the hour moves, nine o'clock is
 * still nine o'clock to a reader, even though fewer minutes have actually elapsed. Anything
 * running in from yesterday or out into tomorrow is clipped to the day, so nothing is drawn
 * off the top or the bottom.
 *
 * Overlapping events share the width. Two that merely touch — one ending exactly as the next
 * begins — are consecutive, not overlapping, and each keeps the full width.
 *
 * Pure Kotlin: no `android.*`, no `Context`.
 */
fun layoutDay(instances: List<EventInstance>, day: LocalDate): List<PositionedEvent> {
    val spans = instances
        .filter { !it.allDay && it.occursOn(day) }
        .map { it to minutesOn(it, day) }
        // A zero-height event cannot be seen or tapped; give it a few minutes of presence.
        .map { (instance, span) -> instance to (span.first to maxOf(span.second, span.first + 15)) }
        .sortedWith(compareBy({ it.second.first }, { it.second.second }))

    val placed = mutableListOf<PositionedEvent>()

    // A cluster is a run of events that overlap something in the run. Width is shared across
    // the whole cluster, so three chained events each take a third even if no single pair of
    // them covers the same minute.
    var cluster = mutableListOf<Pair<EventInstance, Pair<Int, Int>>>()
    var clusterEnd = -1

    fun flush() {
        if (cluster.isEmpty()) return
        val columnEnds = mutableListOf<Int>()
        val columns = cluster.map { (_, span) ->
            val free = columnEnds.indexOfFirst { it <= span.first }
            if (free == -1) {
                columnEnds.add(span.second)
                columnEnds.lastIndex
            } else {
                columnEnds[free] = span.second
                free
            }
        }
        val width = columnEnds.size
        cluster.forEachIndexed { index, (instance, span) ->
            placed += PositionedEvent(instance, span.first, span.second, columns[index], width)
        }
        cluster = mutableListOf()
        clusterEnd = -1
    }

    for (entry in spans) {
        val (start, end) = entry.second
        if (cluster.isNotEmpty() && start >= clusterEnd) flush()
        cluster.add(entry)
        clusterEnd = maxOf(clusterEnd, end)
    }
    flush()

    return placed
}

/** The all-day and multi-day events for a day; they sit above the grid, not on it. */
fun allDayOf(instances: List<EventInstance>, day: LocalDate): List<EventInstance> =
    instances.filter { it.allDay && it.occursOn(day) }

/** Where an event sits on [day]'s grid, clipped to it at both ends. */
private fun minutesOn(instance: EventInstance, day: LocalDate): Pair<Int, Int> {
    val start = if (instance.start.toLocalDate() < day) 0 else instance.start.toLocalTime().minutes()
    val end = when {
        instance.end.toLocalDate() > day -> MINUTES_IN_DAY
        else -> instance.end.toLocalTime().minutes().let { if (it == 0) MINUTES_IN_DAY else it }
    }
    return start.coerceIn(0, MINUTES_IN_DAY) to end.coerceIn(0, MINUTES_IN_DAY)
}

private fun LocalTime.minutes(): Int = hour * 60 + minute
