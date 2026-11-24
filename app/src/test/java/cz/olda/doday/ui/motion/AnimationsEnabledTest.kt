package cz.olda.doday.ui.motion

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The rule behind `rememberAnimationsEnabled`, kept as a pure function so it can be stated once
 * and tested without a phone: only a duration scale of exactly zero means "Remove animations".
 */
class AnimationsEnabledTest {

    @Test fun zeroScaleMeansAnimationsAreOff() {
        assertFalse(animationsEnabled(0f))
    }

    @Test fun theNormalScaleMeansAnimationsAreOn() {
        assertTrue(animationsEnabled(1f))
    }

    /** Developer options offer 0.5x and 10x; both are still animation, just faster or slower. */
    @Test fun anyOtherScaleMeansAnimationsAreOn() {
        assertTrue(animationsEnabled(0.5f))
        assertTrue(animationsEnabled(10f))
    }
}
