package cz.olda.doday.ui.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Setting an event's time, which until now could not be done at all.
 *
 * Driven against the sheet itself with an event already in it, because the thing worth proving
 * is the round trip: a tap opens a picker, a picked hour lands in both rows, and what is saved
 * is what the rows say.
 *
 * The dialog carries Material's dial — Olda's own choice — and a toggle to the keyboard, which
 * is both a convenience for an exact time and the only part of a time picker a test can drive:
 * a dial exposes no value, while the keyboard's two fields are the only nodes in the dialog that
 * take text.
 */
@RunWith(AndroidJUnit4::class)
class EditorPickersTest {

    @get:Rule
    val rule = createComposeRule()

    private val day = LocalDateTime.of(2026, 12, 1, 10, 0)
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    /** A one-off meeting, ten to eleven, so both rows have a time worth moving. */
    private val meeting = EventDraft(
        eventId = 7,
        calendarId = 2,
        title = "Porada",
        start = day,
        end = day.plusHours(1),
    )

    private fun sheet(editing: EventDraft? = meeting): FakeEventWriter {
        val writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                EditorSheet(
                    visible = true,
                    writer = writer,
                    calendars = listOf(mine),
                    prefill = day,
                    now = day,
                    editing = editing,
                    onDismiss = {},
                )
            }
        }
        return writer
    }

    /**
     * Opens the time dialog on [tag]'s row, switches it to the keyboard and types [hour].
     *
     * The field is looked for *inside the dialog*: a search across the whole tree finds the
     * sheet's own title field first — it is a text field too, and it is in another window
     * behind the dialog — so typing there changed the event's name and not its hour.
     */
    private fun pickHour(tag: String, hour: String) {
        rule.onNodeWithTag(tag).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("time-keyboard").performClick()
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag("time-picker-dialog")))[0]
            .performTextReplacement(hour)
        rule.onNodeWithTag("picker-ok").performClick()
        rule.waitForIdle()
    }

    @Test fun tappingTheTimeOpensThePicker() {
        sheet()

        rule.onNodeWithTag("editor-start-time").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("time-picker-dialog").assertIsDisplayed()

        // Closed before the test ends: a dialog still up when the activity is torn down takes
        // the next test's launch with it.
        rule.onNodeWithTag("picker-cancel").performClick()
        rule.waitForIdle()
    }

    @Test fun pickingATimeMovesTheStartAndKeepsTheLength() {
        sheet()

        pickHour("editor-start-time", "17")

        rule.onNodeWithTag("editor-start-time").assertTextContains("17:00")
        rule.onNodeWithTag("editor-end-time").assertTextContains("18:00")
    }

    /**
     * Nine o'clock as the end of a ten o'clock meeting is a slip, not a day-long event - and
     * refusing it leaves the hour the event already had rather than shortening it to nothing.
     */
    @Test fun pickingAnEndBeforeTheStartLeavesTheEventAlone() {
        sheet()

        pickHour("editor-end-time", "09")

        rule.onNodeWithTag("editor-end-time").assertTextContains("11:00")
    }

    @Test fun anAllDayEventHasNoTimeToPick() {
        sheet()

        rule.onNodeWithTag("editor-allday").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("editor-start-time").assertDoesNotExist()
        rule.onNodeWithTag("editor-start-date").assertIsDisplayed()
    }

    @Test fun tappingTheDateOpensTheDatePicker() {
        sheet()

        rule.onNodeWithTag("editor-start-date").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("date-picker-dialog").assertIsDisplayed()

        rule.onNodeWithTag("picker-cancel").performClick()
        rule.waitForIdle()
    }

    /** Cancelling leaves the row exactly as it was. */
    @Test fun cancellingThePickerChangesNothing() {
        sheet()

        rule.onNodeWithTag("editor-start-time").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("picker-cancel").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("editor-start-time").assertTextContains("10:00")
    }

    @Test fun aPickedTimeIsWhatGetsSaved() {
        val writer = sheet()

        pickHour("editor-start-time", "17")
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(day.withHour(17), writer.saved.single().draft.start)
        assertEquals(day.withHour(18), writer.saved.single().draft.end)
    }
}
