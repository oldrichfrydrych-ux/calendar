package cz.olda.doday.ui.shell

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import cz.olda.doday.ui.motion.Motion

/**
 * Which way the screen moves when the route [from] gives way to the route [to].
 *
 * The tabs sit in a row and the bar's pill slides along it, so a tab change is a sideways move:
 * -1 when the new tab is to the left of the old one, 1 when it is to the right. Everything else
 * — opening an event, coming back from one, a re-tap of the tab you are already on — is not a
 * sideways move and answers null, so it keeps the fade it has always had.
 *
 * Sideways rather than a cross-fade because two of these screens are lists of the same day: a
 * fade drew both at once, Agenda's dates sitting on top of Den's hour labels.
 */
fun tabStep(from: String?, to: String?): Int? {
    val leaving = Destination.ofRoute(from) ?: return null
    val arriving = Destination.ofRoute(to) ?: return null
    if (leaving == arriving) return null
    return if (arriving.ordinal > leaving.ordinal) 1 else -1
}

/**
 * The tab arriving, pushed in from the side it sits on, or null when this is not a tab change.
 *
 * No fade over the top of it: the two screens are opaque and side by side, so at every moment
 * you are reading one of them. That is the whole point — a cross-fade of two screens that both
 * list the same day drew Agenda's dates over Den's hour labels and made the capsules, which
 * are the same events twice, disappear into each other.
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSlideIn(): EnterTransition? {
    val step = tabStep(initialState.destination.route, targetState.destination.route)
        ?: return null
    return slideIntoContainer(
        towards = if (step > 0) SlideDirection.Left else SlideDirection.Right,
        animationSpec = Motion.move(IntOffset.VisibilityThreshold),
    )
}

/** The tab leaving, pushed out the other side, or null when this is not a tab change. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSlideOut(): ExitTransition? {
    val step = tabStep(initialState.destination.route, targetState.destination.route)
        ?: return null
    return slideOutOfContainer(
        towards = if (step > 0) SlideDirection.Left else SlideDirection.Right,
        animationSpec = Motion.move(IntOffset.VisibilityThreshold),
    )
}
