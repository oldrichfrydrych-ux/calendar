package cz.olda.doday.ui.editor

import cz.olda.doday.data.EditScope
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A delete that waits five seconds before it happens.
 *
 * Waiting rather than deleting and rebuilding on Undo: a rebuilt event is a new row with a new
 * id and no sync identity, and for "this and all following" it would mean restoring the old
 * `UNTIL` as well. Holding is simpler and honest — and if the app is killed inside the window
 * the event simply survives, which is the safe direction.
 *
 * The wait is a parameter, so these tests do not spend five seconds each and the class needs no
 * test dispatcher to be sure of.
 */
class HeldDeleteTest {

    private val request = DeleteRequest(eventId = 4, scope = EditScope.ALL, occurrenceStart = null)
    private val anotherOne = DeleteRequest(eventId = 9, scope = EditScope.ALL, occurrenceStart = null)

    @Test fun nothingIsWrittenBeforeTheWindowPasses() = runBlocking {
        val held = HeldDelete()
        var written: DeleteRequest? = null
        var duringTheWait: DeleteRequest? = null

        held.hold(request)
        held.run(wait = { duringTheWait = written }) { written = it }

        assertNull(duringTheWait, "it wrote before anyone could change their mind")
        assertEquals(request, written)
    }

    @Test fun undoInsideTheWindowWritesNothingAtAll() = runBlocking {
        val held = HeldDelete()
        var written: DeleteRequest? = null

        held.hold(request)
        held.run(wait = { held.undo() }) { written = it }

        assertNull(written)
    }

    @Test fun whatIsHeldIsWhatTheUndoBarShows() {
        val held = HeldDelete()

        assertNull(held.held)
        held.hold(request)
        assertEquals(request, held.held)
        held.undo()
        assertNull(held.held)
    }

    /**
     * Two deletes in quick succession: the second replaces the first, and the first's own wait
     * must not then write the thing the second one is holding.
     */
    @Test fun aSecondDeleteReplacesTheFirst() = runBlocking {
        val held = HeldDelete()
        val written = mutableListOf<DeleteRequest>()

        held.hold(request)
        held.run(wait = { held.hold(anotherOne) }) { written += it }

        assertEquals(emptyList(), written, "the first delete wrote after being replaced")
        held.run(wait = {}) { written += it }
        assertEquals(listOf(anotherOne), written)
    }

    /**
     * And the replaced one is handed back rather than dropped.
     *
     * The review's finding: a delete he asked for was abandoned because a second one started
     * inside its five seconds. There is one Undo bar, so a second delete ends the first one's
     * chance to be taken back — which means writing it, not forgetting it.
     */
    @Test fun theReplacedDeleteIsHandedBack() {
        val held = HeldDelete()

        assertNull(held.hold(request), "nothing was held, so nothing can be handed back")
        assertEquals(request, held.hold(anotherOne))
        assertEquals(anotherOne, held.held)
    }

    /** Taking one back hands nothing on: he said no to it. */
    @Test fun undoHandsNothingBack() {
        val held = HeldDelete()

        held.hold(request)
        held.undo()

        assertNull(held.hold(anotherOne))
    }
}
