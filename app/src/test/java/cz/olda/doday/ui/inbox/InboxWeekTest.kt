package cz.olda.doday.ui.inbox

import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The one window of events the whole Inbox screen is read from.
 *
 * One rather than three — the week for the bars, the month for a month goal, a few weeks back
 * for a preferred hour — because three reads of the same provider at three widths would be three
 * answers that can disagree about the same Tuesday. So the window has to be wide enough for the
 * widest question asked of it, and that is what this pins.
 */
class InboxWeekTest {

    /** A Tuesday, and the first of the month: the week reaches back into November. */
    private val today: LocalDate = LocalDate.of(2026, 12, 1)

    @Test fun theWeekIsMondayToSunday() {
        val week = inboxWeek(today)

        assertEquals(7, week.days.size)
        assertEquals(LocalDate.of(2026, 11, 30), week.days.first())
        assertEquals(LocalDate.of(2026, 12, 6), week.days.last())
    }

    @Test fun theWindowCoversTheMonthAndFourWeeksBack() {
        val week = inboxWeek(today)

        assertEquals(LocalDate.of(2026, 11, 2), week.from)
        assertEquals(LocalDate.of(2027, 1, 2), week.toExclusive)
    }

    /**
     * And a month ahead, because that is as far as Plán's arrow walks.
     *
     * Stopping at the end of this month left the arrow doing nothing on the last days of one —
     * exactly when the week that needs planning is in the next.
     */
    @Test fun theWindowReachesAMonthAhead() {
        val week = inboxWeek(LocalDate.of(2026, 11, 30))

        assertTrue(
            week.toExclusive > LocalDate.of(2026, 12, 30),
            "it stopped at " + week.toExclusive,
        )
    }

    @Test fun aWeekStraddlingAMonthIsCoveredWhole() {
        val week = inboxWeek(LocalDate.of(2026, 12, 2))

        assertEquals(LocalDate.of(2026, 11, 30), week.days.first())
        assertTrue(week.from <= LocalDate.of(2026, 11, 30), "the Monday is outside the window")
        assertTrue(week.toExclusive > LocalDate.of(2026, 12, 31), "the month is cut short")
    }

    /** The last day of a month sits in a week that mostly belongs to the next one. */
    @Test fun aWeekAtTheEndOfAMonthReachesIntoTheNext() {
        val week = inboxWeek(LocalDate.of(2026, 12, 31))

        assertEquals(LocalDate.of(2027, 1, 3), week.days.last())
        assertTrue(week.toExclusive > week.days.last(), "the Sunday is outside the window")
    }
}
