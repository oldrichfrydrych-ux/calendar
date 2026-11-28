package cz.olda.doday.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Test
import kotlin.test.assertEquals

/**
 * Where the sheet grows from.
 *
 * `docs/design.md` has promised since Phase 0 that the editor "grows out of the + button"; the
 * code has always slid it up from the bottom. A bottom-anchored sheet growing out of an
 * arbitrary point is a scale about a moving origin, and the origin is a fraction of the sheet's
 * own size — which is the one bit of arithmetic worth having a name and a test.
 */
class SheetGrowthTest {

    private val sheet = Rect(left = 0f, top = 600f, right = 400f, bottom = 1000f)

    @Test fun theOriginIsWhereTheAnchorSitsInTheSheet() {
        val origin = growthOrigin(Offset(100f, 800f), sheet)

        assertEquals(0.25f, origin.pivotFractionX)
        assertEquals(0.5f, origin.pivotFractionY)
    }

    /** The + is in the bar, below the sheet's own top and usually below its bottom edge too. */
    @Test fun anAnchorBelowTheSheetIsStillAnOrigin() {
        val origin = growthOrigin(Offset(380f, 1200f), sheet)

        assertEquals(0.95f, origin.pivotFractionX)
        assertEquals(1.5f, origin.pivotFractionY)
    }

    /** A drop high up the grid: above the sheet, so the fraction is negative. */
    @Test fun anAnchorAboveTheSheetIsStillAnOrigin() {
        assertEquals(-0.5f, growthOrigin(Offset(200f, 400f), sheet).pivotFractionY)
    }

    /** Nothing to grow from — the Inbox, or the detail screen — is the bottom middle. */
    @Test fun noAnchorIsTheBottomMiddle() {
        val origin = growthOrigin(null, sheet)

        assertEquals(0.5f, origin.pivotFractionX)
        assertEquals(1f, origin.pivotFractionY)
    }

    /** Before the sheet has ever been measured, the same safe default. */
    @Test fun noSheetYetIsTheBottomMiddle() {
        val origin = growthOrigin(Offset(100f, 800f), null)

        assertEquals(0.5f, origin.pivotFractionX)
        assertEquals(1f, origin.pivotFractionY)
    }
}
