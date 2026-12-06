package cz.olda.doday.ui.inbox

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cz.olda.doday.R
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.format.DayFormats
import java.time.LocalDateTime

/**
 * The words two screens say about a goal, written once.
 *
 * The Inbox's row and Týden's "Najdi čas tento týden" ask Olda the same two things — how it is
 * going, and when it could go — and a goal that reads "1 ze 2 tento týden" on one screen and
 * something else on the other would read as two different facts.
 */

/** "1 ze 2 tento týden", with the preposition the target number takes. */
@Composable
fun goalCounting(goal: Goal, done: Int): String = stringResource(
    when (czechCount(goal.timesPerPeriod)) {
        CzechCount.ONE -> R.string.inbox_goal_count_one
        CzechCount.FEW -> R.string.inbox_goal_count_few
        CzechCount.MANY -> R.string.inbox_goal_count_many
    },
    done,
    goal.timesPerPeriod,
    stringResource(goal.periodSaying()),
)

/**
 * The stretch this goal is counted over: "tento týden" or "tento měsíc".
 *
 * The count and the "nevejde se" line both used to say the week whatever the goal's period was,
 * so a monthly goal showed a month's number under a sentence about this week.
 */
@StringRes
fun Goal.periodSaying(): Int = when (period) {
    GoalPeriod.WEEK -> R.string.inbox_this_week
    GoalPeriod.MONTH -> R.string.inbox_this_month
}

/**
 * "čt 3. 18:00" — a weekday, the day of month and a time.
 *
 * The day of month because a weekday alone repeats: a monthly goal's chip can be three weeks
 * out, and its counted events can be four Thursdays, which "čt 18:00" four times over does not
 * tell apart. Telling them apart is the whole reason the Inbox's row opens.
 */
@Composable
fun slotSaying(at: LocalDateTime): String = stringResource(
    R.string.inbox_when,
    DayFormats.weekdayShort(at.toLocalDate()),
    DayFormats.dayOfMonth(at.toLocalDate()),
    DayFormats.time(at.toLocalTime()),
)
