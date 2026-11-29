package cz.olda.doday.ui.settings

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.permission.NotificationPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The sheet where Olda says which calendars Do-day shows and what colour each one wears.
 *
 * Driven through the whole shell rather than the sheet alone, because the thing worth proving
 * is the round trip: a tick changes what is stored, what is stored changes what Agenda draws.
 *
 * The theme is pinned to light so the expected colour is a known constant rather than whatever
 * the phone running the test happens to be set to.
 */
@RunWith(AndroidJUnit4::class)
class SettingsSheetTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * Let the sheet finish moving before the rule tears the activity down.
     *
     * Several of these tests end with the sheet open and its spring still running. On this
     * phone an activity torn down mid-animation takes the frame clock with it, and the next
     * test finds no composition at all — the suite fails with "no compose hierarchies found"
     * in whichever test happens to follow.
     */
    @After fun letTheSheetSettle() {
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private val today: LocalDate = LocalDate.now()
    private val mine = 15L
    private val work = 6L
    private val holidays = 34L

    private val phone = listOf(
        DeviceCalendar(mine, "oldrich.frydrych@gmail.com", "oldrich.frydrych@gmail.com", "com.google", 0, true, true),
        DeviceCalendar(work, "oldassss@gmail.com", "oldassss@gmail.com", "com.google", 0, true, true),
        DeviceCalendar(holidays, "Holidays in Czechia", "oldrich.frydrych@gmail.com", "com.google", 0, false, true),
    )

    private fun event(id: Long, calendarId: Long, hour: Int) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = "Událost $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(today, LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    // Something unrelated is already stored, so a tick that quietly reset the tree would show.
    // Reminders start explicitly on, so the switch under test does not depend on whether this
    // phone has another calendar app installed — that is what decides it when nothing is said.
    private val settings = FakeSettings(
        CalendarSettings(holidayCountries = setOf("SK"), eventNotifications = true),
    )

    private fun shell() = rule.setContent {
        DoDayTheme(darkTheme = false) {
            DoDayApp(
                permission = CalendarPermissionState(granted = true, request = {}),
                store = CalendarStore(
                    FakeEventSource(
                        events = listOf(event(1, mine, 9), event(2, work, 11), event(3, holidays, 13)),
                        calendars = phone,
                    ),
                ),
                settings = settings,
                // Granted and inert: the real one would put Android's own permission dialog
                // on screen the moment a test switched reminders on.
                notifications = NotificationPermissionState(granted = true, request = {}),
            )
        }
    }

    private fun openSheet() {
        shell()
        rule.onNodeWithTag("agenda-settings").performClick()
        rule.waitForIdle()
    }

    /** Waits for the scrim to finish fading: until it has, everything behind it is dimmed. */
    private fun closeSheet() {
        // A sixth of the way down: the scrim's own middle is behind the sheet, and the very
        // top is the status bar strip, where the system sometimes takes the touch itself.
        rule.onNodeWithTag("sheet-scrim").performTouchInput { click(Offset(width / 2f, height * 0.15f)) }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("sheet-scrim").fetchSemanticsNodes().isEmpty() }
        rule.waitForIdle()
    }

    @Test fun theIconInAgendaOpensTheSheet() {
        openSheet()

        rule.onNodeWithTag("sheet-settings").assertIsDisplayed()
    }

    /** Every calendar on the phone is listed, the ones Do-day ignores included. */
    @Test fun everyCalendarOnThePhoneHasARow() {
        openSheet()

        rule.onNodeWithTag("calendar-$mine").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("calendar-$work").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("calendar-$holidays").performScrollTo().assertIsDisplayed()
    }

    @Test fun untickingACalendarTakesItsEventsOutOfAgenda() {
        openSheet()
        rule.onNodeWithTag("event-1-$today").assertExists()

        rule.onNodeWithTag("calendar-$mine").performScrollTo().performClick()
        rule.waitForIdle()
        closeSheet()

        rule.onNodeWithTag("event-1-$today").assertDoesNotExist()
        rule.onNodeWithTag("event-2-$today").assertExists()
    }

    @Test fun tickingACalendarBringsItsEventsIn() {
        openSheet()
        rule.onNodeWithTag("event-3-$today").assertDoesNotExist()

        rule.onNodeWithTag("calendar-$holidays").performScrollTo().performClick()
        rule.waitForIdle()
        closeSheet()

        rule.onNodeWithTag("event-3-$today").performScrollTo().assertIsDisplayed()
    }

    /** A choice he has made survives: the allow-list is no longer a guess once he has used it. */
    @Test fun aChoiceIsWrittenDown() {
        openSheet()

        rule.onNodeWithTag("calendar-$mine").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(true, settings.current.calendarsConfigured)
        assertEquals(false, settings.current.calendarChoices.shows(mine))
        assertEquals(true, settings.current.calendarChoices.shows(work))
        assertEquals(setOf("SK"), settings.current.holidayCountries)
    }

    @Test fun choosingAColourRepaintsThatCalendarsEvents() {
        openSheet()

        rule.onNodeWithTag("calendar-color-$work").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("color-${CalendarColor.STUDY.name}").performScrollTo().performClick()
        rule.waitForIdle()
        closeSheet()

        val row = rule.onNodeWithTag("event-2-$today").performScrollTo().captureToImage().toPixelMap()
        // The capsule fills the right-hand three quarters of the row; its middle is flat colour.
        val painted = row[row.width * 3 / 4, row.height / 2]
        assertEquals(CalendarColor.STUDY.capsule(dark = false), painted)
    }

    /**
     * After a phone restore the stored ids match nothing, and the sheet must show the same
     * re-seeded ticks the day behind it shows — not every row unticked, whose first tap would
     * write the dead ids back and collapse the day to one calendar.
     */
    @Test fun staleStoredIdsShowAsTheReseededTicks() {
        val stale = FakeSettings(
            CalendarSettings(
                calendarChoices = CalendarChoices(listOf(CalendarChoice(999, CalendarColor.STUDY))),
                calendarsConfigured = true,
            ),
        )
        rule.setContent {
            DoDayTheme(darkTheme = false) {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), phone)),
                    settings = stale,
                    notifications = NotificationPermissionState(granted = true, request = {}),
                )
            }
        }
        rule.onNodeWithTag("agenda-settings").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("calendar-$mine").performScrollTo().performClick()
        rule.waitForIdle()

        // It was shown ticked, so one tap turns it off — and the dead id is gone either way.
        assertEquals(false, stale.current.calendarChoices.shows(mine))
        assertEquals(true, stale.current.calendarChoices.shows(work))
        assertEquals(false, stale.current.calendarChoices.shows(999))
    }

    /**
     * The tick says what it does, where it is.
     *
     * "Rutina" on its own is a word that silently changes a number on two other screens, and it
     * is the one control the design expects Olda to use when the free-day count reads wrong.
     */
    @Test fun theRoutineTickSaysWhatItDoes() {
        openSheet()

        rule.onNodeWithText(context.getString(R.string.settings_routine_hint))
            .performScrollTo()
            .assertIsDisplayed()
    }

    /** Which calendars carry his routine is what the free-day count reads. */
    @Test fun tickingRoutineIsRemembered() {
        openSheet()

        rule.onNodeWithTag("calendar-routine-$mine").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(true, settings.current.calendarChoices.isRoutineCalendar(mine))
        assertEquals(false, settings.current.calendarChoices.isRoutineCalendar(work))
    }

    @Test fun theRemindersSwitchIsRemembered() {
        openSheet()

        rule.onNodeWithTag("reminders-switch").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(false, settings.current.eventNotifications)
    }

    /**
     * Where Plán writes, changeable after the first drop has already asked once.
     *
     * The list is only calendars Do-day shows and can write to: a thing planned into one the
     * app cannot read would never appear on the grid he dropped it onto.
     */
    @Test fun thePlanCalendarCanBeChosen() {
        openSheet()

        rule.onNodeWithTag("settings-plan-calendar").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("settings-plan-calendar-$mine").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(mine, settings.current.planCalendarId)
    }

    /** A calendar Do-day does not show, or cannot write to, is not somewhere Plán may write. */
    @Test fun thePlanCalendarListLeavesOutWhatCannotTakeIt() {
        openSheet()

        rule.onNodeWithTag("settings-plan-calendar").performScrollTo().performClick()
        rule.waitForIdle()

        // Read-only on this phone, so nothing can be written into it.
        rule.onNodeWithTag("settings-plan-calendar-$holidays").assertDoesNotExist()
    }
}
