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
 */

/** The start of a day worth counting. */
val DAY_START: LocalTime = LocalTime.of(6, 0)

/** The end of one. */
val DAY_END: LocalTime = LocalTime.of(22, 0)

/**
 * Sixteen hours.
 *
 * Olda's, not the spec's original 8:00–20:00: forty of his hundred-odd monthly events start in
 * the six o'clock hour, and at 8–20 his busiest hour would not appear on the Week screen at all.
 */
const val WINDOW_MINUTES = 960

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
 * Minutes of [day] inside the window that nothing is booked over, counting from [now].
 *
 * Time that has gone is not free time, so today starts at the clock rather than at 06:00 and a
 * day already over has nothing left. All-day events take no time at all: a birthday is not a
 * commitment, and treating one as sixteen booked hours would black out the day.
 */
fun freeMinutesOn(day: LocalDate, instances: List<EventInstance>, now: LocalDateTime): Int {
    val from = usableStart(day, now) ?: return 0
    val to = minutes(DAY_END)
    val booked = instances
        .filter { !it.allDay && it.occursOn(day) }
        .map { span(it, day) }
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
 * still has.
 */
fun isFreeDay(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
): Boolean {
    if (usableStart(day, now) == null) return false
    return instances
        .filter { !it.allDay && it.occursOn(day) }
        .all { isRoutine(it, choices) }
}

/** Free minutes across several days, each counted as [freeMinutesOn] counts it. */
fun freeMinutesOver(days: List<LocalDate>, instances: List<EventInstance>, now: LocalDateTime): Int =
    days.sumOf { freeMinutesOn(it, instances, now) }

/** How many of [days] are free, as [isFreeDay] decides it. */
fun freeDaysOver(
    days: List<LocalDate>,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
): Int = days.count { isFreeDay(it, instances, choices, now) }

/** Where the countable part of [day] begins, or null when the day is already over. */
private fun usableStart(day: LocalDate, now: LocalDateTime): Int? {
    val today = now.toLocalDate()
    if (day < today) return null
    if (day > today) return minutes(DAY_START)
    val clock = minutes(now.toLocalTime()).coerceIn(minutes(DAY_START), minutes(DAY_END))
    return if (clock >= minutes(DAY_END)) null else clock
}

/** Where an event sits on [day] in minutes from midnight, clipped to the day at both ends. */
private fun span(instance: EventInstance, day: LocalDate): Pair<Int, Int> {
    val start = if (instance.start.toLocalDate() < day) 0 else minutes(instance.start.toLocalTime())
    val end = when {
        instance.end.toLocalDate() > day -> minutes(DAY_END)
        else -> minutes(instance.end.toLocalTime())
    }
    return start to end
}

private fun minutes(time: LocalTime): Int = time.hour * 60 + time.minute
