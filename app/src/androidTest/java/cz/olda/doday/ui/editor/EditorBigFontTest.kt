package cz.olda.doday.ui.editor

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.layout.ThumbWide
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * The editor sheet with the phone's text size turned all the way up.
 *
 * The one surface Phase 7's legibility pass left unaudited, and its KDoc said so: the sheet
 * scrolls and its rows are the same growing shape as Agenda's, so the risk looked lowest of the
 * five — but "looked lowest" is not "was measured". This is the measurement.
 *
 * A narrow screen as well as a big font, because the two together are what actually squeezes:
 * 360 dp is the width of the smallest phone this app is meant for, and at twice the text size
 * a two-word label and a field on one line have nowhere to go.
 */
@RunWith(AndroidJUnit4::class)
class EditorBigFontTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = listOf(
        DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true),
        DeviceCalendar(3, "Rodina", "olda@gmail.com", "com.google", 0, true, false),
    )

    private fun theSheet(width: Int = 360, height: Int = 640) {
        rule.setContent {
            DoDayTheme {
                val real = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(real.density, 2f)) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.size(width.dp, height.dp),
                    ) {
                        EditorSheet(
                            visible = true,
                            writer = FakeEventWriter(),
                            calendars = mine,
                            prefill = LocalDateTime.of(2026, 12, 1, 9, 0),
                            onDismiss = {},
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    /** Every field is reachable: the sheet scrolls, so "reachable" is what it has to be. */
    @Test fun everyFieldCanBeReached() {
        theSheet()
        for (tag in listOf("editor-line", "editor-title", "editor-place", "editor-notes")) {
            rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
        // Uložit is pinned under the scrolling fields now, so it is reached by not scrolling.
        rule.onNodeWithTag("editor-save").assertIsDisplayed()
    }

    /**
     * The tightest line in the sheet: a label, a date and a time, side by side.
     *
     * Everything else here is one thing per line and can simply grow downwards. This one
     * cannot, so at twice the text size on the narrowest phone it is where a word would be
     * pushed off the right-hand edge.
     */
    @Test fun theDateAndTimeStayOnTheirRow() {
        theSheet()
        for (tag in listOf("editor-start", "editor-end")) {
            val row = rule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("$tag starts off the screen at ${row.left}", row.left >= 0.dp)
            assertTrue("$tag runs to ${row.right} on a 360 dp screen", row.right <= 360.dp)
        }
        for (tag in listOf("editor-start-date", "editor-start-time", "editor-end-date", "editor-end-time")) {
            val part = rule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("$tag runs to ${part.right} on a 360 dp screen", part.right <= 360.dp)
            assertTrue(
                "$tag is ${part.bottom - part.top} tall, under a thumb",
                (part.bottom - part.top) >= ThumbWide - 0.5.dp,
            )
        }
    }

    /** Saving is still a thumb's target, which is what Phase 7 asked of every control. */
    @Test fun saveIsStillAThumbWide() {
        theSheet()
        val save = rule.onNodeWithTag("editor-save").getUnclippedBoundsInRoot()
        assertTrue(
            "the save button is ${save.bottom - save.top} tall",
            (save.bottom - save.top) >= ThumbWide - 0.5.dp,
        )
    }

    /** The sheet stays a sheet: it may not grow past the screen it rises from. */
    @Test fun theSheetStaysOnTheScreen() {
        theSheet()
        val sheet = rule.onNodeWithTag("screen-editor").getUnclippedBoundsInRoot()
        assertTrue("the sheet starts above the screen at ${sheet.top}", sheet.top >= 0.dp)
        assertTrue("the sheet runs to ${sheet.bottom} on a 640 dp screen", sheet.bottom <= 641.dp)
    }

    /** The all-day switch and its words share a line, and at this size that line is tight. */
    @Test fun theAllDayRowKeepsItsSwitch() {
        theSheet()
        val row = rule.onNodeWithTag("editor-allday").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue("the switch is ${row.right - row.left} wide", (row.right - row.left) > 0.dp)
        assertTrue("the switch starts off the screen at ${row.left}", row.left >= 0.dp)
        assertTrue("the switch ends off the screen at ${row.right}", row.right <= 360.dp)
    }

    /**
     * Review Focus 1: the row that now carries a circle, a label and a value at twice the font.
     *
     * The gutter is a fixed 28 dp whatever the text size, so the label and the value have 28 dp
     * less to share than they did before this change — and the calendar row is the one whose
     * value is a name of someone else's choosing.
     */
    @Test fun theCalendarRowSurvivesTwiceTheFont() {
        theSheet()

        rule.onNodeWithTag("editor-calendar").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(czech(cz.olda.doday.R.string.editor_calendar), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    /**
     * Review Focus 1, on the row that actually has no room: Od, with a circle, a date and a time.
     *
     * The calendar row above gives its label a weighted half of the row, so it cannot be pushed
     * out. This one does not: the date and the time take whatever width their words need, and
     * only the label is weighted — so at twice the font the label is the piece that gets
     * squeezed, and the row would say two times and not what they are the times of.
     */
    @Test fun theFromLabelSurvivesTwiceTheFont() {
        theSheet()

        rule.onNodeWithTag("editor-start").performScrollTo()
        val label = rule.onNodeWithText(czech(cz.olda.doday.R.string.editor_from), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertTrue("the Od label is ${label.right - label.left} wide", (label.right - label.left) > 0.dp)
        assertTrue("the Od label runs to ${label.right} on a 360 dp screen", label.right <= 360.dp)
    }

    private fun czech(id: Int): String =
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.getString(id)
}
