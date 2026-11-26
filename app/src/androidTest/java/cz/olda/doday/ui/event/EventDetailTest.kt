package cz.olda.doday.ui.event

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Opening an event, and getting back out.
 *
 * Driven through the whole shell rather than the screen alone, because what matters is that a
 * row opens the right event and that back returns to the list it came from.
 */
@RunWith(AndroidJUnit4::class)
class EventDetailTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.now()
    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private val porada = EventInstance(
        eventId = 1,
        calendarId = calendarId,
        title = "Porada",
        location = "Kancelář",
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(9, 0)),
        end = LocalDateTime.of(today, LocalTime.of(10, 0)),
        color = 0,
        recurring = false,
        beginMillis = 111,
    )

    private val granted = CalendarPermissionState(granted = true, request = {})

    private fun shell(events: List<EventInstance> = listOf(porada)) = rule.setContent {
        DoDayTheme {
            DoDayApp(
                permission = granted,
                store = CalendarStore(
                    FakeEventSource(
                        events = events,
                        calendars = listOf(
                            DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true),
                        ),
                    ),
                ),
                choices = choices,
            )
        }
    }

    @Test fun tappingARowOpensTheEvent() {
        shell()

        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-detail").assertIsDisplayed()
        rule.onNodeWithText("Porada").assertIsDisplayed()
    }

    @Test fun theDetailShowsWhereAndWhen() {
        shell()

        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Kancelář").assertIsDisplayed()
        rule.onNodeWithText("09:00 – 10:00", substring = true).assertIsDisplayed()
    }

    /** The calendar an event is on, because the colour alone does not name it. */
    @Test fun theDetailNamesTheCalendar() {
        shell()

        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Work").assertIsDisplayed()
    }

    @Test fun backReturnsToTheList() {
        shell()

        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-back").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-AGENDA").assertIsDisplayed()
        rule.onNodeWithTag("screen-detail").assertDoesNotExist()
    }

    /** A notification opens the detail with no list behind it, so it must stand on its own. */
    @Test fun anEventThatNoLongerExistsSaysSo() {
        var detailShown = false
        rule.setContent {
            DoDayTheme {
                EventDetailScreen(
                    eventId = 404,
                    beginMillis = 0,
                    day = today,
                    store = CalendarStore(FakeEventSource(emptyList(), emptyList())),
                    choices = choices,
                    onBack = { detailShown = true },
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText(context.getString(R.string.event_missing)).assertIsDisplayed()
        assertTrue("the screen stands on its own", !detailShown)
    }
}
