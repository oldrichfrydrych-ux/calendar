package cz.olda.doday.ui.shell

import androidx.compose.ui.unit.dp
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The bar's arithmetic, held to the one invariant that matters: wherever the pill stops, it is
 * exactly over the chosen tab.
 *
 * A pill half a tab off is the kind of fault that survives review, because on a screenshot it
 * reads as a design choice. These numbers are a 412 dp phone: 316 dp of tab room once the
 * add button and the padding are taken out.
 */
class BarGeometryTest {

    private val total = 316.dp
    private val tabs = 4
    private val narrowTab = 52.dp

    private val labelled = barGeometry(total, tabs, narrowTab, labelled = true)
    private val iconsOnly = barGeometry(total, tabs, narrowTab, labelled = false)

    /** Share 1 for the chosen tab, 0 for every other, which is what rest looks like. */
    private fun restingWidths(chosen: Int, geometry: BarGeometry) =
        (0 until tabs).map { geometry.widthOf(if (it == chosen) 1f else 0f) }

    @Test fun theTabsExactlyFillTheBar() {
        for (chosen in 0 until tabs) {
            assertEquals(
                total,
                restingWidths(chosen, labelled).reduce { a, b -> a + b },
                "tabs do not fill the bar when tab $chosen is chosen",
            )
        }
    }

    @Test fun thePillLandsExactlyOnTheChosenTab() {
        for (chosen in 0 until tabs) {
            val widths = restingWidths(chosen, labelled)
            val leftEdgeOfChosen = widths.take(chosen).fold(0.dp) { a, b -> a + b }

            assertEquals(
                leftEdgeOfChosen,
                labelled.pillLeft(chosen.toFloat()),
                "the pill misses tab $chosen",
            )
            assertEquals(
                widths[chosen],
                labelled.widthOf(1f),
                "the pill is not as wide as tab $chosen",
            )
        }
    }

    @Test fun thePillMovesByOneNarrowTabPerStep() {
        val step = labelled.pillLeft(1f) - labelled.pillLeft(0f)
        for (chosen in 1 until tabs) {
            assertEquals(
                step,
                labelled.pillLeft(chosen.toFloat()) - labelled.pillLeft(chosen - 1f),
                "the gap between tab ${chosen - 1} and tab $chosen is not the same as the others",
            )
        }
    }

    @Test fun theChosenTabHasRoomForAWord() {
        assertTrue(
            labelled.wide >= labelled.narrow * 2,
            "the chosen tab is ${labelled.wide}, barely wider than the ${labelled.narrow} of an icon",
        )
    }

    /** With no labels there is nothing to widen for, so the tabs go back to equal shares. */
    @Test fun withoutLabelsEveryTabIsTheSame() {
        assertEquals(iconsOnly.narrow, iconsOnly.wide)
        assertEquals(total / tabs, iconsOnly.narrow)
    }

    @Test fun withoutLabelsThePillStillLandsOnTheChosenTab() {
        for (chosen in 0 until tabs) {
            val widths = restingWidths(chosen, iconsOnly)
            val leftEdgeOfChosen = widths.take(chosen).fold(0.dp) { a, b -> a + b }

            assertEquals(leftEdgeOfChosen, iconsOnly.pillLeft(chosen.toFloat()), "icons-only: the pill misses tab $chosen")
            assertEquals(widths[chosen], iconsOnly.widthOf(1f), "icons-only: the pill is the wrong width for tab $chosen")
        }
    }

    /**
     * There is one way for the bar to be narrow, not two.
     *
     * Slimming on scroll and dropping the labels at large text sizes both end in the same
     * icons-only geometry, so the pill arithmetic above covers both and cannot drift apart.
     */
    @Test fun theBarShowsLabelsOnlyWhenItIsWideAndTheTextFits() {
        assertTrue(barShowsLabels(fontScale = 1f, slim = false), "labels off at the normal text size")
        assertTrue(!barShowsLabels(fontScale = 1f, slim = true), "labels still on while slim")
        assertTrue(!barShowsLabels(fontScale = 2f, slim = false), "labels still on at double text size")
        assertTrue(!barShowsLabels(fontScale = 2f, slim = true), "labels still on while slim at double text size")
    }

    /**
     * The fold is where the arithmetic could quietly break, because it is the one state nobody
     * can pause and look at.
     */
    @Test fun thePillLandsOnTheChosenTabPartWayThroughTheFold() {
        for (t in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val folding = iconsOnly.towards(labelled, t)
            for (chosen in 0 until tabs) {
                val widths = (0 until tabs).map { folding.widthOf(if (it == chosen) 1f else 0f) }

                assertEquals(
                    total,
                    widths.reduce { a, b -> a + b },
                    "at $t of the way through the fold the tabs do not fill the bar",
                )
                assertEquals(
                    widths.take(chosen).fold(0.dp) { a, b -> a + b },
                    folding.pillLeft(chosen.toFloat()),
                    "at $t of the way through the fold the pill misses tab $chosen",
                )
            }
        }
    }

    /** A bar too cramped to widen anything must still not hand out negative widths. */
    @Test fun aVeryNarrowBarDoesNotCollapse() {
        val cramped = barGeometry(total = 120.dp, tabCount = tabs, narrowTab = narrowTab, labelled = true)

        assertTrue(cramped.wide >= cramped.narrow, "the chosen tab came out narrower than an unchosen one")
    }
}
