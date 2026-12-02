package cz.olda.doday.ui.plan

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * That you can see where one chip ends and the next begins.
 *
 * Plán's whole interaction is picking a chip up, and a chip carries no border and no elevation
 * until it is lifted — so the only thing separating it from the strip it sits in, and from the
 * chip 6 dp below it, is that the two fills are different colours. When the palette turned cool
 * both the strip and the chips briefly read `card`, which made the strip one undivided block with
 * six lines of text in it. Nothing else in the suite would have noticed.
 */
@RunWith(AndroidJUnit4::class)
class PlanChipEdgeTest {

    @get:Rule
    val rule = createComposeRule()

    private val waiting = listOf(
        Plannable(id = "gym", title = "Posilovna", lengthMinutes = 90, done = 1, target = 2),
        Plannable(id = "book", title = "Dočíst knihu", lengthMinutes = 60, done = null, target = null),
    )

    private fun strip() {
        rule.setContent {
            DoDayTheme(darkTheme = false) {
                PlanStrip(rows = waiting, modifier = Modifier.width(180.dp))
            }
        }
        rule.waitForIdle()
    }

    private fun pixelIn(tag: String, acrossFraction: Float, downFraction: Float): Color {
        val map = rule.onNodeWithTag(tag).captureToImage().toPixelMap()
        return map[(map.width * acrossFraction).toInt(), (map.height * downFraction).toInt()]
    }

    /**
     * Sampled in the strip's own 8 dp padding and at a chip's right edge, which is inside the
     * chip's fill and clear of its left-aligned text.
     */
    @Test fun aChipIsNotTheSameColourAsTheStripItSitsIn() {
        strip()

        val stripFill = pixelIn("plan-strip", 0.02f, 0.5f)
        val chipFill = pixelIn("plan-chip-gym", 0.97f, 0.5f)

        assertNotEquals("a chip and its strip are the same colour", stripFill, chipFill)
    }
}
