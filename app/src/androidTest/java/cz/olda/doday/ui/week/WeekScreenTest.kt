package cz.olda.doday.ui.week

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The week as seven bands, and the one number Olda opens it for.
 *
 * A fixed Monday and a fixed clock, so "how many hours are free this week" is an arithmetic
 * question with one answer rather than whatever today happens to make it.
 */
@RunWith(AndroidJUnit4::class)
class WeekScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val monday = LocalDate.of(2026, 11, 30)
    private val now = LocalDateTime.of(monday.minusDays(3), LocalTime.of(9, 0))
    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private fun event(id: Long, day: LocalDate, hour: Int, hours: Int) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = "Událost $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(day, LocalTime.of(hour + hours, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun week(
        events: List<EventInstance> = emptyList(),
        at: LocalDateTime = now,
        onOpenDay: (LocalDate) -> Unit = {},
    ) = rule.setContent {
        DoDayTheme {
            WeekScreen(
                store = CalendarStore(
                    FakeEventSource(
                        events = events,
                        calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
                    ),
                ),
                choices = choices,
                today = at.toLocalDate(),
                now = at,
                selectedWeek = monday,
                onOpenDay = onOpenDay,
            )
        }
    }

    @Test fun everyDayOfTheWeekHasABand() {
        week()

        (0L..6L).forEach { offset ->
            rule.onNodeWithTag("band-${monday.plusDays(offset)}").assertIsDisplayed()
        }
    }

    /** Seven empty days of sixteen hours, less the two this event takes. */
    @Test fun theHeaderCountsTheFreeHours() {
        week(listOf(event(1, monday, 16, 2)))

        rule.onNodeWithText("110 h volna", substring = true).assertIsDisplayed()
    }

    @Test fun aPastWeekHasNoFreeHours() {
        week(at = LocalDateTime.of(monday.plusDays(21), LocalTime.of(9, 0)))

        rule.onNodeWithText("0 h volna", substring = true).assertIsDisplayed()
    }

    @Test fun tappingABandOpensThatDay() {
        var opened: LocalDate? = null
        week(onOpenDay = { opened = it })

        rule.onNodeWithTag("band-${monday.plusDays(2)}").performClick()

        assertEquals(monday.plusDays(2), opened)
    }

    @Test fun swipingPagesToTheNextWeek() {
        week()

        rule.onNodeWithTag("screen-week").performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.onNodeWithTag("band-${monday.plusDays(7)}").assertIsDisplayed()
    }
}
