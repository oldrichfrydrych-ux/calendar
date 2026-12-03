package cz.olda.doday.widget

import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.theme.CalendarColor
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
        assertSame(LightColors.card.toArgb(), light.card, "card")
        assertSame(LightColors.ink.toArgb(), light.ink, "ink")
        assertSame(LightColors.quietInk.toArgb(), light.quietInk, "quietInk")
        assertSame(LightColors.accent.toArgb(), light.accent, "accent")
        assertSame(LightColors.onAccent.toArgb(), light.onAccent, "onAccent")
        assertSame(LightColors.holiday.toArgb(), light.holiday, "holiday")
    }

    @Test fun andItsOwnDarkOnes() {
        val dark = WidgetPalette.of(dark = true)
        assertSame(DarkColors.card.toArgb(), dark.card, "card")
        assertSame(DarkColors.ink.toArgb(), dark.ink, "ink")
        assertSame(DarkColors.quietInk.toArgb(), dark.quietInk, "quietInk")
        assertSame(DarkColors.accent.toArgb(), dark.accent, "accent")
        assertSame(DarkColors.onAccent.toArgb(), dark.onAccent, "onAccent")
        assertSame(DarkColors.holiday.toArgb(), dark.holiday, "holiday")
    }

    /**
     * A widget is a card lying on the wallpaper, not a screen.
     *
     * Since the app's paper stopped being white, "the app's background colour" and "the colour a
     * card is" are two different answers, and the widget wants the second one. Asserting the
     * negative as well, because `card` and `paper` are one hex apart in the light theme and a
     * careless edit would look right there and wrong in the dark.
     */
    @Test fun theWidgetIsACardNotAScreen() {
        for ((themeName, app, widget) in listOf(
            Triple("light", LightColors, WidgetPalette.of(dark = false)),
            Triple("dark", DarkColors, WidgetPalette.of(dark = true)),
        )) {
            assertSame(app.card.toArgb(), widget.card, "$themeName card")
            if (widget.card == app.paper.toArgb()) {
                throw AssertionError(
                    "$themeName: the widget is drawing on the app's paper, not on a card",
                )
            }
        }
    }

    /** The roles the five new widgets need, held to the app's values like the first six. */
    @Test fun theNewRolesAreTheAppsOwn() {
        val light = WidgetPalette.of(dark = false)
        assertSame(LightColors.accentSoft.toArgb(), light.accentSoft, "light accentSoft")
        assertSame(LightColors.accentText.toArgb(), light.accentText, "light accentText")
        assertSame(LightColors.lines.toArgb(), light.lines, "light lines")
        assertSame(LightColors.nowLine.toArgb(), light.nowLine, "light nowLine")

        val dark = WidgetPalette.of(dark = true)
        assertSame(DarkColors.accentSoft.toArgb(), dark.accentSoft, "dark accentSoft")
        assertSame(DarkColors.accentText.toArgb(), dark.accentText, "dark accentText")
        assertSame(DarkColors.lines.toArgb(), dark.lines, "dark lines")
        assertSame(DarkColors.nowLine.toArgb(), dark.nowLine, "dark nowLine")
    }

    /**
     * Twenty-one colours per theme, written out a second time for the home screen.
     *
     * Keyed by `CalendarColor.name` as a plain string, because `CalendarColor` holds Compose
     * `Color`s and a widget must not import Compose. That string is the seam this guards.
     */
    @Test fun everyCalendarColourIsTheAppsOwn() {
        for (c in CalendarColor.entries) {
            val light = WidgetPalette.of(dark = false).calendar(c.name)
            assertSame(c.lightStrong.toArgb(), light.strong, "light ${c.name} strong")
            assertSame(c.lightCapsule.toArgb(), light.capsule, "light ${c.name} capsule")
            assertSame(c.lightOnCapsule.toArgb(), light.onCapsule, "light ${c.name} onCapsule")

            val dark = WidgetPalette.of(dark = true).calendar(c.name)
            assertSame(c.darkStrong.toArgb(), dark.strong, "dark ${c.name} strong")
            assertSame(c.darkCapsule.toArgb(), dark.capsule, "dark ${c.name} capsule")
            assertSame(c.darkOnCapsule.toArgb(), dark.onCapsule, "dark ${c.name} onCapsule")
        }
    }

    /**
     * A name from a phone whose calendar was mapped by a later version, or by a typo.
     *
     * A widget that throws is a widget that disappears from the home screen, so an unknown
     * calendar wears the Tasks violet rather than taking the app's face off the wallpaper.
     */
    @Test fun aCalendarNameNobodyKnowsWearsTasksRatherThanThrowing() {
        val fallback = WidgetPalette.of(dark = false).calendar("MIDDLE_EARTH")

        assertSame(CalendarColor.TASKS.lightStrong.toArgb(), fallback.strong, "fallback strong")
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
