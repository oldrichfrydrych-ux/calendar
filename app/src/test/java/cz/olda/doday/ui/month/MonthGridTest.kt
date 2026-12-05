package cz.olda.doday.ui.month

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The month's six weeks, and which days earn a dot.
 *
 * A dot means "something outside the routine", not "something". Olda's routine puts an event on
 * all thirty days, so a dot per event would fill every cell and hide the free days — the one
 * thing he opens this screen for.
 */
class MonthGridTest {

    private val routineCalendar = 36L
    private val ordinary = 15L
    private val other = 27L
    private val choices = CalendarChoices(
        listOf(
            CalendarChoice(routineCalendar, CalendarColor.TASKS, routine = true),
            CalendarChoice(ordinary, CalendarColor.PERSONAL),
            CalendarChoice(other, CalendarColor.FAMILY),
        ),
    )

    private val day = LocalDate.of(2026, 12, 1)

    /** An event that covers several days, which is what a trip or leave looks like. */
    private fun spanning(id: Long, from: LocalDate, to: LocalDate) = EventInstance(
        eventId = id,
        calendarId = ordinary,
        title = "Event $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(from, LocalTime.of(9, 0)),
        end = LocalDateTime.of(to, LocalTime.of(18, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun event(
        id: Long,
        calendarId: Long = ordinary,
        hour: Int = 9,
        recurring: Boolean = false,
        allDay: Boolean = false,
    ) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = "Event $id",
        location = null,
        description = null,
        allDay = allDay,
        start = LocalDateTime.of(day, LocalTime.of(hour, 0)),
        end = if (allDay) LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT)
        else LocalDateTime.of(day, LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = recurring,
        beginMillis = id,
    )

    /**
     * An all-day commitment is a mark, not a dot, and not nothing.
     *
     * Nothing was what it was: a week of leave or a conference drew a cell as bare as an empty
     * Tuesday, on the one screen built so that a day never reads free when it is not.
     */
    @Test fun anAllDayEventIsAMark() {
        assertTrue(allDayOn(day, listOf(event(1, allDay = true)), choices))
        assertFalse(allDayOn(day, listOf(event(1)), choices))
    }

    @Test fun aRoutineAllDayEventIsNoMark() {
        val routine = event(1, calendarId = routineCalendar, allDay = true)

        assertFalse(allDayOn(day, listOf(routine), choices))
    }

    @Test fun anotherDaysAllDayEventIsNoMark() {
        assertFalse(allDayOn(day.plusDays(1), listOf(event(1, allDay = true)), choices))
    }

    @Test fun theGridIsSixWeeksFromAMonday() {
        val grid = monthGrid(YearMonth.of(2026, 12))

        assertEquals(42, grid.size)
        assertEquals(DayOfWeek.MONDAY, grid.first().dayOfWeek)
        assertTrue(LocalDate.of(2026, 12, 1) in grid, "the first of the month is missing")
        assertTrue(LocalDate.of(2026, 12, 31) in grid, "the last of the month is missing")
    }

    @Test fun aDotPerNonRoutineEvent() {
        val events = listOf(
            event(1, calendarId = routineCalendar),
            event(2, recurring = true),
            event(3, calendarId = other, hour = 14),
        )

        assertEquals(listOf(CalendarColor.FAMILY), dotsFor(day, events, choices))
    }

    @Test fun aRoutineDayHasNoDots() {
        val events = listOf(event(1, calendarId = routineCalendar), event(2, recurring = true))

        assertEquals(emptyList(), dotsFor(day, events, choices))
    }

    @Test fun allDayEventsAreNotDots() {
        assertEquals(emptyList(), dotsFor(day, listOf(event(1, allDay = true)), choices))
    }

    @Test fun dotsStopAtThree() {
        val events = (1L..5L).map { event(it, hour = 8 + it.toInt()) }

        assertEquals(3, dotsFor(day, events, choices).size)
    }

    @Test fun anotherDaysEventsAreNotCounted() {
        assertEquals(emptyList(), dotsFor(day.plusDays(5), listOf(event(1)), choices))
    }

    /**
     * The whole grid at once, and it must say exactly what asking cell by cell said.
     *
     * This is the fast path Měsíc now draws from, so the test is an equivalence: the same dots
     * in the same order and the same mark for every one of the forty-two cells, against the two
     * functions above. The list is mixed, and includes the shapes that get edges wrong — a span
     * reaching in from November, a span reaching out into January.
     */
    @Test fun monthDaysAnswersTheSameAsAskingDayByDay() {
        val grid = monthGrid(YearMonth.of(2026, 12))
        val events = listOf(
            event(1),
            event(2, hour = 14),
            event(3, calendarId = other, hour = 18),
            event(4, calendarId = routineCalendar),
            event(5, recurring = true),
            event(6, allDay = true),
            spanning(7, LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 2)),
            spanning(8, LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 3)),
        )

        val byCell = monthDays(grid, events, choices)

        assertEquals(grid, byCell.map { it.day })
        for (cell in byCell) {
            assertEquals(dotsFor(cell.day, events, choices), cell.dots, "dots on ${cell.day}")
            assertEquals(allDayOn(cell.day, events, choices), cell.mark, "mark on ${cell.day}")
        }
    }

    /**
     * Which day the list under the grid is about before Olda has tapped one.
     *
     * The mockup shows Měsíc with the day already listed — the grid, then "Úterý 24." and its
     * three events — and the screen opened with nothing under the grid at all, which left the
     * bottom two fifths of the phone empty. Today, where today is in the month; otherwise the
     * month's own first day, because a December grid with November's events under it would be
     * a list about a screen nobody is looking at.
     */
    @Test fun aMonthOpensOnTodayOrOnItsFirstDay() {
        val today = LocalDate.of(2026, 12, 5)

        assertEquals(today, openOn(YearMonth.of(2026, 12), today))
        assertEquals(LocalDate.of(2027, 1, 1), openOn(YearMonth.of(2027, 1), today))
        assertEquals(LocalDate.of(2026, 11, 1), openOn(YearMonth.of(2026, 11), today))
    }

    @Test fun aQuietMonthHasNeitherDotsNorMarks() {
        val quiet = monthDays(monthGrid(YearMonth.of(2026, 12)), emptyList(), choices)

        assertTrue(quiet.all { it.dots.isEmpty() && !it.mark })
    }
}
