package cz.olda.doday.ui.free

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.calendar.eventsByDay
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * How much of a day is Olda's, and whether a day counts as free at all.
 *
 * Two different questions on purpose. Free *hours* ask where a real gap is, so his routine
 * occupies its hours like anything else. A free *day* asks whether the day is his, so the
 * routine does not count against it. Both look forward from `now`: time that has gone is not
 * free time.
 *
 * The clock is a parameter here, never read inside, which is the only reason any of this can be
 * pinned to a fixed instant.
 */
class FreeTimeTest {

    private val today = LocalDate.of(2026, 12, 1)
    private val now = LocalDateTime.of(today, LocalTime.of(9, 0))
    private val later = today.plusDays(3)

    private val routineCalendar = 36L
    private val ordinaryCalendar = 15L
    private val choices = CalendarChoices(
        listOf(
            CalendarChoice(routineCalendar, CalendarColor.TASKS, routine = true),
            CalendarChoice(ordinaryCalendar, CalendarColor.PERSONAL),
        ),
    )

    private fun event(
        day: LocalDate,
        from: LocalTime,
        to: LocalTime,
        calendarId: Long = ordinaryCalendar,
        endDay: LocalDate = day,
        recurring: Boolean = false,
    ) = EventInstance(
        eventId = 1,
        calendarId = calendarId,
        title = "Event",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(endDay, to),
        color = 0,
        recurring = recurring,
        beginMillis = 0,
    )

    private fun allDay(
        day: LocalDate,
        calendarId: Long = ordinaryCalendar,
        /** A birthday repeats yearly, which is what makes it routine; leave does not. */
        recurring: Boolean = false,
        title: String = "Dovolená",
    ) = EventInstance(
        eventId = 2,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = recurring,
        beginMillis = 0,
    )

    /** A birthday as Google Contacts actually writes one: all day, every year. */
    private fun birthday(day: LocalDate) =
        allDay(day, recurring = true, title = "Narozeniny")

    @Test fun anEmptyDayIsSixteenFreeHours() {
        assertEquals(960, freeMinutesOn(later, emptyList(), choices, now))
    }

    @Test fun eventsAreSubtracted() {
        val day = listOf(event(later, LocalTime.of(16, 0), LocalTime.of(18, 0)))

        assertEquals(840, freeMinutesOn(later, day, choices, now))
    }

    @Test fun onlyTheWindowCounts() {
        val early = listOf(event(later, LocalTime.of(5, 0), LocalTime.of(7, 0)))
        val late = listOf(event(later, LocalTime.of(23, 0), LocalTime.of(1, 0), endDay = later.plusDays(1)))

        assertEquals(900, freeMinutesOn(later, early, choices, now), "an event before 06:00 took its whole length")
        assertEquals(960, freeMinutesOn(later, late, choices, now), "an event after 22:00 took time from the day")
    }

    @Test fun overlappingEventsAreNotSubtractedTwice() {
        val day = listOf(
            event(later, LocalTime.of(16, 15), LocalTime.of(18, 0)),
            event(later, LocalTime.of(16, 30), LocalTime.of(18, 30)),
        )

        assertEquals(960 - 135, freeMinutesOn(later, day, choices, now))
    }

    /** A birthday is not a commitment: it marks the day and takes none of it. */
    @Test fun aRoutineAllDayEventTakesNoTime() {
        assertEquals(960, freeMinutesOn(later, listOf(birthday(later)), choices, now))
    }

    /**
     * Leave takes the whole day — Olda's call, 29 November.
     *
     * It had been the other way since Phase 2, because an all-day event consumes no hours: a week
     * away read as marked *and* free, with sixteen free hours a day. Phase 4 made the asymmetry
     * impossible to live with, since the suggester already refused such a day while the bar
     * beside it drew the day wide open.
     */
    @Test fun aDayHeIsAwayHasNoFreeHours() {
        assertEquals(0, freeMinutesOn(later, listOf(allDay(later)), choices, now))
    }

