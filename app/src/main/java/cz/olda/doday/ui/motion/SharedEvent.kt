package cz.olda.doday.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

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
        )
    }
}

/** The key for one event on one day; the same string on the row and on the detail screen. */
fun eventKey(eventId: Long, beginMillis: Long, epochDay: Long): String =
    "event-$eventId-$beginMillis-$epochDay"
