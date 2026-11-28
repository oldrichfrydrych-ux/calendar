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
     * A counted series keeps its count even where occurrences before the cut are not instances.
     *
     * The head's length was measured by counting instances, and an occurrence he had cancelled
     * has none while one he had moved has a row of its own — so the head looked shorter than the
     * rule says it is and the tail was handed a count that ran the event too many times.
     */
    @Test fun aCountedSeriesKeepsItsCountPastACancelledOccurrence() {
        val id = weekly(rule = "FREQ=WEEKLY;COUNT=6")
        val second = LocalDateTime.of(firstTuesday.plusWeeks(1), LocalTime.of(18, 0))
        val fourth = LocalDateTime.of(firstTuesday.plusWeeks(3), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.delete(id, EditScope.OCCURRENCE, occurrenceStart = millis(second))
            repository.save(
                draft.copy(start = fourth, end = fourth.plusHours(1), title = "Gym jinak"),
                EditScope.THIS_AND_FOLLOWING,
                occurrenceStart = millis(fourth),
            )
        }

        // Six were promised, one was cancelled: five remain, three of them in the new series.
        val all = occurrences()
        assertEquals(
            "the split ran the event more times than it promised: " +
                all.map { "${it.title}@${it.start.toLocalDate()}" },
            5,
            all.size,
        )
    }

    /** The same, for an occurrence before the cut that he had moved rather than cancelled. */
    @Test fun aCountedSeriesKeepsItsCountPastAMovedOccurrence() {
        val id = weekly(rule = "FREQ=WEEKLY;COUNT=6")
        val second = LocalDateTime.of(firstTuesday.plusWeeks(1), LocalTime.of(18, 0))
        val fourth = LocalDateTime.of(firstTuesday.plusWeeks(3), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = second.withHour(20), end = second.withHour(21), title = "Gym večer"),
                EditScope.OCCURRENCE,
                occurrenceStart = millis(second),
            )
            repository.save(
                draft.copy(start = fourth, end = fourth.plusHours(1), title = "Gym jinak"),
                EditScope.THIS_AND_FOLLOWING,
                occurrenceStart = millis(fourth),
            )
        }

        val all = occurrences()
        assertEquals(
            "the split ran the event more times than it promised: " +
                all.map { "${it.title}@${it.start.toLocalDate()}" },
            6,
            all.size,
        )
    }

    /**
     * A cut takes the series' own exceptions after it with it.
     *
     * The other one the review found. Truncating with `UNTIL` says nothing about exception rows,
     * and they are rows in their own right: he moves the fourth Tuesday, then moves Gym from the
     * third Tuesday on, and the fourth holds two Gyms for ever after.
     */
    @Test fun aSplitDoesNotLeaveAnEditedOccurrenceBehind() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val fourth = LocalDateTime.of(firstTuesday.plusWeeks(3), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = fourth, end = fourth.plusHours(1), title = "Gym později"),
                EditScope.OCCURRENCE,
                occurrenceStart = millis(fourth),
            )
            repository.save(
                draft.copy(start = third.withHour(17), end = third.withHour(18), title = "Gym dřív"),
                EditScope.THIS_AND_FOLLOWING,
                occurrenceStart = millis(third),
            )
        }

        val onTheFourth = occurrences().filter { it.start.toLocalDate() == fourth.toLocalDate() }
        assertEquals(
            "two events on one Tuesday: " + onTheFourth.map { "${it.title}@${it.start.toLocalTime()}" },
            listOf("Gym dřív"),
            onTheFourth.map { it.title },
        )
    }

    /** The same cut by a delete: an event he deleted must not survive as an exception. */
    @Test fun deletingTheFollowingTakesAnEditedOccurrenceWithIt() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val fourth = LocalDateTime.of(firstTuesday.plusWeeks(3), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = fourth, end = fourth.plusHours(1), title = "Gym později"),
                EditScope.OCCURRENCE,
                occurrenceStart = millis(fourth),
            )
            repository.delete(id, EditScope.THIS_AND_FOLLOWING, occurrenceStart = millis(third))
        }

        val left = occurrences()
        assertEquals(
            "left behind: " + left.map { "${it.title}@${it.start.toLocalDate()}" },
            2,
            left.size,
        )
    }

    /**
     * An occurrence he moved and then deleted has to stay deleted.
     *
     * The one the review found: an edited occurrence is its own row with no rule, so every screen
     * sees a one-off event and deletes it whole — and removing the row removes the "instead of"
     * with it, so the provider puts the original occurrence back. He deletes a Tuesday and Gym
     * returns at its old time, five seconds later, which reads as Do-day losing the delete.
     */
    @Test fun anOccurrenceMovedAndThenDeletedStaysDeleted() {
        val id = weekly()
        val third = LocalDateTime.of(firstTuesday.plusWeeks(2), LocalTime.of(18, 0))
        val draft = runBlocking { repository.loadDraft(id) }!!

        runBlocking {
            repository.save(
                draft.copy(start = third.withHour(20), end = third.withHour(21), title = "Gym později"),
                EditScope.OCCURRENCE,
                occurrenceStart = millis(third),
            )
        }
        // What the screens do with it: no rule of its own, so it is a one-off event.
        val moved = occurrences().single { it.start.toLocalDate() == third.toLocalDate() }
        assertEquals("an exception row looked like a series", false, moved.recurring)
        runBlocking { repository.delete(moved.eventId, EditScope.ALL, null) }

        val thatDay = occurrences().filter { it.start.toLocalDate() == third.toLocalDate() }
        assertEquals(
            "the deleted Tuesday came back: " + thatDay.map { "${it.title}@${it.start.toLocalTime()}" },
            emptyList<String>(),
            thatDay.map { it.title },
        )
        assertEquals("the rest of the series went with it", 8, occurrences().size)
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
