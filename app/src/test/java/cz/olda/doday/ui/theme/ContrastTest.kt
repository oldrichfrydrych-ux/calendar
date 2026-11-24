package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every pair of colours the eye has to separate, measured against WCAG 2.1 contrast minima:
 * 4.5 for text, 3.0 for icons and other non-text shapes. Both themes, so the dark values
 * cannot drift away from readable while nobody is looking at them on a phone.
 */
class ContrastTest {

    /** The widest ratio the formula can produce; anchors `contrastRatio` itself. */
    @Test fun blackOnWhiteIsTwentyOne() {
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.05)
    }

    @Test fun contrastRatioDoesNotDependOnOrder() {
        assertEquals(
            contrastRatio(LightColors.text, LightColors.background),
            contrastRatio(LightColors.background, LightColors.text),
            0.0001,
        )
    }

    @Test fun aColourHasNoContrastWithItself() {
        assertEquals(1.0, contrastRatio(LightColors.accent, LightColors.accent), 0.0001)
    }

    @Test fun lightTextIsReadable() = assertTextRoles(LightColors, "light")

    @Test fun darkTextIsReadable() = assertTextRoles(DarkColors, "dark")

    @Test fun lightIconsOnAccentAreVisible() = assertIconRoles(LightColors, "light")

    @Test fun darkIconsOnAccentAreVisible() = assertIconRoles(DarkColors, "dark")

    @Test fun lightCapsuleTextIsReadable() {
        for (c in CalendarColor.entries) {
            atLeast(4.5, c.lightOnCapsule, c.lightCapsule, "light ${c.name} on-capsule text")
        }
    }

    @Test fun darkCapsuleTextIsReadable() {
        for (c in CalendarColor.entries) {
            atLeast(4.5, c.darkOnCapsule, c.darkCapsule, "dark ${c.name} on-capsule text")
        }
    }

    /** Text sits on all three of background, surface and accentSoft, so all three are checked. */
    private fun assertTextRoles(colors: DoDayColors, theme: String) {
        for ((surfaceName, surface) in listOf(
            "background" to colors.background,
            "surface" to colors.surface,
            "accentSoft" to colors.accentSoft,
        )) {
            atLeast(4.5, colors.text, surface, "$theme text on $surfaceName")
            atLeast(4.5, colors.textSecondary, surface, "$theme textSecondary on $surfaceName")
        }
        atLeast(4.5, colors.accentText, colors.background, "$theme accentText on background")
        atLeast(4.5, colors.accentText, colors.accentSoft, "$theme accentText on accentSoft")
    }

    /** The + on the add button and the icon in the selected tab pill: shapes, not text. */
    private fun assertIconRoles(colors: DoDayColors, theme: String) {
        atLeast(3.0, colors.onAccent, colors.accent, "$theme onAccent on accent")
    }

    private fun atLeast(minimum: Double, a: Color, b: Color, what: String) {
        val ratio = contrastRatio(a, b)
        assertTrue(
            ratio >= minimum,
            "$what is $ratio:1, below the $minimum:1 minimum",
        )
    }
}
