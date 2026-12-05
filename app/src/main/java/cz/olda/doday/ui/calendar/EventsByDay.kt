package cz.olda.doday.ui.calendar

import cz.olda.doday.data.EventInstance
import java.time.LocalDate

/**
 * Which events are on which day, read in one pass.
 *
 * [days] has to be consecutive and in order — a month's six weeks, a week's seven days — and
 * every one of them is a key, holding an empty list where nothing is on. A caller that asks
 * about a day outside the span gets no answer at all, which is the honest reply: the span is
 * what was read.
 *
 * Why it exists: a screen that asks "what is on this day" per day walks the whole list once per
 * day, and Měsíc asked it eighty-five times per frame (a dot pass and a mark pass for each of
 * forty-two cells, plus the header's count over the month's own days). Worse, `occursOn` reads
 * `lastDay`, which builds a date every time it is asked. Here each event is placed on its own
 * days and nothing else is walked.
 *
 * Pure Kotlin, like the rest of the core: no `android.*`, no `Context`.
 */
fun eventsByDay(
    days: List<LocalDate>,
    instances: List<EventInstance>,
): Map<LocalDate, List<EventInstance>> {
    if (days.isEmpty()) return emptyMap()
    val index = LinkedHashMap<LocalDate, MutableList<EventInstance>>(days.size)
    for (day in days) index[day] = mutableListOf()
    val first = days.first()
    val last = days.last()
    for (instance in instances) {
        // Both ends clipped to the span before the walk, so an event that covers a year does not
        // cost a year of steps to place on the three days of it this screen shows.
        val until = minOf(instance.lastDay, last)
        var day = maxOf(instance.firstDay, first)
        while (!day.isAfter(until)) {
            index[day]?.add(instance)
            day = day.plusDays(1)
        }
    }
    return index
}
