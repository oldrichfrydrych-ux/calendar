package cz.olda.doday.ui.shell

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import java.time.LocalDateTime

/** Where a dragged + would land: the time, already snapped, and the shape the ghost should fill. */
data class Drop(val at: LocalDateTime, val bounds: Rect)

/**
 * The one place that knows what a point on the screen means.
 *
 * The + lives in the floating bar and the hour grid lives inside a pager inside a screen, so
 * neither can see the other. The shell owns this object and hands it down; whichever screen can
 * turn a position into a time writes itself in while it is on screen. The shell drives the
 * finger, draws the ghost and asks here on lift — so the data flows down the tree as Compose
 * wants it to, and only the answer comes back.
 *
 * Every screen that can answer keeps its own entry, and a drop asks them newest first. More than
 * one is registered far more often than it looks: Den's pager keeps the neighbouring days alive,
 * a change of level composes Den and Týden together while the crossfade runs, and a tab change
 * leaves the old screen composed until its exit transition ends.
 *
 * It used to be a single slot. That was wrong twice over — the screen leaving a tab change
 * cleared the slot its successor had just taken, so the first drag after switching to Plán did
 * nothing at all; and whichever screen happened to register last owned the answer even when the
 * finger was somewhere else entirely. A screen that is not under the finger answers null by
 * itself, because the point is not inside its own bounds, so asking all of them is both safe and
 * the only thing that cannot race.
 */
class DropTarget {

    /** Insertion-ordered, so the last to register is the first to be asked. */
    private val answers = LinkedHashMap<Any, (Offset) -> Drop?>()

    /** Take a place in the queue, at the front. Registering again moves this owner there. */
    fun register(owner: Any, answer: (Offset) -> Drop?) {
        answers.remove(owner)
        answers[owner] = answer
    }

    /** Leave the queue. Only this owner's entry goes, whoever else is in it. */
    fun unregister(owner: Any) {
        answers.remove(owner)
    }

    /**
     * What a drop at [at] would make, or null when the screen that owns the gesture says so.
     *
     * Only the newest registration is asked, and its null is an answer rather than an invitation
     * to ask the one behind it. A screen left composed behind a tab change still believes the
     * whole screen is its grid, so letting it answer put a chip on Den's hours while Plán was
     * the thing under the finger.
     */
    fun drop(at: Offset): Drop? = answers.values.lastOrNull()?.invoke(at)
}

/**
 * Provided by the shell. The default is an empty one so a screen rendered on its own in a test
 * has somewhere harmless to register.
 */
val LocalDropTarget = staticCompositionLocalOf { DropTarget() }
