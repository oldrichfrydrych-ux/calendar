package cz.olda.doday.ui.inbox

import cz.olda.doday.ui.week.weekOf
import java.time.LocalDate

/**
 * The week the Inbox is about, and the one window of events everything on it is read from.
 *
 * [days] is the week itself — Monday to Sunday, the week Týden draws — and what the bars and a
 * week goal's count cover. [from] and [toExclusive] are wider on purpose: a month goal needs the
 * whole calendar month, and a preferred hour needs a few weeks of the goal's history behind it.
 * One window rather than three, because three reads of the same provider at three widths would
 * be three answers that can disagree about the same Tuesday.
 */
data class InboxWeek(
    val days: List<LocalDate>,
    val from: LocalDate,
    val toExclusive: LocalDate,
)

/** How far back a preferred hour is worth reading: a month of the goal's own history. */
private const val HISTORY_WEEKS = 4L

/**
 * How far ahead Plán can be walked, and so how far the events have to be fetched.
 *
 * A month from today rather than to the end of this one: on the thirtieth of November the week
 * that needs planning is almost entirely in December, and a window that stopped at the month's
 * edge left Plán's forward arrow doing nothing.
 */
private const val PLANNING_MONTHS = 1L

/**
 * The window around [today].
 *
 * Both ends take whichever reaches further, the month or the week, so a week that straddles a
 * month edge is covered whole: on the first of December the week reaches back into November, and
 * on the thirty-first it reaches into January.
 */
fun inboxWeek(today: LocalDate): InboxWeek {
    val days = weekOf(today)
    return InboxWeek(
        days = days,
        from = minOf(today.withDayOfMonth(1), days.first().minusWeeks(HISTORY_WEEKS)),
        toExclusive = maxOf(
            today.withDayOfMonth(today.lengthOfMonth()),
            days.last(),
            today.plusMonths(PLANNING_MONTHS),
        ).plusDays(1),
    )
}
