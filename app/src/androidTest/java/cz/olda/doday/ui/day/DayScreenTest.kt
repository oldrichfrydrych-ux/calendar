package cz.olda.doday.ui.day

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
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

/** The Day view with known events behind it. */
@RunWith(AndroidJUnit4::class)
class DayScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.of(2026, 12, 1)
    private val noon: LocalTime = LocalTime.of(12, 0)
    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private fun event(id: Long, day: LocalDate, hour: Int, title: String) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(day, LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun day(events: List<EventInstance>, onOpen: (EventInstance, LocalDate) -> Unit = { _, _ -> }) =
        rule.setContent {
            // The chosen day is held here, as the shell holds it: the week strip and the Dnes
            // pill both ask the host to move, and a test that kept nothing could not see them
            // arrive.
            var selected by remember { mutableStateOf(today) }
            DoDayTheme {
                DayScreen(
                    selectedDay = selected,
                    onDayChange = { selected = it },
                    store = CalendarStore(
                        FakeEventSource(
                            events = events,
                            calendars = listOf(
                                DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true),
                            ),
                        ),
                    ),
                    choices = choices,
                    onOpenEvent = onOpen,
                    today = today,
                    now = noon,
                )
            }
        }

    @Test fun todaysEventHasACapsule() {
        day(listOf(event(1, today, 9, "Porada")))

        // The grid opens at the current hour, so a nine o'clock event is above the fold.
        rule.onNodeWithTag("capsule-1").performScrollTo().assertIsDisplayed()
    }

    @Test fun theNowLineIsOnToday() {
        day(emptyList())

        rule.onNodeWithTag("now-line").assertExists()
    }

    @Test fun theWeekStripShowsTheWholeWeek() {
        day(emptyList())

        // 1 December 2026 is a Tuesday, so its week runs Monday the 30th to Sunday the 6th.
        rule.onNodeWithTag("weekday-${LocalDate.of(2026, 11, 30)}").assertIsDisplayed()
        rule.onNodeWithTag("weekday-${LocalDate.of(2026, 12, 6)}").assertIsDisplayed()
    }

    @Test fun swipingShowsTheNextDay() {
        val tomorrow = today.plusDays(1)
        day(listOf(event(1, today, 9, "Dnešní"), event(2, tomorrow, 9, "Zítřejší")))

        rule.onNodeWithTag("screen-CALENDAR").performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.onNodeWithTag("capsule-2").assertIsDisplayed()
    }

    @Test fun aDayWithNothingOnItSaysSo() {
        day(emptyList())

        rule.onNodeWithText(context.getString(R.string.no_events)).assertIsDisplayed()
    }

    /**
     * An event with no title still has to read as something.
     *
     * The provider hands back a blank title for an event saved without one; the name Do-day
     * puts in its place is Czech, and it lives in `strings.xml` like every other word the app
     * says, rather than being written into whichever screen draws it.
     */
    @Test fun anEventWithNoTitleIsNamedInCzech() {
        day(listOf(event(1, today, 12, "")))
        rule.waitForIdle()

        rule.onNodeWithText(context.getString(R.string.event_no_title)).performScrollTo().assertIsDisplayed()
    }

    @Test fun tappingACapsuleOpensIt() {
        var opened: Long? = null
        day(listOf(event(1, today, 12, "Porada")), onOpen = { e, _ -> opened = e.eventId })

        rule.onNodeWithTag("capsule-1").performClick()

        assertEquals(1L, opened)
    }

    /**
     * The mockup's two lines: the day by name, the month and what is left of the day beneath.
     *
     * Ten hours of the window are still ahead at noon, and this event takes one of them.
     */
    @Test fun theHeaderNamesTheDayAndItsFreeHours() {
        day(listOf(event(1, today, 16, "Porada")))

        rule.onNodeWithText("Úterý 1.").assertIsDisplayed()
        rule.onNodeWithText("prosinec · 9 h volno").assertIsDisplayed()
    }

    @Test fun theDnesPillIsHiddenOnToday() {
        day(emptyList())

        rule.onNodeWithTag("day-today").assertDoesNotExist()
    }

    @Test fun theDnesPillReturnsToToday() {
        day(emptyList())

        rule.onNodeWithTag("screen-CALENDAR").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithText("Středa 2.").assertIsDisplayed()

        rule.onNodeWithTag("day-today").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Úterý 1.").assertIsDisplayed()
    }

    /**
     * Den draws its own capsules rather than reusing Agenda's rows, so the icons the design
     * asks for in both places have to be put here as well.
     */
    @Test fun aRecognisedCapsuleShowsItsIcon() {
        day(listOf(event(1, today, 12, "Gym")))

        rule.onNodeWithTag("icon-SPORT", useUnmergedTree = true).assertExists()
    }
}
