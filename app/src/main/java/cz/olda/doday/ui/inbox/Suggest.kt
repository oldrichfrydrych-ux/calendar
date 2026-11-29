package cz.olda.doday.ui.inbox

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.ui.day.snappedMinute
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.isRoutine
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

/** From this hour on, an evening gap is the one a goal belongs in. */
private const val EVENING = 17 * 60

/**
 * The one time Do-day would put [goal] at, or null when nothing in [days] fits.
 *
 * One slot, not a plan: Phase 5 is where a week gets arranged. The rules, in order, are all
 * about not offering something Olda would have to decline — a slot he declines is worse than no
 * slot at all:
 *
 * - never in the past, never outside [window], never a gap too short to hold the goal;
 * - never a day carrying a non-routine all-day event, because that is a day he is not there and
 *   the grid being empty does not make it free;
 * - the earliest day whose gaps can hold the goal at the hour it usually has wins;
 * - failing that, the earliest day with any long-enough gap, preferring one that starts in the
 *   evening;
 * - inside a gap, the preferred hour snapped to the quarter, or the gap's own start when the
 *   preferred hour leaves too little room after it;
 * - never a slot in [taken], so two goals are never sent to the same minute.
 */
fun suggest(
    goal: Goal,
    days: List<LocalDate>,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    taken: List<LocalDateTime>,
    from: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): LocalDateTime? {
    if (goal.lengthMinutes <= 0) return null
    val preferred = preferredHour(counted(goal, instances, EVER), from)
        ?.let { snappedMinute(minutesOf(it)) }
    val open = days.sorted().filter { day -> !isAway(day, instances, choices) }

    if (preferred != null) {
        for (day in open) {
            val holds = roomyGaps(day, instances, from, window, goal.lengthMinutes)
                .any { (start, end) -> preferred >= start && preferred + goal.lengthMinutes <= end }
            val slot = LocalDateTime.of(day, at(preferred))
            if (holds && slot !in taken) return slot
        }
    }

    for (day in open) {
        val roomy = roomyGaps(day, instances, from, window, goal.lengthMinutes)
        val evenings = roomy.filter { it.first >= EVENING } + roomy.filter { it.first < EVENING }
        for ((start, end) in evenings) {
            val wanted = preferred?.takeIf { it >= start && it + goal.lengthMinutes <= end }
            val slot = LocalDateTime.of(day, at(wanted ?: start))
            if (slot !in taken) return slot
        }
    }
    return null
}

/**
 * One slot for each goal that is behind, by goal id.
 *
 * A goal already at its target is absent from the map rather than mapped to null: the screen
 * reads this to decide whether to show a chip at all, and absent says "nothing to offer" while
 * null says "behind, and nowhere to put it".
 *
 * The cross-goal order lives here so no screen has to know it. Goals with the least room left to
 * catch up go first — a goal missing one occurrence is saved by one slot, a goal missing three is
 * not — and the longest first among equals, because the long one has fewer gaps to choose from.
 * Each answer joins the next call's `taken`.
 *
 * How many each goal has already done arrives as [counted] rather than being worked out here:
 * the caller already has the week's events and has counted them for the row it is drawing.
 */
fun slots(
    goals: List<Goal>,
    counted: (Goal) -> Int,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    from: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): Map<String, LocalDateTime?> {
    val today = from.toLocalDate()
    val behind = goals
        .filter { counted(it) < it.timesPerPeriod }
        .sortedWith(compareBy({ it.timesPerPeriod - counted(it) }, { -it.lengthMinutes }))

    val taken = mutableListOf<LocalDateTime>()
    val answer = LinkedHashMap<String, LocalDateTime?>()
    for (goal in behind) {
        val slot = suggest(
            goal = goal,
            days = daysOf(today, periodOf(goal, today).endInclusive),
            instances = instances,
            choices = choices,
            taken = taken,
            from = from,
            window = window,
        )
        if (slot != null) taken += slot
        answer[goal.id] = slot
    }
    return answer
}

/** Every goal occurrence there has ever been, which is what a preferred hour is read from. */
private val EVER: ClosedRange<LocalDate> = LocalDate.MIN..LocalDate.MAX

private fun daysOf(from: LocalDate, to: LocalDate): List<LocalDate> =
    generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()

private fun isAway(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
): Boolean = instances.any { it.allDay && it.occursOn(day) && !isRoutine(it, choices) }

/** The day's gaps as minute pairs, only the ones long enough to hold [length]. */
private fun roomyGaps(
    day: LocalDate,
    instances: List<EventInstance>,
    from: LocalDateTime,
    window: FreeWindow,
    length: Int,
): List<Pair<Int, Int>> = gaps(day, instances, from, window)
    .map { minutesOf(it.start) to minutesOf(it.endInclusive) }
    .filter { (start, end) -> end - start >= length }

private fun minutesOf(time: LocalTime): Int = time.hour * 60 + time.minute

private fun at(minutes: Int): LocalTime = LocalTime.of(minutes / 60, minutes % 60)
