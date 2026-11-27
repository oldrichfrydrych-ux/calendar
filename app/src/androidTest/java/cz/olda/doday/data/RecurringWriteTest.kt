package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The three recurring writes, against the calendar provider itself.
 *
 * Everything else in this phase is tested against a fake, because a fake is enough to prove a
 * screen asked for the right thing. These are the ones where the provider's own behaviour is
 * the thing in question — exception rows, `UNTIL`, all-day instants in UTC — and a fake would
 * only prove that my idea of the provider agrees with my idea of the provider.
 *
 * Every test writes into a calendar it makes and removes. Nothing here touches Olda's own.
 */
@RunWith(AndroidJUnit4::class)
class RecurringWriteTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = CalendarRepository(context)

    private var calendarId = 0L

    /** A Tuesday, so every occurrence of the weekly series below is a Tuesday. */
    private val firstTuesday = LocalDate.of(2026, 12, 1)

    @Before fun makeACalendarOfOurOwn() {
        // Everything below writes to the real provider, so without access there is nothing to
        // test rather than something to fail. One tap in the debug app grants it; this phone
        // will not let the shell do it.
        assumeTrue(
            "the debug build has no calendar access: open Do-day (debug) once and allow it",
            grantCalendarAccess(),
        )
        calendarId = context.createTestCalendar()
    }

    @After fun takeItAway() {
        if (calendarId != 0L) context.removeTestCalendar(calendarId)
    }

    private fun weekly(
        at: LocalTime = LocalTime.of(18, 0),
        rule: String = "FREQ=WEEKLY",
        allDay: Boolean = false,
    ): Long = runBlocking {
        repository.save(
            EventDraft(
                calendarId = calendarId,
                title = "Gym",
                start = LocalDateTime.of(firstTuesday, at),
                end = LocalDateTime.of(firstTuesday, at.plusHours(1)),
                allDay = allDay,
                repeat = Repeat.fromRrule(rule),
                rawRrule = rule,
                reminderMinutes = -1,
            ),
        )
    }

    /**
     * Every occurrence in December and January *in the test's own calendar*.
     *
     * The filter is the whole point: `instances` reads every calendar on the phone, so without
     * it these tests measure Olda's December — two hundred events of his against the six of
     * ours, and every assertion meaningless.
     */
    private fun occurrences(eventId: Long? = null): List<EventInstance> = runBlocking {
        repository.instances(firstTuesday, firstTuesday.plusMonths(2))
            .filter { it.calendarId == calendarId }
            .filter { eventId == null || it.eventId == eventId }
            .sortedBy { it.start }
    }

    private fun millis(at: LocalDateTime): Long =
        at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun anOccurrenceChangesAloneAndTheSeriesStands() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(
                    start = third.withHour(19),
                    end = third.withHour(20),
                    title = "Gym později",
                ),
                EditScope.OCCURRENCE,
                occurrenceStart = millis(third),
            )
        }

        val all = occurrences()
        val moved = all.filter { it.title == "Gym později" }
        assertEquals("the one occurrence did not move alone", 1, moved.size)
        assertEquals(LocalTime.of(19, 0), moved.single().start.toLocalTime())
        assertTrue(
            "the rest of the series moved too: " + all.map { it.start.toLocalTime() },
            all.filter { it.title == "Gym" }.all { it.start.toLocalTime() == LocalTime.of(18, 0) },
        )
    }

    /**
     * An all-day occurrence's instance time is UTC midnight, not local midnight.
     *
     * A birthday is the obvious case: written with a local instant the exception lands on the
     * wrong day, or on no day at all, and the original occurrence stays where it was.
     */
    @Test fun anAllDayOccurrenceLandsOnItsOwnDay() {
        val id = weekly(at = LocalTime.MIDNIGHT, rule = "FREQ=YEARLY", allDay = true)
        val draft = runBlocking { repository.loadDraft(id) }!!
        val instanceTime = firstTuesday.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()

        runBlocking {
            repository.save(
                draft.copy(title = "Narozeniny"),
                EditScope.OCCURRENCE,
                occurrenceStart = instanceTime,
            )
        }

        val renamed = occurrences().filter { it.title == "Narozeniny" }
        assertEquals("the all-day exception did not land", 1, renamed.size)
        assertEquals(firstTuesday, renamed.single().start.toLocalDate())
        assertTrue("it stopped being all-day", renamed.single().allDay)
    }

    @Test fun followingSplitsTheSeriesInTwo() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val before = occurrences().size
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = third.withHour(20), end = third.withHour(21)),
                EditScope.THIS_AND_FOLLOWING,
                occurrenceStart = millis(third),
            )
        }

        val all = occurrences()
        val early = all.filter { it.start.toLocalTime() == LocalTime.of(18, 0) }
        val late = all.filter { it.start.toLocalTime() == LocalTime.of(20, 0) }
        assertEquals("the two before the split did not keep their time", 2, early.size)
        assertTrue("nothing moved to the new time", late.isNotEmpty())
        assertEquals("the split changed how often the event happens", before, all.size)
    }

    /** Ten times cut in two is still ten times, not thirteen. */
    @Test fun aCountedSeriesKeepsItsCount() {
        val id = weekly(rule = "FREQ=WEEKLY;COUNT=6")
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = third.withHour(20), end = third.withHour(21)),
                EditScope.THIS_AND_FOLLOWING,
                occurrenceStart = millis(third),
            )
        }

        assertEquals("a counted series was counted twice", 6, occurrences().size)
    }

    @Test fun followingOnTheFirstOccurrenceJustUpdatesTheSeries() {
        val id = weekly()
        val first = LocalDateTime.of(firstTuesday, LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = first.withHour(20), end = first.withHour(21)),
                EditScope.THIS_AND_FOLLOWING,
                occurrenceStart = millis(first),
            )
        }

        val all = occurrences()
        assertEquals("a second series was left behind", 1, all.map { it.eventId }.distinct().size)
        assertTrue(
            "the series did not all move: " + all.map { it.start.toLocalTime() },
            all.all { it.start.toLocalTime() == LocalTime.of(20, 0) },
        )
    }

    @Test fun deletingOneOccurrenceLeavesTheRest() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val before = occurrences().size

        runBlocking { repository.delete(id, EditScope.OCCURRENCE, millis(third)) }

        val all = occurrences()
        assertEquals("more than one occurrence went", before - 1, all.size)
        assertTrue(
            "the cancelled occurrence is still there",
            all.none { it.start.toLocalDate() == third.toLocalDate() },
        )
    }

    @Test fun deletingTheFollowingTruncates() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))

        runBlocking { repository.delete(id, EditScope.THIS_AND_FOLLOWING, millis(third)) }

        val all = occurrences()
        assertEquals("the series did not stop at the third occurrence", 2, all.size)
        assertTrue(all.all { it.start.toLocalDate() < third.toLocalDate() })
    }

    @Test fun deletingAllRemovesTheSeries() {
        val id = weekly()

        runBlocking { repository.delete(id, EditScope.ALL, null) }

        assertEquals(emptyList<EventInstance>(), occurrences(id))
    }
}
