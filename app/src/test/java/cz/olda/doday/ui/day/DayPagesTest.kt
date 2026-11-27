package cz.olda.doday.ui.day

import cz.olda.doday.ui.month.monthGrid
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertEquals

/**
 * Which page of the Day pager shows which date.
 *
 * Worth its own arithmetic because the obvious spelling is wrong: `LocalDate.until(LocalDate)`
 * returns a `Period`, whose `days` is the day-of-month part and not the number of days. A month
 * out it reads 0, and the pager drags itself back to today while the week strip still says
 * otherwise — the view silently showing a different day than the one it is labelled with.
 */
class DayPagesTest {

    private val today: LocalDate = LocalDate.of(2026, 11, 26)

    @Test fun todayIsTheMiddlePage() {
        assertEquals(DAYS_EITHER_WAY, pageOf(today, today))
        assertEquals(today, dateOf(today, DAYS_EITHER_WAY))
    }

    @Test fun aPageIsADay() {
        assertEquals(DAYS_EITHER_WAY + 1, pageOf(today, today.plusDays(1)))
        assertEquals(DAYS_EITHER_WAY - 1, pageOf(today, today.minusDays(1)))
    }

    /** The cases the `Period.days` spelling got wrong: whole months, and over a month out. */
    @Test fun aMonthOutIsThirtyPagesOutNotNone() {
        assertEquals(DAYS_EITHER_WAY + 30, pageOf(today, today.plusDays(30)))
        assertEquals(DAYS_EITHER_WAY + 31, pageOf(today, today.plusDays(31)))
        assertEquals(DAYS_EITHER_WAY + 40, pageOf(today, today.plusDays(40)))
        assertEquals(DAYS_EITHER_WAY - 40, pageOf(today, today.minusDays(40)))
    }

    @Test fun thePageAndTheDateAgreeAllTheWayToTheEnds() {
        for (offset in listOf(-365, -200, -31, -30, -1, 0, 1, 30, 31, 200, 365)) {
            val date = today.plusDays(offset.toLong())
            val page = pageOf(today, date)

            assertEquals(DAYS_EITHER_WAY + offset, page, "page for $offset days out")
            assertEquals(date, dateOf(today, page), "date back from the page for $offset days out")
        }
    }

    /**
     * Every day the other two levels can open has a page of its own.
     *
     * Měsíc pages twelve months, and the last of those grids runs on into the month after it:
     * 380 days out from a late-November today. Clamped at 365, the two taps that zoom into a
     * cell opened a day up to a fortnight earlier than the one tapped, and said nothing.
     */
    @Test fun everyDayTheOtherLevelsCanOpenHasItsOwnPage() {
        val furthest = monthGrid(YearMonth.from(today).plusMonths(12)).last()
        val earliest = monthGrid(YearMonth.from(today).minusMonths(12)).first()

        assertEquals(furthest, dateOf(today, pageOf(today, furthest)))
        assertEquals(earliest, dateOf(today, pageOf(today, earliest)))
    }

    /** A date beyond the pager still lands on a real page rather than off the end. */
    @Test fun aDateBeyondTheEndsIsHeldAtTheEnd() {
        assertEquals(DAYS_EITHER_WAY * 2, pageOf(today, today.plusYears(5)))
        assertEquals(0, pageOf(today, today.minusYears(5)))
    }
}
