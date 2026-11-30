package cz.olda.doday.ui.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.MotionScheme

/**
 * The springs Material's own components move on: Do-day's, not Google's.
 *
 * The Switch in Nastavení, the radio buttons, the time picker and the ripple read six springs
 * from `MaterialTheme.motionScheme` — fast, default and slow, each in a spatial flavour for
 * anything that changes place or size and an effects flavour for colour and alpha. Do-day has
 * three springs, and they are the ones Olda tuned on his own phone, so this builds the six out
 * of two of them rather than borrowing Material's.
 *
 * - **Spatial** is [Motion.move]: things that travel are allowed their hint of give.
 * - **Effects** is [Motion.quick]: critically damped, because there is no such thing as more
 *   than opaque and a colour that overshoots reads as a flicker.
 * - **Fast and slow** are the same character at twice and half the stiffness. That is not a
 *   number picked for the feel of it — it is the spacing Material's own tokens use (expressive
 *   spatial runs 800 / 380 / 200, effects 3800 / 1600 / 800), so the six land almost exactly
 *   where Material puts them, with Olda's damping and his base stiffness.
 *
 * [Motion.playful] is not here on purpose. Material has no slot for "something has landed",
 * and its overshoot belongs to the few places that earn it — a dropped chip, an accepted
 * suggestion — not to every switch in the app.
 */
object DoDayMotionScheme : MotionScheme {

    /** How much stiffer "fast" is than the default, and how much softer "slow" is. */
    private const val FASTER = 2f
    private const val SLOWER = 0.5f

    private val fastSpatial = spatial(Motion.MOVE_STIFFNESS * FASTER)
    private val defaultSpatial = spatial(Motion.MOVE_STIFFNESS)
    private val slowSpatial = spatial(Motion.MOVE_STIFFNESS * SLOWER)

    private val fastEffects = effects(Motion.QUICK_STIFFNESS * FASTER)
    private val defaultEffects = effects(Motion.QUICK_STIFFNESS)
    private val slowEffects = effects(Motion.QUICK_STIFFNESS * SLOWER)

    private fun spatial(stiffness: Float): SpringSpec<Any> =
        spring(dampingRatio = Motion.MOVE_DAMPING, stiffness = stiffness)

    private fun effects(stiffness: Float): SpringSpec<Any> =
        spring(dampingRatio = Motion.QUICK_DAMPING, stiffness = stiffness)

    // Built once and handed out, as Material's own schemes do: a component asking for its
    // spring on every frame should not be allocating one.
    @Suppress("UNCHECKED_CAST")
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = fastSpatial as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = defaultSpatial as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = slowSpatial as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = fastEffects as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = defaultEffects as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = slowEffects as FiniteAnimationSpec<T>
}
