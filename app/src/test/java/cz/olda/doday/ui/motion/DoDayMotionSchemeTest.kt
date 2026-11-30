package cz.olda.doday.ui.motion

import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The scheme Material's own components move on.
 *
 * Material asks for six springs — fast, default and slow, each in a spatial and an effects
 * flavour — and Do-day has three. Rather than borrow Google's six, the scheme is built from
 * Do-day's own two characters: Move for anything that changes place or size, Quick for colour
 * and alpha, which must never overshoot. Fast and slow are the same character at twice and
 * half the stiffness, which is very nearly the spacing Material's own tokens use.
 */
class DoDayMotionSchemeTest {

    private fun spring(spec: Any): SpringSpec<Float> = spec as SpringSpec<Float>

    private val spatial = listOf(
        spring(DoDayMotionScheme.fastSpatialSpec<Float>()),
        spring(DoDayMotionScheme.defaultSpatialSpec<Float>()),
        spring(DoDayMotionScheme.slowSpatialSpec<Float>()),
    )

    private val effects = listOf(
        spring(DoDayMotionScheme.fastEffectsSpec<Float>()),
        spring(DoDayMotionScheme.defaultEffectsSpec<Float>()),
        spring(DoDayMotionScheme.slowEffectsSpec<Float>()),
    )

    /** Everything that changes place or size has Move's give, however fast it is asked to be. */
    @Test fun everySpatialSpringHasMovesDamping() {
        for (spec in spatial) assertEquals(Motion.MOVE_DAMPING, spec.dampingRatio, 0f)
    }

    /**
     * Colour and alpha never overshoot: there is no such thing as more than opaque, and a
     * colour that goes past its target and comes back reads as a flicker.
     */
    @Test fun everyEffectsSpringIsCriticallyDamped() {
        for (spec in effects) assertEquals(Motion.QUICK_DAMPING, spec.dampingRatio, 0f)
    }

    @Test fun theDefaultsAreMoveAndQuickThemselves() {
        assertEquals(Motion.MOVE_STIFFNESS, spatial[1].stiffness, 0f)
        assertEquals(Motion.QUICK_STIFFNESS, effects[1].stiffness, 0f)
    }

    /** Twice as stiff for fast, half as stiff for slow — Material's own spacing, our springs. */
    @Test fun fastIsTwiceTheDefaultAndSlowIsHalfOfIt() {
        for (family in listOf(spatial, effects)) {
            assertEquals(family[1].stiffness * 2f, family[0].stiffness, 0f)
            assertEquals(family[1].stiffness / 2f, family[2].stiffness, 0f)
        }
    }

    /**
     * The numbers this lands on, written down because they are the point: our damping on
     * Material's stiffnesses. Expressive's spatial springs are 800, 380 and 200; ours are 800,
     * 400 and 200. Its effects are 3800, 1600 and 800; ours are 3000, 1500 and 750.
     */
    @Test fun itLandsWhereMaterialsOwnTokensSit() {
        assertEquals(listOf(800f, 400f, 200f), spatial.map { it.stiffness })
        assertEquals(listOf(3000f, 1500f, 750f), effects.map { it.stiffness })
    }
}
