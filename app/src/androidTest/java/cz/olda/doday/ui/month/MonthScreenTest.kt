package cz.olda.doday.ui.month

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.holiday.FakeHolidays
import cz.olda.doday.ui.holiday.HolidaySource
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The month as six weeks of cells, and the one number Olda opens it for.
 *
 * December 2026 because its grid leads with two days of November: that is where a count over
 * the forty-two cells rather than over the month itself goes wrong, and the first test below
 * is there to catch exactly that.
 */
@RunWith(AndroidJUnit4::class)
class MonthScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val december = LocalDate.of(2026, 12, 1)
    private val now = LocalDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(9, 0))
    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private fun event(id: Long, day: LocalDate, hour: Int = 16) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = "Událost $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(day, LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun allDay(id: Long, day: LocalDate, title: String = "Dovolená") = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun month(
        events: List<EventInstance> = emptyList(),
        at: LocalDateTime = now,
        holidays: HolidaySource = FakeHolidays(emptyMap()),
        fontScale: Float = 1f,
        source: FakeEventSource = FakeEventSource(
            events = events,
            calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
        ),
    ) = rule.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale),
        ) {
        DoDayTheme {
            MonthScreen(
                store = CalendarStore(source),
                choices = choices,
                today = at.toLocalDate(),
                now = at,
                holidays = holidays,
                selectedMonth = december,
            )
        }
        }
    }

    /** The grid starts on 30 November; an event there must not cost December a free day. */
    @Test fun theHeaderCountsOnlyThisMonthsFreeDays() {
        month(listOf(event(1, LocalDate.of(2026, 11, 30))))

        rule.onNodeWithText("31 volných dnů", substring = true).assertIsDisplayed()
    }

    @Test fun aFreeDayHasNoDots() {
        month(listOf(event(1, LocalDate.of(2026, 12, 10))))

        rule.onNodeWithTag("dot-2026-12-11-0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun aBusyDayHasDots() {
        month(listOf(event(1, LocalDate.of(2026, 12, 10))))

        rule.onNodeWithTag("dot-2026-12-10-0", useUnmergedTree = true).assertExists()
    }

    @Test fun todayIsMarked() {
        val today = LocalDate.of(2026, 12, 10)
        month(at = LocalDateTime.of(today, LocalTime.of(9, 0)))

        rule.onNodeWithTag("today-$today", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("today-${today.plusDays(1)}", useUnmergedTree = true).assertDoesNotExist()
    }

    /**
     * The colour itself is not assertable, so the holiday wears a tag.
     *
     * Phase 1 hid Google's four holiday calendars, which left 24 December looking like any other
     * Thursday. This is the test that it is marked again.
     */
    @Test fun aHolidayDateIsRed() {
        val holiday = LocalDate.of(2026, 12, 24)
        month(holidays = FakeHolidays(mapOf(holiday to "Štědrý den")))

        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag("holiday-$holiday", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * A week of leave must not read as a week of free days.
     *
     * It takes no hours, so it earns no dot — but drawn as nothing at all it made the one screen
     * built to stop a day reading free when it is not do exactly that.
     */
    @Test fun anAllDayEventIsAMarkNotADot() {
        val away = LocalDate.of(2026, 12, 14)
        month(listOf(allDay(1, away)))

        rule.onNodeWithTag("mark-$away", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("dot-$away-0", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("mark-${away.plusDays(1)}", useUnmergedTree = true).assertDoesNotExist()
    }

    /**
     * The header counts forward from now, so the grid has to look spent where the header does.
     *
     * A past day whose events were all routine drew a bare cell — identical to a free one —
     * while the header had already stopped counting it. The number Olda is asked to trust was
     * the one disagreeing with what he was looking at.
     */
    @Test fun aDayAlreadyGoneIsNotDrawnAsFree() {
        val today = LocalDate.of(2026, 12, 10)
        month(at = LocalDateTime.of(today, LocalTime.of(9, 0)))

        rule.onNodeWithTag("spent-${today.minusDays(1)}", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("spent-$today", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("spent-${today.plusDays(1)}", useUnmergedTree = true).assertDoesNotExist()
    }

    /**
     * The count in the header and the dots under it answer to the same calendar.
     *
     * The header held its own copy of the month's events and loaded it once, so an event added
     * in Google Calendar while Měsíc was open appeared as a dot in the grid while the header
     * went on counting the day as free — the count and the grid disagreeing, in the direction
     * that shows a booked day as his.
     */
    @Test fun theHeaderCountsAgainWhenTheCalendarChanges() {
        val source = FakeEventSource(
            events = emptyList(),
            calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
        )
        month(source = source)
        rule.onNodeWithText("31 volných dnů", substring = true).assertIsDisplayed()

        source.events = listOf(event(1, LocalDate.of(2026, 12, 10)))
        runBlocking { source.emitChange() }
        rule.waitForIdle()

        rule.onNodeWithText("30 volných dnů", substring = true).assertIsDisplayed()
    }

    /** Czech counts in three: one day, two to four days, and five or more. */
    @Test fun theFreeDayCountIsCzech() {
        month(at = LocalDateTime.of(LocalDate.of(2026, 12, 30), LocalTime.of(9, 0)))

        rule.onNodeWithText("2 volné dny", substring = true).assertIsDisplayed()
    }

    @Test fun oneFreeDayIsSingular() {
        month(at = LocalDateTime.of(LocalDate.of(2026, 12, 31), LocalTime.of(9, 0)))

        rule.onNodeWithText("1 volný den", substring = true).assertIsDisplayed()
    }

    /** A day list is about the day it was tapped on, so it cannot outlive its month. */
    @Test fun pagingToAnotherMonthDropsTheSelection() {
        val day = LocalDate.of(2026, 12, 17)
        month()
        rule.onNodeWithTag("cell-$day").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("list-$day").assertExists()

        rule.onNodeWithTag("screen-month").performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.onNodeWithTag("list-$day").assertDoesNotExist()
    }

    /** Olda's largest font: the date number must not be sliced through the middle. */
    @Test fun theCellGrowsWithTheFont() {
        month(fontScale = 2f)

        rule.onNodeWithTag("cell-${LocalDate.of(2026, 12, 17)}").assertHeightIsAtLeast(72.dp)
    }

    /**
     * The mockup's Měsíc has a day under its grid from the moment it opens.
     *
     * Ours had nothing there until a cell was tapped, which left the bottom two fifths of the
     * phone empty on the screen Olda opens to see his month. The day is the month's own first
     * day here, because this test's clock stands in November and the grid shows December.
     *
     * Nothing is *selected*, though: the ring and the tap-again-to-open rule are about what he
     * chose, and he has chosen nothing yet.
     */
    @Test fun theGridHasADayUnderItBeforeAnythingIsTapped() {
        month(events = listOf(event(1, december)))

        rule.onNodeWithTag("list-$december").assertExists()
        rule.onNodeWithTag("event-1-$december").assertIsDisplayed()
        rule.onNodeWithTag("cell-$december").assertIsNotSelected()
    }

    /** And when the month on screen is the one he is living in, that day is today. */
    @Test fun theDayUnderTheGridIsTodayWhenTodayIsInTheMonth() {
        val today = LocalDate.of(2026, 12, 17)
        month(at = LocalDateTime.of(today, LocalTime.of(9, 0)))

        rule.onNodeWithTag("list-$today").assertExists()
    }

    @Test fun tappingACellSelectsIt() {
        val day = LocalDate.of(2026, 12, 17)
        month()

        rule.onNodeWithTag("cell-$day").performClick()

        rule.onNodeWithTag("cell-$day").assertIsSelected()
    }
}
