package cz.olda.doday.ui.motion

import androidx.compose.ui.hapticfeedback.HapticFeedback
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

    /** It left his day: the delete he tapped, hidden everywhere and the screen popped back. */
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

/**
 * One snapped step of a drag: the tick in the fingers, then the quiet click.
 *
 * In that order, and in one place, because the proposal's first rule is that haptics lead and
 * sound adds — and because it is the order a finger notices. Every dragging gesture in the app
 * calls this rather than deciding for itself; [Clicks] is silent unless something provided a
 * real one, so a phone with its touch sounds off simply ticks.
 */
internal fun step(haptics: HapticFeedback, clicks: Clicks) {
    haptics.performHapticFeedback(Feel.Tick.type())
    clicks.tick()
}

/**
 * Ask the phone for one feeling.
 *
 * The one way a screen reaches the hand. Without it every caller writes
 * `performHapticFeedback(SomeType)` and the app drifts back to naming Compose's constants in
 * nine places, which is what [Feel] was made to stop.
 */
internal fun HapticFeedback.feel(feel: Feel) = performHapticFeedback(feel.type())
