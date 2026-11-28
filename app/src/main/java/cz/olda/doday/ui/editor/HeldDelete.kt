package cz.olda.doday.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cz.olda.doday.data.EditScope
import kotlinx.coroutines.delay

/** How long Olda has to change his mind. */
private const val HOLD_MILLIS = 5_000L

/** A delete waiting to happen: what, and how much of it. */
data class DeleteRequest(
    val eventId: Long,
    val scope: EditScope,
    val occurrenceStart: Long?,
)

/**
 * A delete that happens five seconds late, so Undo has something to undo.
 *
 * The provider has no undelete, so the choice is to wait or to delete and rebuild — and a
 * rebuilt event is a different event: new id, no sync identity, and for "this and all
 * following" the old `UNTIL` to restore as well. So nothing is written until the window has
 * passed, and if the app is killed inside it the event simply survives. That is the safe
 * direction to fail in.
 *
 * What makes it feel immediate is that the event is hidden the moment the delete is held — see
 * `CalendarStore.hide` — rather than the write being rushed.
 */
class HeldDelete(private val holdMillis: Long = HOLD_MILLIS) {

    /** What is waiting, for the Undo bar to show; null when nothing is. */
    var held by mutableStateOf<DeleteRequest?>(null)
        private set

    /**
     * Hold a delete, and hand back the one it replaces so the caller can write that one now.
     *
     * There is one Undo bar, so a second delete ends the first one's chance to be taken back.
     * Returning it rather than overwriting it is what stops the first delete from being
     * abandoned: two deletes inside five seconds used to leave the earlier event in the
     * calendar, and it reappeared on the next read.
     */
    fun hold(request: DeleteRequest): DeleteRequest? {
        val superseded = held
        held = request
        return superseded
    }

    fun undo() {
        held = null
    }

    /**
     * Waits out the window and writes what is still held, if it is the same thing.
     *
     * [wait] is a parameter so the tests need neither five seconds nor a test dispatcher. The
     * identity check is what stops a replaced delete from writing: two deletes in quick
     * succession leave two waits running, and only the later one still matches.
     */
    suspend fun run(
        wait: suspend (Long) -> Unit = { delay(it) },
        write: suspend (DeleteRequest) -> Unit,
    ) {
        val mine = held ?: return
        wait(holdMillis)
        if (held != mine) return
        held = null
        write(mine)
    }
}
