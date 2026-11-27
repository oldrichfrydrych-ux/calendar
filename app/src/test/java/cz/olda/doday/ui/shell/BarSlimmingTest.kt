package cz.olda.doday.ui.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * When the bar gives up its labels and when it takes them back.
 *
 * A threshold rather than "any downward pixel" because a finger resting on a list sends a
 * trickle of deltas in both directions: without it the labels would flicker on and off while
 * Olda holds still.
 */
class BarSlimmingTest {

    private val threshold = 24f

    private fun slimming() = BarSlimming(thresholdPx = threshold)

    private fun BarSlimming.drag(dy: Float) {
        onPreScroll(Offset(0f, dy), NestedScrollSource.UserInput)
    }

    @Test fun itStartsWide() {
        assertFalse(slimming().slim)
    }

    @Test fun scrollingDownPastTheThresholdSlimsIt() {
        val bar = slimming()

        bar.drag(-(threshold + 1f))

        assertTrue(bar.slim)
    }

    @Test fun aNudgeIsNotAScroll() {
        val bar = slimming()

        bar.drag(-(threshold / 3f))
        bar.drag(-(threshold / 3f))

        assertFalse(bar.slim, "the labels went on a nudge of two thirds of the threshold")
    }

    @Test fun smallDragsInTheSameDirectionStillAddUp() {
        val bar = slimming()

        repeat(4) { bar.drag(-(threshold / 3f)) }

        assertTrue(bar.slim, "four thirds of a threshold did not count")
    }

    @Test fun scrollingBackUpBringsThemBack() {
        val bar = slimming()
        bar.drag(-(threshold + 1f))

        bar.drag(threshold + 1f)

        assertFalse(bar.slim)
    }

    /**
     * Turning round starts the count again.
     *
     * Without this, a long scroll down would leave so much travel banked that the first flick
     * upwards would have to undo all of it before the labels came back.
     */
    @Test fun turningRoundStartsTheCountAgain() {
        val bar = slimming()
        repeat(20) { bar.drag(-threshold) }

        bar.drag(threshold + 1f)

        assertFalse(bar.slim, "it took more than one flick upwards to undo a long scroll down")
    }

    /**
     * A screen that arrives rather than scrolls gets its headers back.
     *
     * A zoom from Měsíc into Den lands on a screen nobody scrolled, and the two header lines it
     * lands on are what the tapped cell grows into; slim left over from the last thing Olda
     * scrolled meant arriving at a Den with no header at all. The banked travel has to go with
     * it, or the next small drag would slim the bar straight back.
     */
    @Test fun resetGivesTheLabelsBack() {
        val bar = slimming()
        bar.drag(-(threshold + 1f))
        // Carry on a little without crossing again, so there is travel banked to lose.
        bar.drag(-(threshold / 2f))

        bar.reset()

        assertFalse(bar.slim)
        bar.drag(-(threshold / 2f))
        assertFalse(bar.slim, "the banked travel survived the reset")
    }

    @Test fun itNeverEatsTheScroll() {
        val bar = slimming()

        val consumed = bar.onPreScroll(Offset(0f, -100f), NestedScrollSource.UserInput)

        assertEquals(Offset.Zero, consumed, "the bar consumed scroll that belonged to the list")
    }
}
