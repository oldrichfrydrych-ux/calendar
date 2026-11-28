package cz.olda.doday.ui.settings

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.editor.EditorSheet
import cz.olda.doday.ui.editor.NO_REMINDER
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
import java.time.LocalDateTime

/**
 * The reminder a new event starts with.
 *
 * Olda's rule: Do-day is not his only calendar app, so "none" stays the default until he says
 * otherwise, and whatever he picks applies to events he creates from now on — never to one he
 * opens to edit, which keeps the reminder it already has.
 */
@RunWith(AndroidJUnit4::class)
class ReminderDefaultTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val now = LocalDateTime.of(2026, 11, 26, 9, 0)
    private val prefill = LocalDateTime.of(2026, 11, 26, 10, 0)
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private lateinit var settings: FakeSettings

    /** See `SettingsSheetTest`: an activity torn down mid-spring takes the next test's launch with it. */
    @After fun letTheSheetSettle() {
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private fun shell(stored: CalendarSettings): FakeEventWriter {
        val writer = FakeEventWriter()
        settings = FakeSettings(
            stored.copy(
                calendarChoices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.PERSONAL))),
                calendarsConfigured = true,
            ),
        )
        rule.setContent {
            DoDayTheme(darkTheme = false) {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = writer,
                    settings = settings,
                    notifications = NotificationPermissionState(granted = true, request = {}),
                )
            }
        }
        return writer
    }

    private fun openSheet(stored: CalendarSettings = CalendarSettings()) {
        shell(stored)
        rule.onNodeWithTag("agenda-settings").performClick()
        rule.waitForIdle()
    }

    @Test fun theDefaultIsNoneUntilHeSaysOtherwise() {
        openSheet()

        assertEquals(NO_REMINDER, settings.current.defaultReminderMinutes)
        rule.onNodeWithTag("settings-default-reminder").performScrollTo()
            .assertTextContains(context.getString(R.string.reminder_none), substring = true)
    }

    @Test fun pickingADefaultStoresIt() {
        openSheet()

        rule.onNodeWithTag("settings-default-reminder").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("default-reminder-30").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(30, settings.current.defaultReminderMinutes)
    }

    /** Through the shell, because what this pins is that the stored default reaches the sheet. */
    @Test fun aNewEventTakesTheDefault() {
        val writer = shell(CalendarSettings(defaultReminderMinutes = 30))

        rule.onNodeWithContentDescription(context.getString(R.string.add)).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("editor-reminder").performScrollTo()
            .assertTextContains(context.getString(R.string.reminder_minutes, 30), substring = true)

        rule.onNodeWithTag("editor-line").performTextInput("porada")
        rule.onNodeWithTag("editor-line").performImeAction()
        rule.onNodeWithTag("editor-calendar").performScrollTo().performClick()
        rule.onNodeWithTag("calendar-choice-2").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(30, writer.saved.single().draft.reminderMinutes)
    }

    /** An event has its own reminder; the default is for events that do not exist yet. */
    @Test fun anEditedEventKeepsItsOwn() {
        rule.setContent {
            DoDayTheme {
                EditorSheet(
                    visible = true,
                    writer = FakeEventWriter(),
                    calendars = listOf(mine),
                    prefill = prefill,
                    onDismiss = {},
                    now = now,
                    editing = EventDraft(
                        eventId = 7,
                        calendarId = 2,
                        title = "Zubař",
                        start = prefill,
                        end = prefill.plusHours(1),
                        reminderMinutes = 10,
                    ),
                    defaultReminderMinutes = 30,
                )
            }
        }

        rule.onNodeWithTag("editor-reminder").performScrollTo()
            .assertTextContains(context.getString(R.string.reminder_minutes, 10), substring = true)
    }
}
