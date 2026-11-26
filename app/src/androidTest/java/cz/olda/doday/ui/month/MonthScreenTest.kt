package cz.olda.doday.ui.month

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    private fun month(
        events: List<EventInstance> = emptyList(),
        at: LocalDateTime = now,
        holidays: HolidaySource = FakeHolidays(emptyMap()),
    ) = rule.setContent {
        DoDayTheme {
            MonthScreen(
                store = CalendarStore(
                    FakeEventSource(
                        events = events,
                        calendars = listOf(
                            DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true),
                        ),
                    ),
                ),
                choices = choices,
                today = at.toLocalDate(),
                now = at,
                holidays = holidays,
                selectedMonth = december,
            )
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

    @Test fun tappingACellSelectsIt() {
        val day = LocalDate.of(2026, 12, 17)
        month()

        rule.onNodeWithTag("cell-$day").performClick()

        rule.onNodeWithTag("cell-$day").assertIsSelected()
    }
}
