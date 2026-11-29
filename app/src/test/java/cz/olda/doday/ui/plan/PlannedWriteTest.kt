package cz.olda.doday.ui.plan

import cz.olda.doday.data.Repeat
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * The one function that turns a planned thing into an event.
 *
 * One, because the reminder Olda set in Nastavení has now been walked past twice by paths that
 * built their own draft — `EventDraft` carries ten minutes nobody chose. The drop, and both
 * ghosts' +, go through here so there is one place for that to be right.
 */
class PlannedWriteTest {

    private val at: LocalDateTime = LocalDateTime.of(2026, 12, 3, 14, 0)

    @Test fun aPlannedThingCarriesItsLength() {
        val draft = plannedDraft("Zubař", at, 90, calendarId = 2, reminderMinutes = -1)

        assertEquals(at, draft.start)
        assertEquals(LocalDateTime.of(2026, 12, 3, 15, 30), draft.end)
    }

    /** His default, not `EventDraft`'s inherited ten minutes. */
    @Test fun aPlannedThingTakesTheReminderItIsGiven() {
        val draft = plannedDraft("Zubař", at, 60, calendarId = 2, reminderMinutes = 30)

        assertEquals(30, draft.reminderMinutes)
    }

    @Test fun aPlannedThingTakesNoReminderWhenThatIsTheDefault() {
        val draft = plannedDraft("Zubař", at, 60, calendarId = 2, reminderMinutes = -1)

        assertEquals(-1, draft.reminderMinutes)
    }

    @Test fun aPlannedThingHasNoIdSoItIsCreated() {
        assertNull(plannedDraft("Zubař", at, 60, calendarId = 2, reminderMinutes = -1).eventId)
    }

    @Test fun aPlannedThingGoesToTheCalendarItIsGiven() {
        assertEquals(7L, plannedDraft("Zubař", at, 60, calendarId = 7, reminderMinutes = -1).calendarId)
    }

    @Test fun aPlannedThingIsNotAllDayAndDoesNotRepeat() {
        val draft = plannedDraft("Zubař", at, 60, calendarId = 2, reminderMinutes = -1)

        assertFalse(draft.allDay)
        assertEquals(Repeat.NONE, draft.repeat)
        assertNull(draft.rawRrule)
        assertEquals("Zubař", draft.title)
    }
}
