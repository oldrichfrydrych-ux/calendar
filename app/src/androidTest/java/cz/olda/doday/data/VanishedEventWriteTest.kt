package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Saving on top of an event the calendar no longer has.
 *
 * A sync can remove a row while the sheet is open or a finger is still on a capsule, and
 * `ContentResolver.update` answers that with a row count of zero rather than an error. Left
 * unread, that is a save that did nothing reported as a save that worked — and since Do-day
 * now says `Feel.Done` in the fingers on a successful write, it became a save he can feel
 * that never happened. Against the provider itself, because the row count is the provider's
 * own behaviour and a fake would only prove my idea of it agrees with my idea of it.
 */
@RunWith(AndroidJUnit4::class)
class VanishedEventWriteTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = CalendarRepository(context)

    private var calendarId = 0L

    private val day: LocalDate = LocalDate.of(2026, 12, 1)

    @Before fun makeACalendarOfOurOwn() {
        assumeTrue(
            "the debug build has no calendar access: open Do-day (debug) once and allow it",
            grantCalendarAccess(),
        )
        calendarId = context.createTestCalendar()
    }

    @After fun takeItAway() {
        if (calendarId != 0L) context.removeTestCalendar(calendarId)
    }

    private fun draft(id: Long? = null, at: LocalTime = LocalTime.of(9, 0)) = EventDraft(
        eventId = id,
        calendarId = calendarId,
        title = "Porada",
        start = LocalDateTime.of(day, at),
        end = LocalDateTime.of(day, at.plusHours(1)),
        reminderMinutes = -1,
    )

    @Test fun savingOverAnEventThatIsGoneFails() {
        val id = runBlocking { repository.save(draft()) }
        runBlocking { repository.delete(id) }

        try {
            runBlocking { repository.save(draft(id, LocalTime.of(11, 0))) }
            fail("saving onto a row the calendar no longer has reported success")
        } catch (expected: IllegalStateException) {
            // What a caller can catch: `runCatching` in the shell turns it into no `Feel.Done`.
        }
    }

    /** And the ordinary case is untouched: a real event still saves, and still moves. */
    @Test fun savingOverAnEventThatIsStillThereWorks() {
        val id = runBlocking { repository.save(draft()) }

        runBlocking { repository.save(draft(id, LocalTime.of(11, 0))) }

        val moved = runBlocking { repository.loadDraft(id) }
        assertEquals(LocalTime.of(11, 0), moved?.start?.toLocalTime())
    }
}
