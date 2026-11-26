package cz.olda.doday.ui.day

import org.junit.Test
import java.time.LocalDate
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

    /** A date beyond the pager still lands on a real page rather than off the end. */
    @Test fun aDateBeyondTheEndsIsHeldAtTheEnd() {
        assertEquals(DAYS_EITHER_WAY * 2, pageOf(today, today.plusYears(5)))
        assertEquals(0, pageOf(today, today.minusYears(5)))
    }
}
