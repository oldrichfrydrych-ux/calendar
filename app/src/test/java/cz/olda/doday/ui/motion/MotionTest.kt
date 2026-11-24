package cz.olda.doday.ui.motion

import androidx.compose.ui.unit.IntOffset
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The three springs of `docs/design.md` → Motion, pinned to the numbers that table gives.
 *
 * The literals below are copied from the spec on purpose: asserting against the constants alone
 * would pass whatever the constants happened to say, and the point of this test is that the app's
 * motion cannot drift away from the design without someone noticing here first.
 */
class MotionTest {

    @Test fun quickIsTheSpecsQuick() {
        assertEquals(1f, Motion.QUICK_DAMPING)
        assertEquals(1500f, Motion.QUICK_STIFFNESS)
    }

    @Test fun moveIsTheSpecsMove() {
        assertEquals(0.9f, Motion.MOVE_DAMPING)
        assertEquals(400f, Motion.MOVE_STIFFNESS)
    }

    @Test fun playfulIsTheSpecsPlayful() {
        assertEquals(0.65f, Motion.PLAYFUL_DAMPING)
        assertEquals(400f, Motion.PLAYFUL_STIFFNESS)
    }

    @Test fun quickSpecCarriesItsConstants() {
        val spec = Motion.quick<Float>()
        assertEquals(Motion.QUICK_DAMPING, spec.dampingRatio)
        assertEquals(Motion.QUICK_STIFFNESS, spec.stiffness)
    }

    @Test fun moveSpecCarriesItsConstants() {
        val spec = Motion.move<Float>()
        assertEquals(Motion.MOVE_DAMPING, spec.dampingRatio)
        assertEquals(Motion.MOVE_STIFFNESS, spec.stiffness)
    }

    @Test fun playfulSpecCarriesItsConstants() {
        val spec = Motion.playful<Float>()
        assertEquals(Motion.PLAYFUL_DAMPING, spec.dampingRatio)
        assertEquals(Motion.PLAYFUL_STIFFNESS, spec.stiffness)
    }

    /** "taps, selection, colour and fade changes": these must not wobble. */
    @Test fun quickDoesNotOvershoot() {
        assertTrue(
            Motion.QUICK_DAMPING >= 1f,
            "Quick is for taps and fades; damping below 1 would make them bounce",
        )
    }

    /** "things landing: a dropped Inbox item, a ticked task": one small overshoot is the point. */
    @Test fun playfulOvershoots() {
        assertTrue(
            Motion.PLAYFUL_DAMPING < 1f,
            "Playful has to overshoot once; damping of 1 or more never does",
        )
    }

    /** Move settles about twice as slowly as Quick, which is what makes the two read differently. */
    @Test fun quickIsStifferThanMove() {
        assertTrue(Motion.QUICK_STIFFNESS > Motion.MOVE_STIFFNESS)
    }

    @Test fun aSpecKeepsTheVisibilityThresholdItIsGiven() {
        val threshold = IntOffset(1, 1)
        assertEquals(threshold, Motion.move(threshold).visibilityThreshold)
    }

    @Test fun aSpecWithoutAThresholdHasNone() {
        assertNull(Motion.quick<Float>().visibilityThreshold)
    }
}
