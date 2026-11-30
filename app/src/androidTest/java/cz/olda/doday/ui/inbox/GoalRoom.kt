package cz.olda.doday.ui.inbox

import cz.olda.doday.data.Goal
import cz.olda.doday.ui.free.FreeWindow
import java.time.LocalDateTime

/**
 * Whether [goal] has honestly run out of days to be suggested in.
 *
 * Tests that look at a suggestion need there to be one, and the suggester only offers days
 * inside the goal's own period. On the last day of that period — the 30th for a month goal,
 * a Sunday for a week one — the whole period is this one day, and once the clock is within
 * the goal's own length of the free window's end, there is nowhere left to put it. Nothing is
 * broken then: there is simply nothing to look at, which is a reason to step aside with
 * `assumeFalse` rather than to fail.
 *
 * Deliberately narrow. An empty answer at any other hour is a fault in the suggester, and the
 * tests still stop on it.
 */
fun noRoomLeftInThePeriod(
    goal: Goal,
    now: LocalDateTime = LocalDateTime.now(),
    window: FreeWindow = FreeWindow.Default,
): Boolean {
    val today = now.toLocalDate()
    val lastDay = today == periodOf(goal, today).endInclusive
    return lastDay && now.toLocalTime() > window.end.minusMinutes(goal.lengthMinutes.toLong())
}
