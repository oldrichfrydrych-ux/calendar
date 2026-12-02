package cz.olda.doday.ui.shell

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.theme.DarkColors
import cz.olda.doday.ui.theme.DoDayTheme
import cz.olda.doday.ui.theme.LightColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the bottom bar is actually painted with.
 *
 * The bar went from a white floating pill to a near-black one, which is the single change that
 * makes Do-day read as the task app's sibling — and it is also the change that nearly broke the
 * app's most-used control, because the violet accent scores 2.51:1 on that field. `ContrastTest`
 * holds the figures; this holds the wiring, by reading the pixels the phone actually drew.
 *
 * Sampled near the top edge at mid-width: the pill is inset vertically and the icons are centred,
 * so that point is the bar's own fill in both themes.
 */
@RunWith(AndroidJUnit4::class)
class FloatingBarColorsTest {

    @get:Rule
    val rule = createComposeRule()

    private fun bar(dark: Boolean) {
        rule.setContent {
            DoDayTheme(darkTheme = dark) {
                FloatingBar(
                    selected = Destination.entries.first(),
                    onSelect = {},
                    onAdd = {},
                    addEnabled = true,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun pixelIn(tag: String, acrossFraction: Float, downFraction: Float): Color {
        val map = rule.onNodeWithTag(tag).captureToImage().toPixelMap()
        return map[(map.width * acrossFraction).toInt(), (map.height * downFraction).toInt()]
    }

    /** The light theme is where this matters: the bar used to be white here. */
    @Test fun theBarIsDarkInTheLightTheme() {
        bar(dark = false)

        assertEquals(LightColors.bar, pixelIn("bottom-bar", 0.5f, 0.08f))
    }

    @Test fun theBarIsDarkInTheDarkThemeToo() {
        bar(dark = true)

        assertEquals(DarkColors.bar, pixelIn("bottom-bar", 0.5f, 0.08f))
    }

    /**
     * The add button wears `barAccent`, not `accent`.
     *
     * Sampled a sixth of the way in, which is inside the circle and clear of the + glyph.
     */
    @Test fun theAddButtonWearsBarAccent() {
        bar(dark = false)

        assertEquals(LightColors.barAccent, pixelIn("bottom-bar-add", 0.17f, 0.5f))
    }
}
