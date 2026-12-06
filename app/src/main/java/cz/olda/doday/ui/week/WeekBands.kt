package cz.olda.doday.ui.week

import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.FreeWindow
import java.time.LocalDate
import java.time.LocalTime

/**
 * Where one event sits along a day's band.
 *
 * [start] and [end] are fractions of the window Olda set, so the same numbers place the
 * block at whatever width the screen gives the band. [lane] and [lanes] stack events that
 * overlap, the way `DayLayout`'s columns do down the Day grid.
 */
data class BandBlock(
    val instance: EventInstance,
    val start: Float,
    val end: Float,
    val lane: Int,
    val lanes: Int,
)

/**
 * The blocks for one day of the week, placed and laned.
 *
 * All-day events are not here: they have no position along a time axis, and drawn full width
 * they would black the day out. [allDayMarks] has them instead.
 */
fun bandBlocks(
    day: LocalDate,
    instances: List<EventInstance>,
    window: FreeWindow = FreeWindow.Default,
): List<BandBlock> {
    val spans = instances
        .filter { !it.allDay && it.occursOn(day) }
        .mapNotNull { instance -> minutesOn(instance, day, window)?.let { instance to it } }
        .sortedWith(compareBy({ it.second.first }, { it.second.second }))

    val placed = mutableListOf<BandBlock>()
    var cluster = mutableListOf<Pair<EventInstance, Pair<Int, Int>>>()
    var clusterEnd = -1

    fun flush() {
        if (cluster.isEmpty()) return
        val laneEnds = mutableListOf<Int>()
        val lanes = mutableListOf<Int>()
        for ((_, span) in cluster) {
            val free = laneEnds.indexOfFirst { it <= span.first }
            if (free >= 0) {
                laneEnds[free] = span.second
                lanes += free
            } else {
                laneEnds += span.second
                lanes += laneEnds.lastIndex
            }
        }
        cluster.forEachIndexed { index, (instance, span) ->
            placed += BandBlock(
                instance = instance,
                start = fraction(span.first, window),
                end = fraction(span.second, window),
                lane = lanes[index],
                lanes = laneEnds.size,
            )
        }
        cluster = mutableListOf()
        clusterEnd = -1
    }

    for (entry in spans) {
        val (start, end) = entry.second
        if (cluster.isNotEmpty() && start >= clusterEnd) flush()
        cluster += entry
        clusterEnd = maxOf(clusterEnd, end)
    }
    flush()
    return placed
}

/**
 * Where a suggestion sits along a day's band.
 *
 * The same shape a [BandBlock] has, and placed by the same arithmetic, because a mark that did
 * not line up with the blocks around it would be pointing at the wrong evening. No lane: a
 * suggestion is drawn over the whole height of the band, since it is the one thing on it that
 * is not there yet and has to read as such beside a two-lane day.
 */
data class BandGhost(val goalId: String, val start: Float, val end: Float)

/**
 * The suggestions falling on [day], placed along its band and clipped to the window.
 *
 * Clipped rather than dropped: a suggestion that runs past ten at night is still an evening he
 * can look at, and a mark that vanished at the window's edge would say the opposite.
 */
fun bandGhosts(
    day: LocalDate,
    ghosts: List<Ghost>,
    window: FreeWindow = FreeWindow.Default,
): List<BandGhost> = ghosts
    .filter { it.at.toLocalDate() == day }
    .mapNotNull { ghost ->
        val from = minutes(ghost.at.toLocalTime())
        val start = from.coerceIn(window.startMinute, window.endMinute)
        val end = (from + ghost.lengthMinutes).coerceIn(window.startMinute, window.endMinute)
        if (end <= start) {
            null
        } else {
            BandGhost(
                goalId = ghost.goalId,
                start = fraction(start - window.startMinute, window),
                end = fraction(end - window.startMinute, window),
            )
        }
    }

/** The all-day events covering [day]: a mark at the end of the band, never a block in it. */
fun allDayMarks(day: LocalDate, instances: List<EventInstance>): List<EventInstance> =
    instances.filter { it.allDay && it.occursOn(day) }

/** The Monday-to-Sunday week [date] falls in. */
fun weekOf(date: LocalDate): List<LocalDate> {
    val monday = date.minusDays(((date.dayOfWeek.value - DayFormats.weekStart().value) + 7) % 7L)
    return (0L..6L).map { monday.plusDays(it) }
}

/** Where an event sits on [day] in window minutes, or null when it misses the window entirely. */
private fun minutesOn(
    instance: EventInstance,
    day: LocalDate,
    window: FreeWindow,
): Pair<Int, Int>? {
    val from = window.startMinute
    val to = window.endMinute
    val rawStart = if (instance.start.toLocalDate() < day) 0 else minutes(instance.start.toLocalTime())
    val rawEnd = if (instance.end.toLocalDate() > day) to else minutes(instance.end.toLocalTime())
    val start = rawStart.coerceIn(from, to)
    val end = rawEnd.coerceIn(from, to)
    return if (end <= start) null else start - from to end - from
}

private fun fraction(windowMinutes: Int, window: FreeWindow): Float =
    windowMinutes.toFloat() / window.minutes

private fun minutes(time: LocalTime): Int = time.hour * 60 + time.minute
