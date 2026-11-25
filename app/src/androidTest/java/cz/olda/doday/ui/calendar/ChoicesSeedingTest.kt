package cz.olda.doday.ui.calendar

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * That the app arrives on a phone with Olda's calendars already ticked.
 *
 * This is the gap that made the first build on his phone show an empty agenda while Google
 * Calendar showed a full one: the seeding existed and was tested, but nothing on the app's own
 * path ever called it, so every event was filtered out by an allow-list that was empty and
 * stayed empty. So this test drives the whole shell with no choices passed in — the default
 * path, the one that was broken — rather than the seeding function on its own.
 *
 * Preferences come from a fake, not from DataStore, so the result does not depend on what is
 * stored on the phone the test runs on and nothing here overwrites Olda's real settings.
 */
@RunWith(AndroidJUnit4::class)
class ChoicesSeedingTest {

    @get:Rule
    val rule = createComposeRule()

    @After fun letTheClockRunAgain() {
        rule.mainClock.autoAdvance = true
    }

    private val today: LocalDate = LocalDate.now()
    private val personal = 15L
    private val holidays = 34L

    private val phone = listOf(
        DeviceCalendar(personal, "oldrich.frydrych@gmail.com", "oldrich.frydrych@gmail.com", "com.google", 0, true, true),
        DeviceCalendar(holidays, "Holidays in Czechia", "oldrich.frydrych@gmail.com", "com.google", 0, false, true),
    )

    private fun eventOn(calendarId: Long, id: Long, title: String) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(9, 0)),
        end = LocalDateTime.of(today, LocalTime.of(10, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun shell(settings: FakeSettings) = rule.setContent {
        DoDayTheme {
            DoDayApp(
                permission = CalendarPermissionState(granted = true, request = {}),
                store = CalendarStore(
                    FakeEventSource(
                        events = listOf(eventOn(personal, 1, "Porada"), eventOn(holidays, 2, "Štědrý den")),
                        calendars = phone,
                    ),
                ),
                settings = settings,
            )
        }
    }

    /** The bug itself: a phone Do-day has never seen should still show his own calendars. */
    @Test fun aPhoneItHasNotSeenShowsOldasOwnCalendars() {
        shell(FakeSettings())
        rule.waitForIdle()

        rule.onNodeWithTag("event-1-$today").performScrollTo().assertIsDisplayed()
    }

    /** Seeding is a guess at his calendars, not at Google's four holiday ones. */
    @Test fun seedingLeavesGooglesHolidayCalendarsOut() {
        shell(FakeSettings())
        rule.waitForIdle()

        rule.onNodeWithTag("event-2-$today").assertDoesNotExist()
    }

    /** Once he has chosen, his choice is the authority — including a calendar he unticked. */
    @Test fun whatHeChoseHimselfWins() {
        shell(
            FakeSettings(
                CalendarSettings(
                    calendarChoices = CalendarChoices(listOf(CalendarChoice(holidays, CalendarColor.STUDY))),
                    calendarsConfigured = true,
                ),
            ),
        )
        rule.waitForIdle()

        rule.onNodeWithTag("event-2-$today").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("event-1-$today").assertDoesNotExist()
    }
}
