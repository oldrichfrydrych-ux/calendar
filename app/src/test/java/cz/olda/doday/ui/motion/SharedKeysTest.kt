package cz.olda.doday.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The keys that say "this is the same thing as that".
 *
 * A key names one drawing of an event, not the event itself. Agenda's row and Den's capsule are
 * two drawings of the same hour, and both screens are on stage at once while one tab replaces
 * another: if they share a key, Compose pairs them, takes both out of the screens they belong
 * to, and the capsules vanish for the length of the change. That is what Olda saw on
 * 30 November.
 */
class SharedKeysTest {

    private val id = 7L
    private val began = 1_764_500_000_000L
    private val day = 20_788L

    @Test fun agendaAndDenDrawTheSameEventUnderDifferentKeys() {
        assertNotEquals(
            eventKey(EventSurface.AGENDA, id, began, day),
            eventKey(EventSurface.DAY, id, began, day),
        )
    }

    /** Měsíc's list under the grid is a third drawing, and it meets Den inside one tab. */
    @Test fun mesicIsNotDenEither() {
        assertNotEquals(
            eventKey(EventSurface.MONTH, id, began, day),
            eventKey(EventSurface.DAY, id, began, day),
        )
    }

    /** The pairing that has to keep working: a row and the detail it grows into. */
    @Test fun theSameDrawingOfTheSameHourIsOneKey() {
        assertEquals(
            eventKey(EventSurface.AGENDA, id, began, day),
            eventKey(EventSurface.AGENDA, id, began, day),
        )
    }

    @Test fun theSameEventOnAnotherDayIsAnotherKey() {
        assertNotEquals(
            eventKey(EventSurface.AGENDA, id, began, day),
            eventKey(EventSurface.AGENDA, id, began, day + 1),
        )
    }

    /** A detail opened from a notification grew out of nothing, so it pairs with nothing. */
    @Test fun nothingPairsWithAnEventOpenedFromOutsideTheApp() {
        val fromNowhere = eventKey(EventSurface.NONE, id, began, day)
        for (surface in EventSurface.entries - EventSurface.NONE) {
            assertNotEquals(fromNowhere, eventKey(surface, id, began, day))
        }
    }
}
