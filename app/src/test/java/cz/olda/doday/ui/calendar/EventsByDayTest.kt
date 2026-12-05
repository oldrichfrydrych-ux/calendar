package cz.olda.doday.ui.calendar

import cz.olda.doday.data.EventInstance
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * One pass over the events instead of one pass per day.
 *
 * Měsíc was asking every one of its forty-two cells to read the whole month's events twice —
 * once for its dots and once for its mark — and the header read them again for every day it
 * counted. That is eighty-five passes over the same list, on the frame that draws the month,
 * and it is what made paging between months drop one frame in five. The index below is the
 * same answer read once, so the rule that has to hold is that it agrees with `occursOn` day
 * for day: an index that is faster and differs anywhere is a wrong month drawn quickly.
 */
class EventsByDayTest {

    private val monday = LocalDate.of(2026, 11, 30)
    private val week = (0L until 7L).map { monday.plusDays(it) }

    private fun event(
        id: Long,
        day: LocalDate,
        from: LocalTime = LocalTime.of(9, 0),
        endDay: LocalDate = day,
        to: LocalTime = LocalTime.of(10, 0),
        allDay: Boolean = false,
    ) = EventInstance(
        eventId = id,
        calendarId = 15,
        title = "Event $id",
        location = null,
        description = null,
        allDay = allDay,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(endDay, to),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    @Test fun anEventSitsOnTheDayItIsOn() {
        val tuesday = monday.plusDays(1)
        val index = eventsByDay(week, listOf(event(1, tuesday)))

        assertEquals(listOf(1L), index.getValue(tuesday).map { it.eventId })
        assertEquals(emptyList(), index.getValue(monday))
    }

    /** A trip is on every day it covers, because every one of those days is spoken for. */
    @Test fun anEventIsOnEachDayItTouches() {
        val trip = event(1, monday.plusDays(1), endDay = monday.plusDays(3), to = LocalTime.of(18, 0))
        val index = eventsByDay(week, listOf(trip))

        val touched = week.filter { index.getValue(it).isNotEmpty() }
        assertEquals((1L..3L).map { monday.plusDays(it) }, touched)
    }

    /** The app's midnight convention: an event that ends at 00:00 ends the day before. */
    @Test fun anEventEndingAtMidnightDoesNotReachTheNextDay() {
        val evening = event(
            1,
            monday,
            from = LocalTime.of(22, 0),
            endDay = monday.plusDays(1),
            to = LocalTime.MIDNIGHT,
        )
        val index = eventsByDay(week, listOf(evening))

        assertEquals(listOf(1L), index.getValue(monday).map { it.eventId })
        assertEquals(emptyList(), index.getValue(monday.plusDays(1)))
    }

    /** A quiet day is an empty list, not a missing key: a caller must never have to ask twice. */
    @Test fun everyDayOfTheSpanIsAnswered() {
        val index = eventsByDay(week, emptyList())

        assertEquals(week, index.keys.toList())
        assertEquals(week.size, index.values.count { it.isEmpty() })
    }

    @Test fun anEventOutsideTheSpanIsLeftOut() {
        val index = eventsByDay(week, listOf(event(1, monday.minusDays(2)), event(2, monday.plusDays(9))))

        assertEquals(0, index.values.sumOf { it.size })
    }

    /**
     * The whole point, stated as the rule it has to keep.
     *
     * A mixed list, including the two shapes that get the edges wrong — a span that starts
     * before the window and one that ends after it — checked against the question each caller
     * used to ask by hand.
     */
    @Test fun theIndexAgreesWithOccursOnForEveryDay() {
        val events = listOf(
            event(1, monday, allDay = true, endDay = monday.plusDays(1), to = LocalTime.MIDNIGHT),
            event(2, monday.minusDays(2), endDay = monday.plusDays(1), to = LocalTime.of(12, 0)),
            event(3, monday.plusDays(5), endDay = monday.plusDays(12), to = LocalTime.of(12, 0)),
            event(4, monday.plusDays(3)),
            event(5, monday.plusDays(3), from = LocalTime.of(14, 0), to = LocalTime.of(15, 0)),
        )
        val index = eventsByDay(week, events)

        for (day in week) {
            assertEquals(
                events.filter { it.occursOn(day) }.map { it.eventId },
                index.getValue(day).map { it.eventId },
                "day $day",
            )
        }
    }
}
