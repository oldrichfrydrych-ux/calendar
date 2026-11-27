package cz.olda.doday.ui.editor

import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * What the + button offers, from wherever it was pressed.
 *
 * Pressing + while looking at 17 December has to mean something on the 17th: an editor that
 * always opened on today would leave the calendar levels useless for creating anything, which
 * is half of what "a week of creating every event here" asks for.
 */
class PrefillTest {

    private val now = LocalDateTime.of(2026, 11, 26, 9, 20)

    @Test fun agendaOffersTodayAtTheNextFullHour() {
        assertEquals(LocalDateTime.of(2026, 11, 26, 10, 0), prefillFor(day = null, now = now))
    }

    @Test fun aCalendarLevelOffersTheDayOnScreen() {
        assertEquals(
            LocalDateTime.of(2026, 12, 17, 10, 0),
            prefillFor(day = LocalDate.of(2026, 12, 17), now = now),
        )
    }

    /** Late at night the next full hour would belong to a day he is not looking at. */
    @Test fun lateAtNightItHoldsAtElevenAtNight() {
        assertEquals(
            LocalDateTime.of(2026, 11, 26, 23, 0),
            prefillFor(day = null, now = LocalDateTime.of(2026, 11, 26, 23, 40)),
        )
    }
}
