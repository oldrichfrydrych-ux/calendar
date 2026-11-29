package cz.olda.doday.ui.inbox

import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.format.folded
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * The stretch of days a goal is counted over, around [today].
 *
 * A week is Monday to Sunday, because that is what Olda's week view shows; a month is the
 * calendar month end to end. Both inclusive, and neither cares about the other: the week of
 * 1 December 2026 reaches back into November, and should.
 */
fun periodOf(goal: Goal, today: LocalDate): ClosedRange<LocalDate> = when (goal.period) {
    GoalPeriod.WEEK ->
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))..
            today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    GoalPeriod.MONTH ->
        today.withDayOfMonth(1)..today.withDayOfMonth(today.lengthOfMonth())
}

/**
 * The events in [period] that count towards [goal], earliest first.
 *
 * The events themselves rather than a number, because the row shows Olda which ones it counted:
 * a count he cannot check is a count he has to trust, and a plain substring match will sometimes
 * catch an event he did not mean ("Gym" catches "Gymnázium"). Showing them is how he notices.
 *
 * Matched on the folded title containing the folded goal title, and on nothing else — no
 * calendar, no colour, no length. He writes "Ráno · Matematika" and means his goal.
 *
 * A blank goal title counts nothing, although every string contains "": a goal he has not
 * finished naming yet would otherwise count his whole week.
 */
fun counted(
    goal: Goal,
    instances: List<EventInstance>,
    period: ClosedRange<LocalDate>,
): List<EventInstance> {
    val needle = goal.title.trim().folded()
    if (needle.isEmpty()) return emptyList()
    return instances
        .filter { it.firstDay in period && needle in it.title.folded() }
        .sortedBy { it.start }
}
