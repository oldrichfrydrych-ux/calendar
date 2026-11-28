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
 * Registration is by owner rather than by assignment, because more than one screen is composed
 * at once more often than it looks: Den's pager keeps the neighbouring days alive, and a change
 * of level composes Den and Týden together while the crossfade runs. A screen leaving clears the
 * slot only if it still holds it; without that rule, the first drop after a swipe lands on
 * yesterday.
 */
class DropTarget {

    private var owner: Any? = null
    private var answer: ((Offset) -> Drop?)? = null

    /** Take the slot. The newest registration is the one that answers. */
    fun register(owner: Any, answer: (Offset) -> Drop?) {
        this.owner = owner
        this.answer = answer
    }

    /** Leave the slot, if it is still ours to leave. */
    fun unregister(owner: Any) {
        if (this.owner != owner) return
        this.owner = null
        this.answer = null
    }

    /** What a drop at [at] would make, or null when nothing on screen can say. */
    fun drop(at: Offset): Drop? = answer?.invoke(at)
}

/**
 * Provided by the shell. The default is an empty one so a screen rendered on its own in a test
 * has somewhere harmless to register.
 */
val LocalDropTarget = staticCompositionLocalOf { DropTarget() }
