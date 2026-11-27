package cz.olda.doday.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.math.sign

/**
 * Watches whichever list is under the bar and says whether the bar should give up its labels.
 *
 * Reading the scroll rather than the scroll *position*, so it works the same for Agenda's list,
 * Day's hour grid and anything later: the bar answers to the direction of the gesture, not to
 * how far down a particular screen happens to be.
 *
 * It never consumes anything. The bar is a passenger on the gesture; the list gets every pixel.
 *
 * @param thresholdPx how far in one direction counts as a scroll rather than a wobble. A finger
 *   resting on a list sends a trickle of deltas both ways, and without this the labels would
 *   flicker while Olda holds still.
 */
class BarSlimming(private val thresholdPx: Float) : NestedScrollConnection {

    var slim by mutableStateOf(false)
        private set

    /** How far the finger has travelled since the last time it changed its mind. */
    private var travel = 0f

    /**
     * Give the labels and the headers back, for a screen arriving rather than scrolling.
     *
     * A zoom from Měsíc or Týden into Den lands on a screen Olda has not scrolled, and the two
     * mockup lines it lands on are also what the cell grows into: slim left over from the last
     * thing he scrolled meant zooming into a day with no header at all.
     */
    fun reset() {
        slim = false
        travel = 0f
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if (dy == 0f) return Offset.Zero
        // Turning round starts the count again, so one flick upwards brings the labels back
        // however long the scroll down was.
        if (travel.sign != dy.sign) travel = 0f
        travel += dy
        if (travel <= -thresholdPx) {
            slim = true
            travel = 0f
        } else if (travel >= thresholdPx) {
            slim = false
            travel = 0f
        }
        return Offset.Zero
    }
}
