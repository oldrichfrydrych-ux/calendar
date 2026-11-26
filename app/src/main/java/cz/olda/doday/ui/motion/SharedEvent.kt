package cz.olda.doday.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import cz.olda.doday.ui.theme.DoDayShape

/**
 * The two scopes a shared element needs, carried down rather than threaded through every
 * composable between the navigation host and a row.
 *
 * Both are null when a screen is rendered on its own — in a test, or a preview — and
 * [sharedEvent] then does nothing. A screen never has to know whether it is inside a
 * transition.
 */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * The scope of the Den / Týden / Měsíc change, which is a different transition from the
 * navigation one above it.
 *
 * The three levels are states of a single navigation destination, so switching between them
 * does not cross a `NavHost` boundary and [LocalAnimatedVisibilityScope] is not animating. Their
 * own `AnimatedContent` provides this one instead, and [sharedDay] reads it. Two locals rather
 * than one because both transitions can be in flight at once: a row inside Den still has to be
 * able to grow into the event detail, which is the navigation scope's job.
 */
val LocalLevelVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Marks this as the same thing as the element with [key] on the other screen, so one grows into
 * the other instead of the new screen simply appearing.
 *
 * The key has to be unique on each screen. An event spanning several days appears under each of
 * them in Agenda, so the day is part of the key and travels in the detail screen's route.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedEvent(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalAnimatedVisibilityScope.current ?: return this
    return with(shared) {
        this@sharedEvent.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> Motion.move() },
            // What travels has to read as the capsule, not as a rectangle with a screen's worth
            // of content inside it. The two sides swap over in a fifth of the journey, so the
            // detail's heading is gone before the box is small enough to crop it, and the clip
            // keeps the corners rounded the whole way.
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
            clipInOverlayDuringTransition = OverlayClip(DoDayShape.card),
        )
    }
}

/**
 * Fades this in and out with the screen it is on, for the parts that are not the shared
 * element itself.
 *
 * The event detail is a container transform: the row grows into the coloured header, and
 * everything else — the back button, the place, the notes — fades over the top of it. Fading
 * the whole screen instead would mean compositing all of it off screen on every frame of the
 * transition, which cost about half the dropped frames on Olda's phone. Fading only these two
 * small pieces costs almost nothing, and looks the same.
 */
@Composable
fun Modifier.fadeWithScreen(): Modifier {
    val visibility = LocalAnimatedVisibilityScope.current ?: return this
    return with(visibility) {
        this@fadeWithScreen.animateEnterExit(
            enter = fadeIn(Motion.move()),
            exit = fadeOut(Motion.quick()),
        )
    }
}

/**
 * Marks this as the same day as the element with [key] at another level, so a Měsíc cell grows
 * into the day it opens instead of one screen replacing the other.
 *
 * A no-op outside the level transition — in a test, or a preview — exactly as [sharedEvent] is.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedDay(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalLevelVisibilityScope.current ?: return this
    return with(shared) {
        this@sharedDay.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> Motion.move() },
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
            clipInOverlayDuringTransition = OverlayClip(DoDayShape.card),
        )
    }
}

/** The key for one day; the same string on its Měsíc cell and on Den's header. */
fun dayKey(epochDay: Long): String = "day-$epochDay"

/** The key for one event on one day; the same string on the row and on the detail screen. */
fun eventKey(eventId: Long, beginMillis: Long, epochDay: Long): String =
    "event-$eventId-$beginMillis-$epochDay"
