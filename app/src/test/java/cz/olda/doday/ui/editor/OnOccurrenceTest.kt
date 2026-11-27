package cz.olda.doday.ui.editor

import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.Repeat
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * Opening one occurrence of a series.
 *
 * `loadDraft` answers with the *series*, whose start may be months back: Olda's gym began in
 * September. Open the second of December from the detail screen and a sheet showing the series
 * would say September — and a save with "just this one" would then replace the wrong Tuesday.
 */
class OnOccurrenceTest {

    private val series = EventDraft(
        eventId = 4,
        calendarId = 2,
        title = "Gym",
        start = LocalDateTime.of(2026, 9, 1, 18, 0),
        end = LocalDateTime.of(2026, 9, 1, 19, 30),
        repeat = Repeat.WEEKLY,
        rawRrule = "FREQ=WEEKLY",
    )

    @Test fun theDraftMovesToTheOccurrenceAndKeepsItsLength() {
        val shifted = series.onOccurrence(LocalDateTime.of(2026, 12, 2, 18, 0))

        assertEquals(LocalDateTime.of(2026, 12, 2, 18, 0), shifted.start)
        assertEquals(LocalDateTime.of(2026, 12, 2, 19, 30), shifted.end)
    }

    /** Everything else is the series': its title, its calendar, its rule, its id. */
    @Test fun nothingElseAboutItChanges() {
        val shifted = series.onOccurrence(LocalDateTime.of(2026, 12, 2, 18, 0))

        assertEquals(series.copy(start = shifted.start, end = shifted.end), shifted)
    }

    /** An occurrence that moved earlier in the day keeps the length all the same. */
    @Test fun anOccurrenceAtAnotherHourStillKeepsIt() {
        val shifted = series.onOccurrence(LocalDateTime.of(2026, 12, 2, 7, 15))

        assertEquals(LocalDateTime.of(2026, 12, 2, 8, 45), shifted.end)
    }
}
