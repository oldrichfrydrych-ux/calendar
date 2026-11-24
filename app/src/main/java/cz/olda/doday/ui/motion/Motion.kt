package cz.olda.doday.ui.motion

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * The three springs every animation in Do-day uses, from `docs/design.md` → Motion.
 *
 * Springs, not durations: a spring carries the speed a finger already gave something, and it can
 * be caught and reversed halfway. Picking a duration by hand anywhere else would break both.
 *
 * All three are tuned by damping and stiffness alone; the times in the comments are what those
 * two produce, not a target to hit some other way.
 */
object Motion {

    /** Critically damped: arrives and stops, no wobble. */
    const val QUICK_DAMPING = 1f
    const val QUICK_STIFFNESS = 1500f

    /** Barely underdamped: a hint of give, not a bounce. */
    const val MOVE_DAMPING = 0.9f
    const val MOVE_STIFFNESS = 400f

    /** Underdamped: one visible overshoot, then settles. */
    const val PLAYFUL_DAMPING = 0.65f
    const val PLAYFUL_STIFFNESS = 400f

    /**
     * Taps, selection, colour and fade changes. About 150 ms.
     *
     * For anything the eye reads as a state change rather than a movement.
     */
    fun <T> quick(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(QUICK_DAMPING, QUICK_STIFFNESS, visibilityThreshold)

    /**
     * Anything changing place or size: view switches, items moving, sheets. About 300 ms.
     *
     * The default for motion that has to explain where something went.
     */
    fun <T> move(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(MOVE_DAMPING, MOVE_STIFFNESS, visibilityThreshold)

    /**
     * Things landing: a dropped Inbox item, a ticked task, an accepted suggestion.
     *
     * The overshoot is the reward; use it where something arrives, not where something merely
     * moves, or the whole app starts bouncing.
     */
    fun <T> playful(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(PLAYFUL_DAMPING, PLAYFUL_STIFFNESS, visibilityThreshold)
}
