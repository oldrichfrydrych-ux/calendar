package cz.olda.doday.widget

import cz.olda.doday.data.EventInstance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * When the widgets next have something new to say.
 *
 * The one piece of the refresh plumbing that can be checked without a phone, and the one worth
 * checking hardest: too eager and the alarm wakes the calendar provider all night, too lazy and
 * "za 25 minut" sits on the home screen saying 25 for a quarter of an hour.
 */
class NextWakeTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 3)

    private var ids = 0L

    private fun event(from: LocalTime, to: LocalTime): EventInstance {
        val start = LocalDateTime.of(today, from)
        return EventInstance(
            eventId = ++ids,
            calendarId = 2,
            title = "Porada",
            location = null,
            description = null,
            allDay = false,
            start = start,
            end = LocalDateTime.of(today, to),
            color = 0,
            recurring = false,
            beginMillis = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
    }

    private fun at(time: LocalTime) = LocalDateTime.of(today, time)

    @Test fun insideTheHourBeforeAnEventItIsEveryFiveMinutes() {
        val soon = event(LocalTime.of(10, 40), LocalTime.of(11, 40))

        assertEquals(at(LocalTime.of(10, 5)), nextWake(at(LocalTime.of(10, 0)), listOf(soon)))
    }

    @Test fun otherwiseItIsEveryQuarterHour() {
        val later = event(LocalTime.of(14, 0), LocalTime.of(15, 0))

        assertEquals(at(LocalTime.of(10, 15)), nextWake(at(LocalTime.of(10, 1)), listOf(later)))
    }

    @Test fun anEventsStartAndEndAreBothWakes() {
        val starting = event(LocalTime.of(10, 3), LocalTime.of(11, 0))
        assertEquals(at(LocalTime.of(10, 3)), nextWake(at(LocalTime.of(10, 0)), listOf(starting)))

        val ending = event(LocalTime.of(9, 0), LocalTime.of(10, 12))
        assertEquals(at(LocalTime.of(10, 12)), nextWake(at(LocalTime.of(10, 5)), listOf(ending)))
    }

    /** No events, but the free-hours figure shrinks all day whether or not anything happens. */
    @Test fun withNoEventsItIsStillTheNextQuarterHour() {
        assertEquals(at(LocalTime.of(10, 15)), nextWake(at(LocalTime.of(10, 7)), emptyList()))
    }

    @Test fun itNeverReturnsATimeInThePast() {
        val gone = event(LocalTime.of(8, 0), LocalTime.of(9, 0))
        val onTheTick = at(LocalTime.of(10, 15))

        assertEquals(at(LocalTime.of(10, 30)), nextWake(onTheTick, listOf(gone)))
        assertTrue(
            "a wake landed in the past",
            nextWake(at(LocalTime.of(10, 15, 30)), listOf(gone)).isAfter(at(LocalTime.of(10, 15, 30))),
        )
    }
}
