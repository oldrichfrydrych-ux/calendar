package cz.olda.doday.ui.agenda

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.week.bandBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The three numbers the card over today says, and where the clock sits on its bar.
 *
 * Every one of them is somebody else's answer read back: the count is the day's own events, the
 * free minutes are `freeMinutesOn` to the minute, and the bar is `bandBlocks` — the same
 * placement a week band uses. A card that worked any of these out for itself would eventually
 * disagree with the screen next to it, and three numbers that disagree are worse than none.
 */
class DaySummaryTest {

    private val day = LocalDate.of(2026, 12, 1)
    private val window = FreeWindow.Default
    private val choices = CalendarChoices(
        listOf(
            CalendarChoice(2, CalendarColor.WORK),
            CalendarChoice(3, CalendarColor.PERSONAL, routine = true),
        ),
    )

    private var ids = 0L

    private fun event(
        from: LocalTime,
        to: LocalTime,
        on: LocalDate = day,
        calendarId: Long = 2,
    ) = EventInstance(
        eventId = ++ids,
        calendarId = calendarId,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(on, from),
        end = LocalDateTime.of(on, to),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(on, from)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun allDay(on: LocalDate = day) = EventInstance(
        eventId = ++ids,
        calendarId = 3,
        title = "Narozeniny",
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(on, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(on.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = true,
        beginMillis = 0,
    )

    private fun summary(
        instances: List<EventInstance>,
        now: LocalDateTime = LocalDateTime.of(day, LocalTime.of(9, 0)),
    ) = daySummary(day, instances, choices, now, window)

    /**
     * All of them, an all-day one included, as the Dnes widget counts them.
     *
     * "3 události" is an answer to "how much is on today", and a birthday is on today. The two
     * must agree: the same day counted two ways on the home screen and in the app is the kind
     * of difference nobody can explain afterwards.
     */
    @Test fun itCountsEveryEventOnTheDay() {
        val events = listOf(
            event(LocalTime.of(10, 0), LocalTime.of(11, 0)),
            event(LocalTime.of(15, 0), LocalTime.of(16, 0)),
            allDay(),
            event(LocalTime.of(10, 0), LocalTime.of(11, 0), on = day.plusDays(1)),
        )

        assertEquals(3, summary(events).events)
    }

    @Test fun theFreeMinutesAreTheOnesTheRestOfTheAppCounts() {
        val events = listOf(event(LocalTime.of(10, 0), LocalTime.of(11, 30)))
        val now = LocalDateTime.of(day, LocalTime.of(9, 0))

        assertEquals(
            freeMinutesOn(day, events, choices, now, window),
            summary(events, now).freeMinutes,
        )
    }

    @Test fun theBarIsPlacedExactlyAsAWeekBandIs() {
        val events = listOf(
            event(LocalTime.of(10, 0), LocalTime.of(11, 30)),
            event(LocalTime.of(15, 0), LocalTime.of(16, 0)),
        )

        assertEquals(bandBlocks(day, events, window), summary(events).blocks)
    }

    @Test fun theNowTickSitsWhereTheClockIs() {
        val at = LocalDateTime.of(day, LocalTime.of(14, 0))

        // 14:00 is eight hours into a sixteen-hour window.
        assertEquals(0.5f, summary(emptyList(), at).nowFraction!!, 0.0001f)
    }

    /** Before six in the morning and after ten at night there is no tick to draw. */
    @Test fun theNowTickIsNotDrawnOutsideTheWindow() {
        assertNull(summary(emptyList(), LocalDateTime.of(day, LocalTime.of(5, 0))).nowFraction)
        assertNull(summary(emptyList(), LocalDateTime.of(day, LocalTime.of(23, 0))).nowFraction)
    }

    /** The card is drawn over today; a clock on another day has no place on this bar. */
    @Test fun theNowTickIsNotDrawnOnAnotherDay() {
        val yesterday = LocalDateTime.of(day.minusDays(1), LocalTime.of(14, 0))

        assertNull(summary(emptyList(), yesterday).nowFraction)
    }

    @Test fun anEmptyDayIsThreeZerosAndNoBar() {
        val quiet = summary(emptyList(), LocalDateTime.of(day, LocalTime.of(22, 30)))

        assertEquals(0, quiet.events)
        assertEquals(0, quiet.freeMinutes)
        assertEquals(emptyList<Any>(), quiet.blocks)
    }
}
