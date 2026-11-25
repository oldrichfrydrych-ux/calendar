package cz.olda.doday.notify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * What the shell does with a tapped reminder: it opens that event, over nothing.
 *
 * Not driven through a real `MainActivity` launch. The test build is a package of its own and
 * has no calendar access on Olda's phone, so a real launch can only ever reach the permission
 * screen. The one line this leaves uncovered is the activity reading its own intent; Step 5 on
 * the phone covers that.
 */
@RunWith(AndroidJUnit4::class)
class ReminderDeepLinkTest {

    @get:Rule
    val rule = createComposeRule()

    private val today: LocalDate = LocalDate.now()
    private val calendarId = 2L

    @Test fun theShellOpensTheEventTheReminderNames() {
        val start = LocalDateTime.of(today, LocalTime.of(9, 0))
        val event = EventInstance(
            eventId = 7,
            calendarId = calendarId,
            title = "Porada",
            location = null,
            description = null,
            allDay = false,
            start = start,
            end = start.plusHours(1),
            color = 0,
            recurring = false,
            beginMillis = 4242,
        )

        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(
                        FakeEventSource(
                            events = listOf(event),
                            calendars = listOf(
                                DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true),
                            ),
                        ),
                    ),
                    choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK))),
                    openEvent = ReminderEvent(eventId = 7, beginMillis = 4242, day = today),
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-detail").assertIsDisplayed()
        rule.onNodeWithText("Porada").assertIsDisplayed()
    }
}
