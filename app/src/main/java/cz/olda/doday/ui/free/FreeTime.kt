package cz.olda.doday.ui.free

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When Olda is free, at the two scales the Week and Month screens ask about.
 *
 * Pure Kotlin: no `android.*`, no `Context`, and the clock arrives as a parameter rather than
 * being read here. That is what lets every rule below be pinned to a fixed instant in a test,
 * and it is the same boundary `DayLayout` keeps.
 *
 * The hours a day is worth counting arrive the same way, as a [FreeWindow]. They used to be
 * constants in this file; they are now Olda's, and the default keeps what Phase 2 chose, so
 * every call that does not care still means what it meant.
 */

/**
 * Whether this event is part of the routine Olda does not count against a free day.
 *
 * Either half alone misses most of it: Gym and "10 minut pro sebe" repeat weekly, while
 * "Ráno · Matematika" never repeats — each day is a different topic — and is caught only by the
 * calendar it lives on.
 */
fun isRoutine(instance: EventInstance, choices: CalendarChoices): Boolean =
    instance.recurring || choices.isRoutineCalendar(instance.calendarId)

/**
 * Minutes of [day] inside [window] that nothing is booked over, counting from [now].
 *
 * Time that has gone is not free time, so today starts at the clock rather than at the window's
 * own start, and a day already over has nothing left. All-day events take no time at all: a
 * birthday is not a commitment, and treating one as a whole booked day would black it out.
 */
fun freeMinutesOn(
    day: LocalDate,
    instances: List<EventInstance>,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int {
    val from = usableStart(day, now, window) ?: return 0
    val to = window.endMinute
    val booked = instances
        .filter { !it.allDay && it.occursOn(day) }
        .map { span(it, day, window) }
        .map { (start, end) -> maxOf(start, from) to minOf(end, to) }
        .filter { (start, end) -> end > start }
        .sortedBy { it.first }

    var free = to - from
    var coveredTo = from
    for ((start, end) in booked) {
        if (end <= coveredTo) continue
        free -= end - maxOf(start, coveredTo)
        coveredTo = end
    }
    return free
}

/**
 * Whether [day] is one Olda would call his: nothing on it but the routine.
 *
 * A day that is over is not free, however empty it was — the question is always about time he
 * still has. An event that falls wholly outside [window] is not on the day as far as this
 * question goes, for the same reason it costs no free minutes: a 04:00 alarm is not a day spent.
 */
fun isFreeDay(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Boolean {
    if (usableStart(day, now, window) == null) return false
    return instances
        .filter { !it.allDay && it.occursOn(day) && inWindow(it, day, window) }
        .all { isRoutine(it, choices) }
}

/** Free minutes across several days, each counted as [freeMinutesOn] counts it. */
fun freeMinutesOver(
    days: List<LocalDate>,
    instances: List<EventInstance>,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int = days.sumOf { freeMinutesOn(it, instances, now, window) }

/** How many of [days] are free, as [isFreeDay] decides it. */
fun freeDaysOver(
    days: List<LocalDate>,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int = days.count { isFreeDay(it, instances, choices, now, window) }

/** Where the countable part of [day] begins, or null when the day is already over. */
private fun usableStart(day: LocalDate, now: LocalDateTime, window: FreeWindow): Int? {
    val today = now.toLocalDate()
    if (day < today) return null
    if (day > today) return window.startMinute
    val clock = minutes(now.toLocalTime()).coerceIn(window.startMinute, window.endMinute)
    return if (clock >= window.endMinute) null else clock
}

/** Whether any part of this event falls inside the window on [day]. */
private fun inWindow(instance: EventInstance, day: LocalDate, window: FreeWindow): Boolean {
    val (start, end) = span(instance, day, window)
    return end > window.startMinute && start < window.endMinute
}

/** Where an event sits on [day] in minutes from midnight, clipped to the day at both ends. */
private fun span(instance: EventInstance, day: LocalDate, window: FreeWindow): Pair<Int, Int> {
    val start = if (instance.start.toLocalDate() < day) 0 else minutes(instance.start.toLocalTime())
    val end = when {
        instance.end.toLocalDate() > day -> window.endMinute
        else -> minutes(instance.end.toLocalTime())
    }
    return start to end
}

private fun minutes(time: LocalTime): Int = time.hour * 60 + time.minute