    @Test fun aDayHeIsAwayIsNotFree() {
        assertEquals(false, isFreeDay(later, listOf(allDay(later)), choices, now))
    }

    /** Marked as routine by its calendar rather than by repeating: a name day, a holiday. */
    @Test fun anAllDayEventOnARoutineCalendarCostsNothing() {
        val nameDay = listOf(allDay(later, calendarId = routineCalendar, title = "Svátek"))

        assertEquals(960, freeMinutesOn(later, nameDay, choices, now))
        assertEquals(true, isFreeDay(later, nameDay, choices, now))
    }

    /** A day already gone is zero either way, and leave on it changes nothing. */
    @Test fun leaveOnADayThatIsOverIsStillZero() {
        assertEquals(0, freeMinutesOn(today.minusDays(1), listOf(allDay(today.minusDays(1))), choices, now))
    }

    @Test fun todayCountsOnlyFromNow() {
        assertEquals(780, freeMinutesOn(today, emptyList(), choices, now))
    }

    @Test fun aDayThatIsOverIsZero() {
        assertEquals(0, freeMinutesOn(today.minusDays(1), emptyList(), choices, now))
    }

    @Test fun anEventAlreadyPastDoesNotSubtractTwice() {
        val day = listOf(event(today, LocalTime.of(7, 0), LocalTime.of(8, 0)))

        assertEquals(780, freeMinutesOn(today, day, choices, now))
    }

    @Test fun anEventRunningAcrossNowCountsOnlyWhatIsLeftOfIt() {
        val day = listOf(event(today, LocalTime.of(8, 30), LocalTime.of(9, 30)))

        assertEquals(750, freeMinutesOn(today, day, choices, now))
    }

    @Test fun aDayOfRoutineIsFree() {
        val day = listOf(
            event(later, LocalTime.of(6, 10), LocalTime.of(6, 50), calendarId = routineCalendar),
            event(later, LocalTime.of(16, 0), LocalTime.of(18, 0), recurring = true),
        )

        assertEquals(true, isFreeDay(later, day, choices, now))
    }

    @Test fun oneNonRoutineEventIsNotFree() {
        val day = listOf(
            event(later, LocalTime.of(6, 10), LocalTime.of(6, 50), calendarId = routineCalendar),
            event(later, LocalTime.of(16, 15), LocalTime.of(18, 0)),
        )

        assertEquals(false, isFreeDay(later, day, choices, now))
    }

    @Test fun aRepeatingEventIsRoutineWhereverItLives() {
        val gym = event(later, LocalTime.of(16, 0), LocalTime.of(18, 0), recurring = true)

        assertEquals(true, isRoutine(gym, choices))
    }

    /** A birthday is not a commitment. */
    @Test fun aDayOfBirthdaysIsFree() {
        assertEquals(true, isFreeDay(later, listOf(birthday(later)), choices, now))
    }

    @Test fun aDayThatIsOverIsNotFree() {
        assertEquals(false, isFreeDay(today.minusDays(1), emptyList(), choices, now))
    }

    @Test fun freeDaysOverCountsOnlyTheDaysGiven() {
        val days = listOf(later, later.plusDays(1), later.plusDays(2))
        val events = listOf(
            event(later.plusDays(1), LocalTime.of(16, 0), LocalTime.of(18, 0)),
            event(later.plusDays(9), LocalTime.of(16, 0), LocalTime.of(18, 0)),
        )

        assertEquals(2, freeDaysOver(days, events, choices, now))
    }

    @Test fun freeMinutesOverSumsTheDays() {
        val days = listOf(later, later.plusDays(1))
        val events = listOf(event(later, LocalTime.of(16, 0), LocalTime.of(18, 0)))

        assertEquals(960 - 120 + 960, freeMinutesOver(days, events, choices, now))
    }

    /** The window is Olda's now, and a longer day has more of itself left. */
    @Test fun aWiderWindowHasMoreFreeMinutes() {
        val wide = freeWindowOf(startHour = 5, endHour = 23)

        assertEquals(960, freeMinutesOn(later, emptyList(), choices, now))
        assertEquals(1080, freeMinutesOn(later, emptyList(), choices, now, wide))
    }

