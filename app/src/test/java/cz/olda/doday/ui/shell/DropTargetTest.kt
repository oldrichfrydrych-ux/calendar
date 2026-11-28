package cz.olda.doday.ui.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Who answers when the + is dropped.
 *
 * The screens register themselves while they are on screen, and more than one of them is on
 * screen more often than it looks: Den's pager keeps the neighbouring days composed, and a
 * change of level composes Den and Týden at once while the crossfade runs. So the rule that
 * matters is about ownership — a screen leaving must not clear a slot it no longer holds, or the
 * first drop after a swipe lands on yesterday.
 */
class DropTargetTest {

    private val noon = LocalDateTime.of(2026, 12, 1, 12, 0)
    private fun drop(at: LocalDateTime) = Drop(at, Rect(0f, 0f, 10f, 10f))

    @Test fun nothingRegisteredAcceptsNothing() {
        assertNull(DropTarget().drop(Offset.Zero))
    }

    @Test fun theRegisteredTargetAnswers() {
        val target = DropTarget()
        target.register("den") { drop(noon) }

        assertEquals(noon, target.drop(Offset.Zero)?.at)
    }

    @Test fun aSecondRegistrationTakesTheSlot() {
        val target = DropTarget()
        target.register("den") { drop(noon) }
        target.register("tyden") { drop(noon.plusHours(1)) }

        assertEquals(noon.plusHours(1), target.drop(Offset.Zero)?.at)
    }

    /** The pager and the level change, in one assertion. */
    @Test fun anOldOwnerLeavingDoesNotClearTheNewOne() {
        val target = DropTarget()
        target.register("yesterday") { drop(noon.minusDays(1)) }
        target.register("today") { drop(noon) }

        target.unregister("yesterday")

        assertEquals(noon, target.drop(Offset.Zero)?.at)
    }

    @Test fun theCurrentOwnerLeavingClearsIt() {
        val target = DropTarget()
        target.register("den") { drop(noon) }

        target.unregister("den")

        assertNull(target.drop(Offset.Zero))
    }
}
