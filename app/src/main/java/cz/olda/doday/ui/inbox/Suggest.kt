package cz.olda.doday.ui.inbox

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.ui.day.MINUTES_IN_A_DAY
import cz.olda.doday.ui.day.snappedMinute
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.isAway
import cz.olda.doday.ui.free.span
import cz.olda.doday.ui.day.Ghost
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
        // Snapping a quarter to nine at night rounds up past midnight, and 1440 is not a time of
        // day. A goal he has only ever done that late has no preferred hour inside his window
        // anyway, so dropping it is the same answer without the crash.
        ?.takeIf { it in 0 until MINUTES_IN_A_DAY }
    val open = days.sorted().filter { day -> !isAway(day, instances, choices) }

    if (preferred != null) {
        for (day in open) {
            val holds = roomyGaps(day, instances, from, window, goal.lengthMinutes)
                .any { (start, end) -> preferred >= start && preferred + goal.lengthMinutes <= end }
            if (!holds) continue
            val slot = LocalDateTime.of(day, at(preferred))
            if (slot !in taken) return slot
        }
    }

    for (day in open) {
        val wanted = roomyGaps(day, instances, from, window, goal.lengthMinutes)
            .map { (start, end) -> startIn(start, end, goal.lengthMinutes, preferred) }
        // An evening slot first, then the earliest there is. On the gap's chosen start rather
        // than the gap's own start: a wide-open day is one gap beginning at six in the morning,
        // and preferring gaps that *start* late would offer him the gym at six.
        for (minute in wanted.filter { it >= EVENING } + wanted.filter { it < EVENING }) {
            val slot = LocalDateTime.of(day, at(minute))
            if (slot !in taken) return slot
        }
    }
    return null
}

/**
 * Where in a gap the slot goes: the hour it usually has, else the evening, else the gap's start.
 *
 * The evening rather than the beginning, because a goal is something he does after the day is
 * over — but only when it still fits before the gap closes.
 */
private fun startIn(gapStart: Int, gapEnd: Int, length: Int, preferred: Int?): Int {
    if (preferred != null && preferred >= gapStart && preferred + length <= gapEnd) return preferred
    val evening = maxOf(gapStart, EVENING)
    return if (evening + length <= gapEnd) evening else gapStart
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
    // A slot handed out is an hour and a half of his evening, not a minute. Held as something
    // booked so the next goal's gaps close around it: two goals offered 18:00 and 18:30 differ
    // by the letter of "never the same minute" and double-book him if he accepts both.
    val held = mutableListOf<EventInstance>()
    val answer = LinkedHashMap<String, LocalDateTime?>()
    for (goal in behind) {
        val slot = suggest(
            goal = goal,
            days = daysOf(today, periodOf(goal, today).endInclusive),
            instances = instances + held,
            choices = choices,
            taken = taken,
            from = from,
            window = window,
        )
        if (slot != null) {
            taken += slot
            held += holding(goal, slot)
        }
        answer[goal.id] = slot
    }
    return answer
}

/**
 * A slot already offered, as an event that takes its time up.
 *
 * Deliberately untitled: a goal is matched on its title, and a held slot carrying the goal's own
 * word would turn up in the next goal's history and move its preferred hour. No needle matches
 * the empty string, because `counted` refuses a blank one.
 */
private fun holding(goal: Goal, at: LocalDateTime) = EventInstance(
    eventId = 0,
    calendarId = 0,
    title = "",
    location = null,
    description = null,
    allDay = false,
    start = at,
    end = at.plusMinutes(goal.lengthMinutes.toLong()),
    color = 0,
    recurring = false,
    beginMillis = 0,
)

/** Every goal occurrence there has ever been, which is what a preferred hour is read from. */
private val EVER: ClosedRange<LocalDate> = LocalDate.MIN..LocalDate.MAX

private fun daysOf(from: LocalDate, to: LocalDate): List<LocalDate> =
    generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()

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

/**
 * The same suggestions as drawable things: one per goal that [slots] found a time for, in the
 * order [goals] itself is in — which is what the shell did before this was lifted out of it,
 * and what the Inbox, Plán and the ghosts all read.
 *
 * This exists so that the app and the home screen cannot offer Olda two different Tuesdays. It
 * was built inside `DoDayApp`'s composition, where a widget could never reach it; now the shell
 * and the widgets call the same function over the same `slots`.
 *
 * It knows nothing about the goals Olda has waved away. That set lives in the shell's memory and
 * is written nowhere, so a widget could not honour it even if this tried — the shell filters its
 * own ghosts, and the Inbox still reads a dismissed goal's time from the unfiltered list.
 */
fun ghostsFor(
    goals: List<Goal>,
    counted: (Goal) -> Int,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): List<Ghost> {
    val at = slots(
        goals = goals,
        counted = counted,
        instances = instances,
        choices = choices,
        from = now,
        window = window,
    )
    return goals.mapNotNull { goal ->
        val time = at[goal.id] ?: return@mapNotNull null
        Ghost(goalId = goal.id, title = goal.title, at = time, lengthMinutes = goal.lengthMinutes)
    }
}

/**
 * One goal's suggestion, as Týden draws it: the time Do-day would give it, and one other day.
 *
 * [at] is `slots`' own answer and never a second opinion — the Inbox's chip, the ghosts in Den
 * and Agenda, the widgets and this all read the same minute. [orElse] is there because a single
 * offer is a yes-or-no and a week is not: it is null when the week has nothing else to give.
 */
data class Offer(
    val goalId: String,
    val title: String,
    val lengthMinutes: Int,
    val at: LocalDateTime,
    val orElse: LocalDateTime?,
)

/**
 * Every goal that is behind, with the time it would get and one other day to fall back on.
 *
 * The fall-back is the same question asked again with the chosen day struck off, so "or else"
 * always means another day — two chips an hour apart would offer him two halves of one evening
 * and call it a choice. Each one joins the next call's `taken` and is held as busy exactly as a
 * first offer is, so of the two times per goal no two are ever the same minute: he can accept
 * any of them, in any order, without being sent to a place he already is.
 *
 * In the order [goals] came in, like [ghostsFor], because the screen decides its own order.
 */
fun offersFor(
    goals: List<Goal>,
    counted: (Goal) -> Int,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): List<Offer> {
    val today = now.toLocalDate()
    val first = slots(
        goals = goals,
        counted = counted,
        instances = instances,
        choices = choices,
        from = now,
        window = window,
    )

    val taken = first.values.filterNotNull().toMutableList()
    val held = goals.mapNotNull { goal -> first[goal.id]?.let { holding(goal, it) } }.toMutableList()

    return goals.mapNotNull { goal ->
        val at = first[goal.id] ?: return@mapNotNull null
        val elsewhere = daysOf(today, periodOf(goal, today).endInclusive)
            .filter { it != at.toLocalDate() }
        val orElse = suggest(
            goal = goal,
            days = elsewhere,
            instances = instances + held,
            choices = choices,
            taken = taken,
            from = now,
            window = window,
        )
        if (orElse != null) {
            taken += orElse
            held += holding(goal, orElse)
        }
        Offer(
            goalId = goal.id,
            title = goal.title,
            lengthMinutes = goal.lengthMinutes,
            at = at,
            orElse = orElse,
        )
    }
}
