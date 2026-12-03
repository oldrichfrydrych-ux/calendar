package cz.olda.doday.ui.motion

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The four things Do-day can feel like.
 *
 * Named feelings rather than Compose constants at the call site, because the app was already
 * drifting: `HourGrid` ticked with `SegmentTick` while moving an event and with
 * `TextHandleMove` while resizing one — two different feelings for one gesture, which nobody
 * chose and nobody could have noticed without holding the phone.
 *
 * The mapping is the Haptic column of `docs/proposals/2026-12-03-sound-profile.md`.
 */
class FeelTest {

    @Test fun theTickIsSegmentTick() {
        assertEquals(HapticFeedbackType.SegmentTick, Feel.Tick.type())
    }

    @Test fun doneIsConfirmAndGoneIsReject() {
        assertEquals(HapticFeedbackType.Confirm, Feel.Done.type())
        assertEquals(HapticFeedbackType.Reject, Feel.Gone.type())
    }

    @Test fun undoneIsToggleOff() {
        assertEquals(HapticFeedbackType.ToggleOff, Feel.Undone.type())
    }

    /** Four feelings, four answers: two that felt the same would be one feeling with two names. */
    @Test fun everyFeelingHasItsOwnType() {
        val types = Feel.entries.map { it.type() }

        assertEquals("two feelings answer the same type", types.size, types.distinct().size)
    }

    /** The one way a screen reaches the hand: `feel` asks for exactly the mapped type. */
    @Test fun feelAsksForTheTypeTheFeelingMapsTo() {
        val asked = mutableListOf<HapticFeedbackType>()
        val hand = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                asked += hapticFeedbackType
            }
        }

        for (feel in Feel.entries) hand.feel(feel)

        assertEquals(Feel.entries.map { it.type() }, asked)
    }
}
