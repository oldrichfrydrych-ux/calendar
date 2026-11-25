package cz.olda.doday.ui.agenda

import cz.olda.doday.data.EventInstance
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * Grouping the phone's events into the days Agenda lists.
 *
 * The case that matters most is the one a reader notices immediately: something that spans days.
 * Being three days into a trip and seeing nothing about it is the failure this phase is measured
 * against, so a multi-day event belongs under every day it covers, not only its first.
 */
class AgendaItemsTest {

    private val monday = LocalDate.of(2026, 11, 30)

    private fun timed(id: Long, day: LocalDate, from: LocalTime, to: LocalTime, toDay: LocalDate = day) =
        EventInstance(
            eventId = id,
            calendarId = 1,
            title = "Event $id",
            location = null,
            description = null,
            allDay = false,
            start = LocalDateTime.of(day, from),
            end = LocalDateTime.of(toDay, to),
            color = 0,
            recurring = false,
            beginMillis = id,
        )

    private fun allDay(id: Long, from: LocalDate, toExclusive: LocalDate) = EventInstance(
        eventId = id,
        calendarId = 1,
        title = "All-day $id",
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(from, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(toExclusive, LocalTime.MIDNIGHT),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun days(events: List<EventInstance>, from: LocalDate = monday, length: Long = 5) =
        agendaDays(events, from, from.plusDays(length))

    @Test fun aDayEventSitsUnderItsOwnDayOnly() {
        val result = days(listOf(timed(1, monday, LocalTime.of(9, 0), LocalTime.of(10, 0))))

        assertEquals(listOf(1L), result.single { it.date == monday }.events.map { it.eventId })
        assertEquals(emptyList(), result.single { it.date == monday.plusDays(1) }.events)
    }

    /** 23:00 to 01:00 is one event and two days, and it has to be visible on both. */
    @Test fun anEventCrossingMidnightSitsUnderBothDays() {
        val event = timed(1, monday, LocalTime.of(23, 0), LocalTime.of(1, 0), toDay = monday.plusDays(1))

        val result = days(listOf(event))

        assertEquals(listOf(1L), result.single { it.date == monday }.events.map { it.eventId })
        assertEquals(listOf(1L), result.single { it.date == monday.plusDays(1) }.events.map { it.eventId })
    }

    @Test fun aThreeDayEventSitsUnderAllThree() {
        val trip = allDay(1, monday, monday.plusDays(3))

        val result = days(listOf(trip))

        for (offset in 0L..2L) {
            assertEquals(
                listOf(1L),
                result.single { it.date == monday.plusDays(offset) }.events.map { it.eventId },
                "day $offset of the trip is missing it",
            )
        }
        assertEquals(emptyList(), result.single { it.date == monday.plusDays(3) }.events)
    }

    @Test fun allDayEventsComeBeforeTimedOnes() {
        val events = listOf(
            timed(1, monday, LocalTime.of(9, 0), LocalTime.of(10, 0)),
            allDay(2, monday, monday.plusDays(1)),
        )

        assertEquals(listOf(2L, 1L), days(events).single { it.date == monday }.events.map { it.eventId })
    }

    @Test fun timedEventsAreInStartOrder() {
        val events = listOf(
            timed(1, monday, LocalTime.of(15, 0), LocalTime.of(16, 0)),
            timed(2, monday, LocalTime.of(9, 0), LocalTime.of(10, 0)),
            timed(3, monday, LocalTime.of(12, 0), LocalTime.of(13, 0)),
        )

        assertEquals(listOf(2L, 3L, 1L), days(events).single { it.date == monday }.events.map { it.eventId })
    }

    /** An empty day is still a day: Agenda says "nothing planned" rather than skipping it. */
    @Test fun everyDayInTheRangeIsPresentEvenWhenEmpty() {
        val result = days(emptyList())

        assertEquals(5, result.size)
        assertEquals(monday, result.first().date)
        assertEquals(monday.plusDays(4), result.last().date)
    }

    @Test fun daysComeBackInOrder() {
        val result = days(emptyList())

        assertEquals(result.map { it.date }.sorted(), result.map { it.date })
    }
}
