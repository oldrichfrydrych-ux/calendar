package cz.olda.doday.ui.day

import cz.olda.doday.data.EventInstance
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Placing a day's events on the hour grid.
 *
 * Positions are minutes from the day's own midnight by the clock, not elapsed time. That is
 * what makes a daylight-saving day need no special case: the clock still reads 0:00 to 24:00 on
 * the day the hour moves, and an event at nine in the morning is still 540 minutes down.
 */
class DayLayoutTest {

    private val day = LocalDate.of(2026, 12, 1)

    private fun at(id: Long, from: LocalTime, to: LocalTime, onDay: LocalDate = day, endDay: LocalDate = onDay) =
        EventInstance(
            eventId = id,
            calendarId = 1,
            title = "Event $id",
            location = null,
            description = null,
            allDay = false,
            start = LocalDateTime.of(onDay, from),
            end = LocalDateTime.of(endDay, to),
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

    @Test fun oneEventTakesTheWholeWidthAtItsOwnHours() {
        val placed = layoutDay(listOf(at(1, LocalTime.of(9, 0), LocalTime.of(10, 0))), day).single()

        assertEquals(540, placed.startMinute)
        assertEquals(600, placed.endMinute)
        assertEquals(0, placed.column)
        assertEquals(1, placed.columnCount)
    }

    /** Two meetings at nine: both have to be visible, neither hidden behind the other. */
    @Test fun eventsAtTheSameTimeShareTheWidth() {
        val placed = layoutDay(
            listOf(
                at(1, LocalTime.of(9, 0), LocalTime.of(10, 0)),
                at(2, LocalTime.of(9, 0), LocalTime.of(10, 0)),
            ),
            day,
        )

        assertEquals(2, placed.size)
        assertEquals(listOf(0, 1), placed.map { it.column }.sorted())
        assertTrue(placed.all { it.columnCount == 2 }, "both should know the cluster is two wide")
    }

    @Test fun threeOverlappingEventsEachGetAThird() {
        val placed = layoutDay(
            listOf(
                at(1, LocalTime.of(9, 0), LocalTime.of(12, 0)),
                at(2, LocalTime.of(10, 0), LocalTime.of(11, 0)),
                at(3, LocalTime.of(10, 30), LocalTime.of(11, 30)),
            ),
            day,
        )

        assertTrue(placed.all { it.columnCount == 3 }, "all three overlap, so all are a third wide")
        assertEquals(listOf(0, 1, 2), placed.map { it.column }.sorted())
    }

    /** One ending exactly as the next begins is not an overlap; they are simply consecutive. */
    @Test fun eventsThatOnlyTouchDoNotOverlap() {
        val placed = layoutDay(
            listOf(
                at(1, LocalTime.of(9, 0), LocalTime.of(10, 0)),
                at(2, LocalTime.of(10, 0), LocalTime.of(11, 0)),
            ),
            day,
        )

        assertTrue(placed.all { it.columnCount == 1 }, "touching events should each be full width")
    }

    @Test fun anEventFromYesterdayStartsAtTheTopOfToday() {
        val overnight = at(1, LocalTime.of(23, 0), LocalTime.of(1, 0), onDay = day.minusDays(1), endDay = day)

        val placed = layoutDay(listOf(overnight), day).single()

        assertEquals(0, placed.startMinute)
        assertEquals(60, placed.endMinute)
    }

    @Test fun anEventRunningPastMidnightStopsAtTheBottomOfToday() {
        val overnight = at(1, LocalTime.of(23, 0), LocalTime.of(1, 0), onDay = day, endDay = day.plusDays(1))

        val placed = layoutDay(listOf(overnight), day).single()

        assertEquals(23 * 60, placed.startMinute)
        assertEquals(24 * 60, placed.endMinute)
    }

    /**
     * A short event is drawn taller than it is, so its name fits.
     *
     * Olda's "10 minut pro sebe" came out as a sliver with the top half of a word showing. An
     * hour is 64 dp on the grid, so ten minutes is eleven: less than one line of text. Drawing
     * it as half an hour is a small lie about the length and the only way the thing is legible
     * at all; the exact times are a tap away on the detail screen, and in Agenda beside it.
     */
    @Test fun aShortEventIsGivenRoomForItsName() {
        val ten = at(1, LocalTime.of(6, 50), LocalTime.of(7, 0))

        val placed = layoutDay(listOf(ten), day).single()

        assertEquals(410, placed.startMinute, "a short event should not be moved")
        assertEquals(410 + SHORTEST_READABLE_MINUTES, placed.endMinute)
    }

    @Test fun aLongEnoughEventIsLeftAlone() {
        val hour = at(1, LocalTime.of(9, 0), LocalTime.of(10, 0))

        val placed = layoutDay(listOf(hour), day).single()

        assertEquals(600, placed.endMinute, "an hour-long event was stretched")
    }

    /** Room for the name must not be found by running off the bottom of the grid. */
    @Test fun aShortEventLateAtNightStaysOnTheGrid() {
        val late = at(1, LocalTime.of(23, 55), LocalTime.of(23, 59))

        val placed = layoutDay(listOf(late), day).single()

        assertEquals(MINUTES_IN_DAY, placed.endMinute)
        assertEquals(MINUTES_IN_DAY - SHORTEST_READABLE_MINUTES, placed.startMinute)
    }

    /**
     * A trip that covers the whole of today belongs above the grid, not down it.
     *
     * Drawn on the grid it is a full-height capsule from midnight to midnight, and every other
     * event that day is pushed into a half-width column beside it. Agenda already calls this
     * "Celý den" on the middle days, so the two views would also disagree.
     */
    @Test fun aTimedEventCoveringTheWholeDayGoesInTheStrip() {
        val trip = at(1, LocalTime.of(10, 0), LocalTime.of(16, 0), onDay = day.minusDays(1), endDay = day.plusDays(1))

        assertEquals(listOf(1L), allDayOf(listOf(trip), day).map { it.eventId })
        assertEquals(emptyList(), layoutDay(listOf(trip), day).map { it.instance.eventId })
    }

    /** Its own first and last days are different: there it starts or ends at a real time. */
    @Test fun theTripIsOnTheGridOnTheDaysItStartsAndEnds() {
        val trip = at(1, LocalTime.of(10, 0), LocalTime.of(16, 0), onDay = day, endDay = day.plusDays(2))

        val onItsFirstDay = layoutDay(listOf(trip), day).single()

        assertEquals(600, onItsFirstDay.startMinute)
        assertEquals(MINUTES_IN_DAY, onItsFirstDay.endMinute)
        assertEquals(emptyList(), allDayOf(listOf(trip), day).map { it.eventId })

        val last = day.plusDays(2)
        val onItsLastDay = layoutDay(listOf(trip), last).single()

        assertEquals(0, onItsLastDay.startMinute)
        assertEquals(960, onItsLastDay.endMinute)
    }

    /** A night out that ends tomorrow morning covers neither day whole; it stays on the grid. */
    @Test fun anOvernightEventStaysOnTheGrid() {
        val night = at(1, LocalTime.of(22, 0), LocalTime.of(2, 0), onDay = day.minusDays(1), endDay = day)

        assertEquals(emptyList(), allDayOf(listOf(night), day).map { it.eventId })
        assertEquals(1, layoutDay(listOf(night), day).size)
    }

    /** Czechia moves the clock on the last Sunday of March; the grid still reads 0:00 to 24:00. */
    @Test fun aDaylightSavingDayPlacesEventsByTheClock() {
        val springForward = LocalDate.of(2027, 3, 28)
        val event = at(1, LocalTime.of(9, 0), LocalTime.of(10, 0), onDay = springForward)

        val placed = layoutDay(listOf(event), springForward).single()

        assertEquals(540, placed.startMinute)
        assertEquals(600, placed.endMinute)
    }

    @Test fun nothingIsPlacedOutsideTheGrid() {
        val events = listOf(
            at(1, LocalTime.of(23, 0), LocalTime.of(1, 0), onDay = day.minusDays(1), endDay = day),
            at(2, LocalTime.of(23, 0), LocalTime.of(1, 0), onDay = day, endDay = day.plusDays(1)),
        )

        for (placed in layoutDay(events, day)) {
            assertTrue(placed.startMinute in 0..1440, "start ${placed.startMinute} is off the grid")
            assertTrue(placed.endMinute in 0..1440, "end ${placed.endMinute} is off the grid")
            assertTrue(placed.endMinute > placed.startMinute, "an event with no height is invisible")
        }
    }

    @Test fun allDayEventsBelongAboveTheGridNotOnIt() {
        val events = listOf(
            allDay(1, day, day.plusDays(1)),
            at(2, LocalTime.of(9, 0), LocalTime.of(10, 0)),
        )

        assertEquals(listOf(2L), layoutDay(events, day).map { it.instance.eventId })
        assertEquals(listOf(1L), allDayOf(events, day).map { it.eventId })
    }

    @Test fun aMultiDayEventCountsAsAllDayOnEveryDayItCovers() {
        val trip = allDay(1, day.minusDays(1), day.plusDays(2))

        assertEquals(listOf(1L), allDayOf(listOf(trip), day).map { it.eventId })
    }
}
