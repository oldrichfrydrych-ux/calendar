package cz.olda.doday.ui.shell

import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.InboxItem

/**
 * The one thing Olda can still take back, and what taking it back means.
 *
 * One type rather than one state per kind: there is one Undo bar in one place on the screen, so
 * three kinds each holding their own would draw on top of each other. The newest took the tap
 * and the ones beneath it ran their five seconds out in silence, which is the opposite of what
 * the bar is for.
 *
 * A second undoable thing replaces the first, exactly as a second delete always has: the first
 * is done and can no longer be undone.
 */
sealed interface Undoable {

    /** A thing planned into a free hour: the event written, the row it came from, the goal. */
    data class Planned(
        val eventId: Long,
        val item: InboxItem?,
        val goalId: String?,
    ) : Undoable

    /**
     * A one-off event moved to another hour, and the draft that puts it back.
     *
     * Only a one-off: a scoped move leaves an exception row or splits the series, and neither
     * is reversed by writing the old time back.
     */
    data class Moved(val before: EventDraft, val occurrenceStart: Long) : Undoable

    /** A delete, which `HeldDelete` is holding until the five seconds are up. */
    data object Deleted : Undoable
}
