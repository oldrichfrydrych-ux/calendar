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
            contrastRatio(LightColors.ink, LightColors.paper),
            contrastRatio(LightColors.paper, LightColors.ink),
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

    @Test fun lightBarRolesAreReadable() = assertBarRoles(LightColors, "light")

    @Test fun darkBarRolesAreReadable() = assertBarRoles(DarkColors, "dark")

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

    /**
     * The now line is drawn across the hour grid, over whatever is under it — so it has to hold
     * against all seven capsule fills and not only against the paper.
     *
     * This is why the line is #C63F22 and not the task app's lighter #E0603F, which lands at
     * 2.75:1 over these fills.
     */
    @Test fun theNowLineHoldsOverEveryCapsule() {
        for (c in CalendarColor.entries) {
            atLeast(3.0, LightColors.nowLine, c.lightCapsule, "light nowLine over ${c.name}")
            atLeast(3.0, DarkColors.nowLine, c.darkCapsule, "dark nowLine over ${c.name}")
        }
    }

    /**
     * The accent is the one role that may not go on the bar.
     *
     * At 2.51:1 the violet add button would be a smudge on a near-black pill, in the *light*
     * theme, where it is 7:1 today — which is the whole reason `barAccent` exists. Pinned so
     * nobody ever "simplifies" the two roles back into one.
     */
    @Test fun theAccentItselfWouldNotHoldOnTheBar() {
        assertTrue(
            contrastRatio(LightColors.accent, LightColors.bar) < 3.0,
            "the plain accent now holds on the bar, so barAccent may no longer be needed — " +
                "check before deleting it",
        )
    }

    /** Text sits on all three of paper, card and accentSoft, so all three are checked. */
    private fun assertTextRoles(colors: DoDayColors, theme: String) {
        for ((surfaceName, surface) in listOf(
            "paper" to colors.paper,
            "card" to colors.card,
            "accentSoft" to colors.accentSoft,
        )) {
            atLeast(4.5, colors.ink, surface, "$theme ink on $surfaceName")
            atLeast(4.5, colors.quietInk, surface, "$theme quietInk on $surfaceName")
        }
        atLeast(4.5, colors.accentText, colors.paper, "$theme accentText on paper")
        atLeast(4.5, colors.accentText, colors.accentSoft, "$theme accentText on accentSoft")
        // The time beside the now line, which is written on the grid and on a row — never on an
        // accentSoft surface, so that pair is not checked. See the ledger's Task 1 ruling.
        atLeast(4.5, colors.nowLine, colors.paper, "$theme nowLine on paper")
        atLeast(4.5, colors.nowLine, colors.card, "$theme nowLine on card")
        atLeast(4.5, colors.holiday, colors.paper, "$theme holiday on paper")
    }

    /** The + on the add button and the icon in the selected tab pill: shapes, not text. */
    private fun assertIconRoles(colors: DoDayColors, theme: String) {
        atLeast(3.0, colors.onAccent, colors.accent, "$theme onAccent on accent")
        // The editor's gutter: a 16 dp glyph in a 28 dp soft-violet circle, on every row that
        // has no calendar colour of its own. Added 6 December with the editor's new face.
        atLeast(3.0, colors.accent, colors.accentSoft, "$theme accent glyph on accentSoft")
    }

    /**
     * The calendar row's circle takes the colour of the calendar you picked.
     *
     * Seven fills, each with its own glyph colour — the same pair the capsules use for text,
     * measured here as a shape at 3.0 rather than as text at 4.5.
     */
    @Test fun everyCalendarGlyphShowsOnItsOwnCircle() {
        for (c in CalendarColor.entries) {
            atLeast(3.0, c.lightStrong, c.lightCapsule, "light ${c.name} glyph on its circle")
            atLeast(3.0, c.darkStrong, c.darkCapsule, "dark ${c.name} glyph on its circle")
        }
    }

    /**
     * The bar is a near-black field in both themes, so what sits on it is measured against it.
     *
     * Two pairs are deliberately absent: `barSelectedPill` against `bar` (1.31:1) and `onBar`
     * against `onBarUnselected` (2.12:1). The pill is a quiet tint — the task app's own is
     * 1.38:1 — and what marks the selected tab is that it alone carries a label and is wider
     * than the others. Both icon colours clear 4.5:1 against the bar on their own, so nothing is
     * unreadable; the selection simply is not carried by colour.
     */
    private fun assertBarRoles(colors: DoDayColors, theme: String) {
        atLeast(4.5, colors.onBar, colors.bar, "$theme onBar on bar")
        atLeast(4.5, colors.onBarUnselected, colors.bar, "$theme onBarUnselected on bar")
        atLeast(4.5, colors.onBar, colors.barSelectedPill, "$theme onBar on barSelectedPill")
        atLeast(3.0, colors.barAccent, colors.bar, "$theme barAccent on bar")
        atLeast(3.0, colors.onBarAccent, colors.barAccent, "$theme onBarAccent on barAccent")
    }

    private fun atLeast(minimum: Double, a: Color, b: Color, what: String) {
        val ratio = contrastRatio(a, b)
        assertTrue(
            ratio >= minimum,
            "$what is $ratio:1, below the $minimum:1 minimum",
        )
    }
}
