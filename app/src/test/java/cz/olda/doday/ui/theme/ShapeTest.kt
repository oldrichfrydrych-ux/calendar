package cz.olda.doday.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The corner radii, which are the quietest half of looking like the task app.
 *
 * Nobody identifies an app by its corner radius, which is exactly why these are cheap to share
 * and worth pinning: the two apps now draw the same five figures, and the one that used to show
 * most — a bottom sheet rounder than the cards behind it — is gone.
 */
class ShapeTest {

    /** Corners are declared in dp, so density 1 reads them back as the numbers written down. */
    private val oneToOne = Density(1f)

    private fun CornerBasedShape.topStartDp(): Dp =
        with(oneToOne) { topStart.toPx(Size(1000f, 1000f), oneToOne).toDp() }

    @Test fun theScaleMatchesTheTaskApp() {
        assertEquals(
            listOf(8.dp, 12.dp, 16.dp, 20.dp, 22.dp),
            listOf(
                DoDayShapes.extraSmall,
                DoDayShapes.small,
                DoDayShapes.medium,
                DoDayShapes.large,
                DoDayShapes.extraLarge,
            ).map { it.topStartDp() },
        )
    }

    /**
     * A sheet's top corners come from `extraLarge`, so 28 there was what made the quick-add
     * sheet rounder than everything under it.
     */
    @Test fun aSheetIsNoRounderThanACard() {
        assertEquals(22.dp, DoDayShapes.extraLarge.topStartDp())
        assertEquals(22.dp, DoDayShape.card.topStartDp())
        assertEquals(22.dp, DoDayShape.sheet.topStartDp())
    }

    /**
     * The capsule is the calendar's signature and this change does not touch it: half the
     * height, held at 24 so a long event does not turn into a pill.
     */
    @Test fun theCapsuleIsUntouched() {
        assertEquals(20.dp, DoDayShape.capsule(40.dp).topStartDp())
        assertEquals(24.dp, DoDayShape.capsule(100.dp).topStartDp())
    }
}
