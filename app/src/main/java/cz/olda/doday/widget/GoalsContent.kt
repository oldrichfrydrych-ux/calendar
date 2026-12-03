package cz.olda.doday.widget

import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.inbox.counted
import cz.olda.doday.ui.inbox.periodOf
import java.time.LocalDate
import java.time.temporal.WeekFields

/** A marker, not words: the provider turns it into "Žádné pravidelné cíle". */
internal const val NO_GOALS = "NO_GOALS"

/** Header marker, followed by `:` and the ISO week number. */
internal const val GOALS_WEEK = "GOALS_WEEK"

/** Header marker, followed by `:` and the month, 1 to 12. */
internal const val GOALS_MONTH = "GOALS_MONTH"

/** One goal, as the home screen needs it: a ring and a line of words. */
internal class GoalRowContent(
    val title: String,
    val done: Int,
    val target: Int,
    val period: GoalPeriod,
) {
    /** How full the ring is drawn, never past the whole way round. */
    val fraction: Float
        get() = if (target <= 0) 0f else (done.toFloat() / target).coerceIn(0f, 1f)
}

/**
 * What Cíle says, as plain data.
 *
 * Every figure comes from the Inbox's own `counted` over the Inbox's own `periodOf`, called
 * here rather than reimplemented: two counts of one week that disagreed would leave Olda with
 * no way of telling which screen had it right.
 */
internal class GoalsContent(
    /** [GOALS_WEEK] or [GOALS_MONTH] and the number, which the provider turns into Czech. */
    val header: String,
    val rows: List<GoalRowContent>,
    /** [NO_GOALS] when he has set none, else null. */
    val emptyLabel: String?,
)

internal fun goalsContent(data: WidgetData, today: LocalDate, rows: Int): GoalsContent {
    val all = data.goals.map { goal ->
        GoalRowContent(
            title = goal.title,
            done = counted(goal, data.events, periodOf(goal, today)).size,
            target = goal.timesPerPeriod,
            period = goal.period,
        ) to goal
    }
    // Furthest behind first, and the longest among equals, as `slots` breaks that tie. `slots`
    // itself sorts the other way round — it is handing out one evening at a time, so the goal
    // one occurrence short is the one a single slot rescues. This is a status list, and the
    // question it answers is what needs attention, so a met goal belongs at the bottom rather
    // than, as `slots`' own order would have it, at the very top.
    val ordered = all
        .sortedWith(
            compareByDescending<Pair<GoalRowContent, Goal>> { it.first.target - it.first.done }
                .thenByDescending { it.second.lengthMinutes },
        )
        .map { it.first }
        .take(rows.coerceAtLeast(0))

    return GoalsContent(
        header = header(ordered, today),
        rows = ordered,
        emptyLabel = NO_GOALS.takeIf { data.goals.isEmpty() },
    )
}

/**
 * The stretch the card is about.
 *
 * The week, unless every row on it is monthly — a header saying "49. týden" above nothing but
 * monthly goals would name a period none of the figures under it are counted over.
 */
private fun header(rows: List<GoalRowContent>, today: LocalDate): String =
    if (rows.isNotEmpty() && rows.all { it.period == GoalPeriod.MONTH }) {
        "$GOALS_MONTH:${today.monthValue}"
    } else {
        "$GOALS_WEEK:${today.get(WeekFields.ISO.weekOfWeekBasedYear())}"
    }
