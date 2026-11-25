package cz.olda.doday.ui.agenda

import cz.olda.doday.data.EventInstance
import java.time.LocalDate

/** One day in Agenda's list, with everything that touches it. */
data class AgendaDay(val date: LocalDate, val events: List<EventInstance>)

/**
 * Lays the phone's events out as a day per entry, from [from] up to but not including
 * [toExclusive].
 *
 * An event appears under every day it covers, so something spanning three days is visible on
 * all three rather than only where it began. A day with nothing on it is still in the list:
 * Agenda says so rather than quietly leaving a gap where a reader would expect their day.
 *
 * Pure Kotlin, so it can be tested without a phone and travels with the core.
 */
fun agendaDays(
    instances: List<EventInstance>,
    from: LocalDate,
    toExclusive: LocalDate,
): List<AgendaDay> {
    val byDay = HashMap<LocalDate, MutableList<EventInstance>>()
    for (instance in instances) {
        var day = maxOf(instance.firstDay, from)
        val last = minOf(instance.lastDay, toExclusive.minusDays(1))
        while (!day.isAfter(last)) {
            byDay.getOrPut(day) { mutableListOf() }.add(instance)
            day = day.plusDays(1)
        }
    }

    return generateSequence(from) { it.plusDays(1) }
        .takeWhile { it.isBefore(toExclusive) }
        .map { date ->
            // All-day first — they describe the whole day, so they belong above the hours —
            // then the timed ones in the order they happen.
            val events = byDay[date].orEmpty()
                .sortedWith(compareByDescending<EventInstance> { it.allDay }.thenBy { it.start })
            AgendaDay(date, events)
        }
        .toList()
}
