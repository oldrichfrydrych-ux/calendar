package cz.olda.doday.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Where things sit on the sheet, which is the whole of what this change is about.
 *
 * The editor was the one screen with no mockup and it showed: eleven fields in a flat column,
 * the calendar ninth, and Uložit under the fold on every opening.
 */
@RunWith(AndroidJUnit4::class)
class EditorLayoutTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val now = LocalDateTime.of(2026, 11, 26, 9, 0)
    private val prefill = LocalDateTime.of(2026, 11, 26, 10, 0)
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val draft = EventDraft(
        eventId = 7,
        calendarId = 2,
        title = "Zubař",
        start = LocalDateTime.of(2026, 12, 3, 9, 0),
        end = LocalDateTime.of(2026, 12, 3, 10, 0),
    )

    private fun writable(id: Long, name: String) =
        DeviceCalendar(id, name, "olda@gmail.com", "com.google", 0, true, true)

    private fun sheet(
        calendars: List<DeviceCalendar> = listOf(mine),
        choices: CalendarChoices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
        editing: EventDraft? = null,
        onDismiss: () -> Unit = {},
        screen: DpSize? = null,
    ) {
        rule.setContent {
            DoDayTheme {
                Box(modifier = screen?.let { Modifier.size(it) } ?: Modifier) {
                    EditorSheet(
                        visible = true,
                        writer = FakeEventWriter(),
                        calendars = calendars,
                        choices = choices,
                        prefill = prefill,
                        now = now,
                        editing = editing,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }

    /** The one field the quick-add line never fills, and it used to be ninth of eleven. */
    @Test fun theCalendarSitsAboveTheTimes() {
        sheet()

        val calendar = rule.onNodeWithTag("editor-calendar").getUnclippedBoundsInRoot()
        val start = rule.onNodeWithTag("editor-start").getUnclippedBoundsInRoot()

        assertTrue("the calendar is above Od", calendar.bottom <= start.top)
    }

    /** Pinned, not scrolled to: the old sheet put Uložit under the fold on every opening. */
    @Test fun theSaveButtonIsVisibleWithoutScrolling() {
        sheet()

        rule.onNodeWithTag("editor-save").assertIsDisplayed()
    }

    /**
     * Review Focus 3: pinned means pinned — scrolling the fields must not move it.
     *
     * On a screen tall enough to hold the whole sheet there is nothing to scroll, and the test
     * would pass without the pinning doing any work. 360x480 is short enough that Poznámka is
     * below the fold, so `performScrollTo` really scrolls.
     */
    @Test fun theSaveButtonDoesNotMoveWithTheFields() {
        sheet(screen = DpSize(360.dp, 480.dp))
        val notesBefore = rule.onNodeWithTag("editor-notes").getUnclippedBoundsInRoot()
        val before = rule.onNodeWithTag("editor-save").getUnclippedBoundsInRoot()

        rule.onNodeWithTag("editor-notes").performScrollTo()

        assertTrue(
            "nothing scrolled, so the test proved nothing",
            rule.onNodeWithTag("editor-notes").getUnclippedBoundsInRoot().top != notesBefore.top,
        )
        assertEquals(before.top, rule.onNodeWithTag("editor-save").getUnclippedBoundsInRoot().top)
    }

    @Test fun theCrossClosesTheSheet() {
        var dismissed = 0
        sheet(onDismiss = { dismissed++ })

        rule.onNodeWithTag("editor-close").performClick()

        assertEquals(1, dismissed)
    }

    /** Review Focus 4: both headers said "Nová událost" before this, including on the way in
     * from the detail screen's Upravit. */
    @Test fun editingSaysUpravit() {
        sheet(editing = draft)

        rule.onNodeWithText(context.getString(R.string.editor_title_edit)).assertIsDisplayed()
        rule.onNodeWithTag("editor-line").assertDoesNotExist()
    }

    @Test fun makingSomethingNewSaysNovaUdalost() {
        sheet()

        rule.onNodeWithText(context.getString(R.string.editor_title_new)).assertIsDisplayed()
        rule.onNodeWithTag("editor-line").assertIsDisplayed()
    }

    /** Review Focus 2: a value that long must not push the label off its own row. */
    @Test fun aLongCalendarNameLeavesTheLabelWhereItIs() {
        sheet(calendars = listOf(writable(1, "Pracovní kalendář s velmi dlouhým názvem 2026")))
        rule.onNodeWithTag("editor-calendar").performClick()
        rule.onNodeWithTag("calendar-choice-1").performClick()

        rule.onNodeWithText(context.getString(R.string.editor_calendar), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /** Review Focus 5: the calendar is gone from the phone, so it has no colour; the row stays. */
    @Test fun aCalendarWithNoColourStillDraws() {
        sheet(choices = CalendarChoices.none, calendars = listOf(writable(1, "Práce")))
        rule.onNodeWithTag("editor-calendar").performClick()
        rule.onNodeWithTag("calendar-choice-1").performClick()

        rule.onNodeWithTag("editor-calendar").assertIsDisplayed()
    }
}
