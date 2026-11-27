package cz.olda.doday.ui.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.EditScope
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import org.junit.Assert.assertEquals

/**
 * The editor sheet, making a new event.
 *
 * Driven against `FakeEventWriter`, so nothing here touches Olda's calendars — and so the tests
 * can assert the thing that matters most about a write: which calendar it went to and with what
 * scope.
 */
@RunWith(AndroidJUnit4::class)
class EditorSheetTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Thursday 09:00; the + button offers the same day at the next full hour. */
    private val now = LocalDateTime.of(2026, 11, 26, 9, 0)
    private val prefill = LocalDateTime.of(2026, 11, 26, 10, 0)

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val readOnly = DeviceCalendar(3, "Svátky", "olda@gmail.com", "com.google", 0, false, true)

    private fun sheet(
        writer: FakeEventWriter = FakeEventWriter(),
        calendars: List<DeviceCalendar> = listOf(mine),
        at: LocalDateTime = prefill,
    ): FakeEventWriter {
        rule.setContent {
            DoDayTheme {
                EditorSheet(
                    visible = true,
                    writer = writer,
                    calendars = calendars,
                    prefill = at,
                    now = now,
                    onDismiss = {},
                )
            }
        }
        return writer
    }

    private fun type(line: String) {
        rule.onNodeWithTag("editor-line").performTextInput(line)
        rule.waitForIdle()
    }

    @Test fun theSheetShowsItself() {
        sheet()

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
    }

    /**
     * Through the shell, because the + button has been inert since Phase 0 and the sheet is
     * what it has been waiting for.
     */
    @Test fun theSheetOpensFromTheAddButton() {
        val writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = writer,
                )
            }
        }

        rule.onNodeWithContentDescription(context.getString(R.string.add)).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
    }

    @Test fun aTypedLineFillsTheFields() {
        sheet()

        type("zítra v 15 porada")

        rule.onNodeWithTag("editor-title").assertTextContains("porada")
        rule.onNodeWithTag("editor-start").assertTextContains("15:00", substring = true)
        rule.onNodeWithTag("editor-start").assertTextContains("27", substring = true)
    }

    /** Olda's decision: no remembered calendar, because an empty one means the Inbox. */
    @Test fun theCalendarStartsEmpty() {
        sheet()

        rule.onNodeWithTag("editor-calendar")
            .assertTextContains(context.getString(R.string.editor_calendar_none), substring = true)
    }

    @Test fun savingWithACalendarWritesTheEvent() {
        val writer = sheet()
        type("zítra v 15 porada")

        rule.onNodeWithTag("editor-calendar").performClick()
        rule.onNodeWithTag("calendar-choice-2").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(1, writer.saved.size)
        val saved = writer.saved.single()
        assertEquals(2L, saved.draft.calendarId)
        assertEquals("porada", saved.draft.title)
        assertEquals(LocalDateTime.of(2026, 11, 27, 15, 0), saved.draft.start)
        assertEquals(EditScope.ALL, saved.scope)
    }

    /** A read-only calendar would fail at the provider, so it is never offered. */
    @Test fun onlyWritableCalendarsAreOffered() {
        sheet(calendars = listOf(mine, readOnly))

        rule.onNodeWithTag("editor-calendar").performClick()

        rule.onNodeWithTag("calendar-choice-2").assertIsDisplayed()
        rule.onNodeWithTag("calendar-choice-3").assertDoesNotExist()
    }

    /** A calendar removed in Android's settings while the sheet was open. */
    @Test fun aSaveThatFailsSaysSo() {
        sheet(writer = FakeEventWriter(fails = true))
        type("zítra v 15 porada")
        rule.onNodeWithTag("editor-calendar").performClick()
        rule.onNodeWithTag("calendar-choice-2").performClick()

        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithText(context.getString(R.string.editor_failed)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
    }

    @Test fun theDayComesFromWhereYouWere() {
        sheet(at = LocalDateTime.of(2026, 12, 17, 11, 0))

        rule.onNodeWithTag("editor-start").assertTextContains("17", substring = true)
    }

    @Test fun thereIsNothingToSaveWithoutATitle() {
        sheet()

        rule.onNodeWithTag("editor-save").assertIsNotEnabled()
    }

    /**
     * What it understood sits under the line as chips — `docs/design.md`'s Editor sheet row —
     * and tapping one gives that word back to the title, as its Motion row promises.
     */
    @Test fun tappingARecognisedWordGivesItBackToTheTitle() {
        sheet()
        type("zítra v 15 porada")

        rule.onNodeWithTag("chip-DAY").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("editor-title").assertTextContains("zítra porada")
        rule.onNodeWithTag("editor-start").assertTextContains("26", substring = true)
    }
}
