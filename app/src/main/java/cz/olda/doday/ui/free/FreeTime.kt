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
 * Whether [day] is one Olda is not there for: it carries an all-day event that is not routine.
 *
 * Leave, a conference, a trip. Such a day costs him the whole of it, hours and all — his call on
 * 29 November, reversing the rule Phases 2 and 3 both carried as an open question. Until then an
 * all-day event consumed no hours, so a week away read as marked *and* sixteen hours free a day,
 * and Phase 4's suggester had to refuse those days by itself while the bar beside it drew them
 * wide open. One rule now, in one place, which is why the suggester reads this too.
 *
 * A birthday or a name day is not that: it repeats, or it sits on a calendar he has marked as
 * routine, and [isRoutine] lets it through.
 */
fun isAway(day: LocalDate, instances: List<EventInstance>, choices: CalendarChoices): Boolean =
    instances.any { it.allDay && it.occursOn(day) && !isRoutine(it, choices) }

/**
 * Minutes of [day] inside [window] that nothing is booked over, counting from [now].
 *
 * Time that has gone is not free time, so today starts at the clock rather than at the window's
 * own start, and a day already over has nothing left.
 *
 * A day carrying a non-routine all-day event has none: that is leave, or a conference, and it
 * takes the whole day — Olda's call, 29 November. A routine all-day event takes nothing, because
 * a birthday is not a commitment and blacking out its day would be absurd. Which is which is
 * what [choices] answers, together with whether the event repeats.
 */
fun freeMinutesOn(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int {
    val from = usableStart(day, now, window) ?: return 0
    if (isAway(day, instances, choices)) return 0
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
 * still has. Every event on the day counts, including one wholly outside [window]: Olda's call,
 * 28 November. This asks a different question from [freeMinutesOn] — not "how many of my hours
 * are left" but "is this day mine" — and the dentist at seven in the morning answers it, even
 * though he takes none of the hours the window counts.
 *
 * All-day events count too, as of 29 November: leave takes the day. A birthday still does not,
 * because [isRoutine] lets a repeating event through.
 */
fun isFreeDay(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Boolean = isFreeOf(day, instances.filter { it.occursOn(day) }, choices, now, window)

/**
 * The rule itself, over the events of one day.
 *
 * Both ways of asking answer with this, so a count read from an index cannot drift from a day
 * asked about on its own.
 */
private fun isFreeOf(
    day: LocalDate,
    onDay: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow,
): Boolean {
    if (usableStart(day, now, window) == null) return false
    return onDay.all { isRoutine(it, choices) }
}

/** Free minutes across several days, each counted as [freeMinutesOn] counts it. */
fun freeMinutesOver(
    days: List<LocalDate>,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int = days.sumOf { freeMinutesOn(it, instances, choices, now, window) }

/** How many of [days] are free, as [isFreeDay] decides it. */
fun freeDaysOver(
    days: List<LocalDate>,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int = days.count { isFreeDay(it, instances, choices, now, window) }

/**
 * The same count, read from an index of what is on each day.
 *
 * Měsíc's header counts a month of days and draws on the same frame as the grid below it. Over
 * the list, each of those thirty-one days walks the whole month's events; over an index built
 * once (`eventsByDay`), each day reads only its own. The rule is unchanged — the days are
 * counted by the same [isFreeDay] as before.
 */
fun freeDaysOver(
    days: List<LocalDate>,
    byDay: Map<LocalDate, List<EventInstance>>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Int = days.count { isFreeOf(it, byDay[it].orEmpty(), choices, now, window) }

/**
 * Where the countable part of [day] begins, or null when the day is already over.
 *
 * Internal rather than private because `ui/inbox/Suggest.kt` answers where a day is free and has
 * to agree with how much of it is: a gap offered inside an hour this function has already
 * written off would be a slot Olda is told he has and does not.
 */
internal fun usableStart(day: LocalDate, now: LocalDateTime, window: FreeWindow): Int? {
    val today = now.toLocalDate()
    if (day < today) return null
    if (day > today) return window.startMinute
    val clock = minutes(now.toLocalTime()).coerceIn(window.startMinute, window.endMinute)
    return if (clock >= window.endMinute) null else clock
}

/**
 * Where an event sits on [day] in minutes from midnight, clipped to the day at both ends.
 *
 * Internal for the same reason as [usableStart].
 */
internal fun span(instance: EventInstance, day: LocalDate, window: FreeWindow): Pair<Int, Int> {
    val start = if (instance.start.toLocalDate() < day) 0 else minutes(instance.start.toLocalTime())
    val end = when {
        instance.end.toLocalDate() > day -> window.endMinute
        else -> minutes(instance.end.toLocalTime())
    }
    return start to end
}

private fun minutes(time: LocalTime): Int = time.hour * 60 + time.minute