    @Test fun anEventOutsideTheWindowStillCostsNothing() {
        val events = listOf(event(later, LocalTime.of(4, 0), LocalTime.of(5, 0)))

        assertEquals(960, freeMinutesOn(later, events, choices, now))
        assertEquals(1080, freeMinutesOn(later, events, choices, now, freeWindowOf(5, 23)))
    }

    /** 05:00–07:00 is an hour of the default day and two of a wider one. */
    @Test fun anEventAcrossTheEdgeCostsOnlyWhatIsInside() {
        val events = listOf(event(later, LocalTime.of(5, 0), LocalTime.of(7, 0)))

        assertEquals(960 - 60, freeMinutesOn(later, events, choices, now))
        assertEquals(1080 - 120, freeMinutesOn(later, events, choices, now, freeWindowOf(5, 23)))
    }

    /** Today is counted from the clock, wherever the window's own end happens to be. */
    @Test fun aDayThatEndsAtElevenIsStillCountedForwardFromNow() {
        val halfPastTen = LocalDateTime.of(today, LocalTime.of(22, 30))

        assertEquals(30, freeMinutesOn(today, emptyList(), choices, halfPastTen, freeWindowOf(5, 23)))
        assertEquals(0, freeMinutesOn(today, emptyList(), choices, halfPastTen))
    }

    /** Midnight to eleven at night, the widest he can set: nothing outside it, nothing negative. */
    @Test fun nothingIsCountedOutsideTheWidestWindow() {
        val wholeDay = freeWindowOf(0, 23)
        val lateAtNight = listOf(event(later, LocalTime.of(23, 30), LocalTime.of(23, 45)))

        assertEquals(1380, freeMinutesOn(later, emptyList(), choices, now, wholeDay))
        assertEquals(1380, freeMinutesOn(later, lateAtNight, choices, now, wholeDay))
        assertEquals(0, freeMinutesOn(today.minusDays(1), emptyList(), choices, now, wholeDay))
    }

    /**
     * Olda's call, 28 November: a commitment outside the window still costs the day.
     *
     * Free *hours* and a free *day* answer different questions. The window says which hours are
     * worth counting, so a 04:00 start takes none of them away — but the day is no longer his,
     * and a day with the dentist in it at seven in the morning must not read as free.
     */
    @Test fun anEventOutsideTheWindowStillCostsTheDay() {
        val events = listOf(event(later, LocalTime.of(4, 0), LocalTime.of(5, 0)))

        assertEquals(960, freeMinutesOn(later, events, choices, now), "it took hours it is not inside")
        assertEquals(false, isFreeDay(later, events, choices, now))
        assertEquals(false, isFreeDay(later, events, choices, now, freeWindowOf(5, 23)))
    }

    /**
     * The same count, read from an index instead of from the list.
     *
     * Měsíc's header counts thirty-one days and used to walk the whole month's events once per
     * day, on the frame that draws the month. It hands in [eventsByDay] now, so the rule has to
     * be the same rule — a faster header that disagrees with the cells under it would give away
     * a day Olda no longer has.
     */
    @Test fun countingFreeDaysFromAnIndexAgreesWithCountingFromTheList() {
        val days = (0L until 31L).map { today.plusDays(it) }
        val events = listOf(
            event(today, LocalTime.of(10, 0), LocalTime.of(11, 0)),
            event(later, LocalTime.of(4, 0), LocalTime.of(5, 0)),
            event(today.plusDays(8), LocalTime.of(9, 0), LocalTime.of(9, 30), calendarId = routineCalendar),
            event(today.plusDays(12), LocalTime.of(22, 0), endDay = today.plusDays(14), to = LocalTime.of(8, 0)),
            allDay(today.plusDays(20)),
            allDay(today.plusDays(25), recurring = true),
        )

        assertEquals(
            freeDaysOver(days, events, choices, now),
            freeDaysOver(days, eventsByDay(days, events), choices, now),
        )
    }
}
