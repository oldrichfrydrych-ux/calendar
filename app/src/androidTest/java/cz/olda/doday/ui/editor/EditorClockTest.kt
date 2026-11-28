package cz.olda.doday.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * The sheet against a clock that moves.
 *
 * The shell hands the editor the time, kept current to the minute so the now line can move. The
 * editor's whole state was keyed on it, and on a prefill derived from it — so the turn of a
 * minute built a fresh state and the sheet forgot what was in it. Found by the builder check
 * reading this phase's design, not by anybody's thumb, which is why it needs a test of its own.
 */
@RunWith(AndroidJUnit4::class)
class EditorClockTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    /** Renders the sheet against a clock the test can move, and returns the knob. */
    private fun sheetWithAMovableClock(start: LocalDateTime): (LocalDateTime) -> Unit {
        val clock = mutableStateOf(start)
        rule.setContent {
            val now by clock
            DoDayTheme {
                EditorSheet(
                    visible = true,
                    writer = FakeEventWriter(),
                    calendars = listOf(mine),
                    prefill = prefillFor(null, now),
                    now = now,
                    onDismiss = {},
                )
            }
        }
        return { at -> clock.value = at }
    }

    @Test fun aMinutePassingDoesNotEmptyTheSheet() {
        val at = LocalDateTime.of(2026, 12, 1, 10, 30)
        val tick = sheetWithAMovableClock(at)
        rule.onNodeWithTag("editor-line").performTextInput("porada")
        rule.onNodeWithTag("editor-line").performImeAction()
        rule.waitForIdle()

        tick(at.plusMinutes(1))
        rule.waitForIdle()

        rule.onNodeWithTag("editor-title").assertTextContains("porada")
    }

    /** The prefill turns with the hour, so the hour has to be survivable too. */
    @Test fun anHourPassingDoesNotEmptyTheSheetEither() {
        val at = LocalDateTime.of(2026, 12, 1, 10, 30)
        val tick = sheetWithAMovableClock(at)
        rule.onNodeWithTag("editor-line").performTextInput("porada")
        rule.onNodeWithTag("editor-line").performImeAction()
        rule.waitForIdle()

        tick(at.plusHours(1))
        rule.waitForIdle()

        rule.onNodeWithTag("editor-title").assertTextContains("porada")
    }
}
