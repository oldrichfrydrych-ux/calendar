package cz.olda.doday.data

import android.content.ContentUris
import android.content.ContentValues
import android.provider.CalendarContract.Events
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The one-off tidy for duplicates the old split left behind.
 *
 * Until the Phase 3 review's fix, cutting a series with `UNTIL` left its exception rows where
 * they were, so a Tuesday Olda had moved went on being handed out beside whatever replaced it.
 * New ones cannot happen; the ones already in his calendar have to be found and removed, and
 * the finding has to be narrow enough that nothing else goes with them.
 */
@RunWith(AndroidJUnit4::class)
class CalendarTidyTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = CalendarRepository(context)
    private val tidy = CalendarTidy(context)

    private var calendarId = 0L
    private val firstTuesday = LocalDate.of(2026, 12, 1)

    @Before fun makeACalendarOfOurOwn() {
        assumeTrue("no calendar access", grantCalendarAccess())
        calendarId = context.createTestCalendar()
    }

    @After fun takeItAway() {
        if (calendarId != 0L) context.removeTestCalendar(calendarId)
    }

    private fun millis(at: LocalDateTime): Long =
        at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun weekly(): Long = runBlocking {
        repository.save(
            EventDraft(
                calendarId = calendarId,
                title = "Gym",
                start = LocalDateTime.of(firstTuesday, LocalTime.of(18, 0)),
                end = LocalDateTime.of(firstTuesday, LocalTime.of(19, 0)),
                repeat = Repeat.WEEKLY,
                rawRrule = "FREQ=WEEKLY",
                reminderMinutes = -1,
            ),
        )
    }

    /** An exception at [at], as the sheet writes one. */
    private fun moveOccurrence(id: Long, at: LocalDateTime, title: String) = runBlocking {
        val series = repository.loadDraft(id)!!
        repository.save(
            series.copy(start = at.withHour(20), end = at.withHour(21), title = title),
            EditScope.OCCURRENCE,
            occurrenceStart = millis(at),
        )
    }

    /**
     * The old bug, by hand: the rule told to stop, the exceptions after it left alone.
     *
     * Written with the provider rather than through the repository, because the repository no
     * longer does this — which is the point of the fix and the reason this tidy exists.
     */
    private fun truncateLeavingExceptions(id: Long, lastWanted: LocalDateTime) {
        val until = lastWanted.atZone(ZoneId.systemDefault()).toInstant()
            .minusSeconds(1).atZone(ZoneId.of("UTC"))
        context.contentResolver.update(
            ContentUris.withAppendedId(Events.CONTENT_URI, id),
            ContentValues().apply {
                put(
                    Events.RRULE,
                    "FREQ=WEEKLY;UNTIL=" + until.format(
                        java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"),
                    ),
                )
                put(Events.DTSTART, millis(LocalDateTime.of(firstTuesday, LocalTime.of(18, 0))))
                put(Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().id)
                putNull(Events.DTEND)
                put(Events.DURATION, "P3600S")
            },
            null,
            null,
        )
    }

    @Test fun itFindsAnExceptionLeftBeyondItsSeriesEnd() {
        val id = weekly()
        val fourth = LocalDateTime.of(firstTuesday.plusWeeks(3), LocalTime.of(18, 0))
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        moveOccurrence(id, fourth, "Gym později")
        truncateLeavingExceptions(id, third)

        val found = runBlocking { tidy.orphans() }.filter { it.calendarId == calendarId }

        assertEquals("found " + found.map { it.title }, 1, found.size)
        assertEquals("Gym později", found.single().title)
        assertEquals(fourth.toLocalDate(), found.single().originalStart.toLocalDate())
    }

    /** A series still running past its exception is healthy, and must be left alone. */
    @Test fun itLeavesAnExceptionInsideItsSeriesAlone() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        moveOccurrence(id, third, "Gym později")

        val found = runBlocking { tidy.orphans() }.filter { it.calendarId == calendarId }

        assertEquals("it would have removed a healthy occurrence: " + found.map { it.title }, 0, found.size)
    }

    @Test fun removingThemEmptiesTheDayTheyWereDoubledOn() {
        val id = weekly()
        val fourth = LocalDateTime.of(firstTuesday.plusWeeks(3), LocalTime.of(18, 0))
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        moveOccurrence(id, fourth, "Gym později")
        truncateLeavingExceptions(id, third)

        val removed = runBlocking {
            val found = tidy.orphans().filter { it.calendarId == calendarId }
            tidy.remove(found)
        }

        assertEquals(1, removed)
        val left = runBlocking {
            repository.instances(firstTuesday, firstTuesday.plusMonths(2))
                .filter { it.calendarId == calendarId }
        }
        assertEquals("left behind " + left.map { "${it.title}@${it.start}" }, 2, left.size)
    }
}
