package cz.olda.doday.widget

import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.theme.DarkColors
import cz.olda.doday.ui.theme.LightColors
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The seam between the app's palette and the home screen's.
 *
 * The widget draws with `android.graphics.Paint` and must not import Compose, so it cannot read
 * `DoDayColors` the way a screen does — it holds the same values written out as `Int`s. That is
 * two copies of one truth, and the only thing that keeps them one truth is this test. Without it
 * the home screen drifts away from the app one careless edit at a time, which is exactly what
 * happened before Phase 7: the widget was still wearing Expressive Calendar's teal.
 *
 * A device test rather than a unit test because `Color` is Compose's, and the JVM tests have no
 * Compose on the classpath.
 */
@RunWith(AndroidJUnit4::class)
class WidgetPaletteTest {

    @Test fun theWidgetUsesTheAppsOwnColours() {
        val light = WidgetPalette.of(dark = false)
        assertSame(LightColors.background.toArgb(), light.background, "background")
        assertSame(LightColors.text.toArgb(), light.text, "text")
        assertSame(LightColors.textSecondary.toArgb(), light.textSecondary, "textSecondary")
        assertSame(LightColors.accent.toArgb(), light.accent, "accent")
        assertSame(LightColors.onAccent.toArgb(), light.onAccent, "onAccent")
        assertSame(LightColors.holiday.toArgb(), light.holiday, "holiday")
    }

    @Test fun andItsOwnDarkOnes() {
        val dark = WidgetPalette.of(dark = true)
        assertSame(DarkColors.background.toArgb(), dark.background, "background")
        assertSame(DarkColors.text.toArgb(), dark.text, "text")
        assertSame(DarkColors.textSecondary.toArgb(), dark.textSecondary, "textSecondary")
        assertSame(DarkColors.accent.toArgb(), dark.accent, "accent")
        assertSame(DarkColors.onAccent.toArgb(), dark.onAccent, "onAccent")
        assertSame(DarkColors.holiday.toArgb(), dark.holiday, "holiday")
    }

    /** Says which role drifted, in hex, because "expected -14540254" names nothing. */
    private fun assertSame(app: Int, widget: Int, role: String) {
        if (app == widget) return
        throw AssertionError(
            "$role: the app has #" + Integer.toHexString(app) +
                " and the widget #" + Integer.toHexString(widget),
        )
    }
}
