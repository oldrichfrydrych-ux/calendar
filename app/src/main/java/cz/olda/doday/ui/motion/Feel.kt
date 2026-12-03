package cz.olda.doday.ui.motion

import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * What Do-day feels like under a finger, named by what happened rather than by how it buzzes.
 *
 * Four feelings and no more, from the Haptic column of
 * `docs/proposals/2026-12-03-sound-profile.md`. Named, because the app was already drifting
 * without anyone able to see it: `HourGrid` ticked with `SegmentTick` while moving an event and
 * with `TextHandleMove` while resizing one — one gesture, two feelings, nobody's decision.
 *
 * The proposal's first rule is that the haptic carries the meaning on its own: the one sound
 * this app makes is an addition to [Tick], not a replacement for it.
 */
enum class Feel {
    /** Each fifteen-minute step while something is being dragged. */
    Tick,

    /** It landed: an event saved, moved or stretched, a suggestion accepted, a slot taken. */
    Done,

    /** It was taken back: Undo, tapped in the snackbar. */
    Undone,

    /** It is gone: a hold-to-delete that was held long enough. */
    Gone,
    ;

    /**
     * Compose's own name for this feeling.
     *
     * Separate from the enum so the mapping is a pure function with a test — the one part of a
     * haptic that can be checked without a hand on the phone.
     */
    fun type(): HapticFeedbackType = when (this) {
        Tick -> HapticFeedbackType.SegmentTick
        Done -> HapticFeedbackType.Confirm
        Undone -> HapticFeedbackType.ToggleOff
        Gone -> HapticFeedbackType.Reject
    }
}
