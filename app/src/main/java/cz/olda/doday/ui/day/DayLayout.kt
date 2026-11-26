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
        // Whatever the strip above takes, the grid does not also draw.
        .filter { it.occursOn(day) && !it.allDay && !it.coversWholeOf(day) }
        .map { it to minutesOn(it, day) }
        .map { (instance, span) -> instance to readable(span) }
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

/**
 * The all-day and multi-day events for a day; they sit above the grid, not on it.
 *
 * "Multi-day" means covering the whole of this day, not merely touching it. A trip that runs
 * from Monday morning to Wednesday afternoon owns the whole of Tuesday, and drawn on the grid
 * it would be a midnight-to-midnight capsule that pushes every real Tuesday appointment into a
 * half-width column beside it. On its own Monday and Wednesday it starts and ends at a time,
 * so there it stays on the grid — which is also what Agenda does, calling it "Celý den" only
 * on the days it covers whole.
 */
fun allDayOf(instances: List<EventInstance>, day: LocalDate): List<EventInstance> =
    instances.filter { it.occursOn(day) && (it.allDay || it.coversWholeOf(day)) }

private fun EventInstance.coversWholeOf(day: LocalDate): Boolean =
    firstDay < day && lastDay > day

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

/**
 * The shortest an event is drawn, however short it really is.
 *
 * An hour is 64 dp on the grid, so this is about 32 dp — one line of a capsule's text with its
 * padding. Below it the name is cut in half and the event reads as a coloured sliver: Olda's
 * ten-minute "10 minut pro sebe" showed the top half of a word and nothing else.
 *
 * It is a small lie about the length, and a deliberate one. The exact times are on the row in
 * Agenda and on the detail screen; what the grid owes him is a thing he can read and tap.
 */
const val SHORTEST_READABLE_MINUTES = 30

/**
 * Stretches a span to [SHORTEST_READABLE_MINUTES] without letting it off the grid.
 *
 * A short event late at night grows upwards instead of downwards, because the bottom of the
 * day is the end of the grid and anything past it would simply be clipped away again.
 */
private fun readable(span: Pair<Int, Int>): Pair<Int, Int> {
    val (start, end) = span
    if (end - start >= SHORTEST_READABLE_MINUTES) return span
    val grown = start + SHORTEST_READABLE_MINUTES
    if (grown <= MINUTES_IN_DAY) return start to grown
    return (MINUTES_IN_DAY - SHORTEST_READABLE_MINUTES).coerceAtLeast(0) to MINUTES_IN_DAY
}
