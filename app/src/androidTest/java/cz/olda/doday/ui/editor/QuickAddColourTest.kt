package cz.olda.doday.ui.editor

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.theme.DoDayTheme
import cz.olda.doday.ui.theme.LightColors
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * The quick-add line, with what it understood coloured where it was typed.
 *
 * Read off the screen, because there is no other way: a `VisualTransformation` changes what is
 * painted and nothing else, so the semantics of the field still hold the plain line Olda typed.
 * What the eye sees is paint, so paint is what this counts.
 *
 * Light theme on purpose — the accent differs between the two, and a test that followed the
 * phone's own setting would be a different test depending on the hour.
 */
@RunWith(AndroidJUnit4::class)
class QuickAddColourTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = listOf(DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true))

    private fun theSheet() {
        rule.setContent {
            DoDayTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Box(modifier = Modifier.size(400.dp, 700.dp)) {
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
        rule.waitForIdle()
    }

    /**
     * Against a line of the same shape that the parser cannot read, rather than against an
     * empty field: a focused text field paints its own outline and its caret in the accent, so
     * an empty field would have shown "more accent after typing" whatever the line said.
     */
    @Test fun whatTheLineUnderstoodIsColouredInTheLine() {
        theSheet()
        rule.onNodeWithTag("editor-line").performTextInput("sezení u kávy")
        rule.waitForIdle()
        rule.onAllNodesWithTag("chip-DAY", useUnmergedTree = true).assertCountEquals(0)
        val unrecognised = accentPixels()

        rule.onNodeWithTag("editor-line").performTextClearance()
        rule.onNodeWithTag("editor-line").performTextInput("zítra v 15 porada")
        rule.waitForIdle()

        // The parser really did claim something, or there is nothing to have coloured.
        rule.onNodeWithTag("chip-DAY", useUnmergedTree = true).assertExists()
        val recognised = accentPixels()
        assertTrue(
            "the recognised words are not painted in the accent: $unrecognised against $recognised",
            recognised > unrecognised + 100,
        )
    }

    /** How much accent-coloured paint there is inside the line's own bounds. */
    private fun accentPixels(): Int {
        val field = rule.onNodeWithTag("editor-line").getUnclippedBoundsInRoot()
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        val accent = LightColors.accent
        var found = 0
        with(rule.density) {
            val top = field.top.roundToPx().coerceAtLeast(0)
            val bottom = field.bottom.roundToPx().coerceAtMost(pixels.height)
            val left = field.left.roundToPx().coerceAtLeast(0)
            val right = field.right.roundToPx().coerceAtMost(pixels.width)
            for (y in top until bottom) {
                for (x in left until right) {
                    if (pixels[x, y].near(accent)) found++
                }
            }
        }
        return found
    }

    /** Close enough: a glyph's edges are blended, only the middle of a stroke is the colour. */
    private fun Color.near(other: Color): Boolean =
        abs(red - other.red) < 0.04f && abs(green - other.green) < 0.04f && abs(blue - other.blue) < 0.04f
}
