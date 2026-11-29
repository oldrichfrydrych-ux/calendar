package cz.olda.doday.ui.inbox

import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Where a day is actually free, and when a goal usually happens.
 *
 * `freeMinutesOn` already answers how much of a day is left; this answers where, which is what a
 * suggestion needs. Same rules as that function on purpose — the window, the clock, all-day
 * events taking no time — because a gap the Week screen does not believe in would be a slot
 * Olda is told he has and does not.
 */
class GapsTest {

    private val window = FreeWindow.Default
    private val today: LocalDate = LocalDate.of(2026, 12, 1)
    private val tomorrow: LocalDate = today.plusDays(1)
    private val morning: LocalDateTime = LocalDateTime.of(today, LocalTime.of(8, 0))

    private fun event(
        day: LocalDate,
        from: LocalTime,
        to: LocalTime,
        title: String = "Porada",
        allDay: Boolean = false,
        id: Long = 1,
    ) = EventInstance(
        eventId = id,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = allDay,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(day, to),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, from)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    @Test fun anEmptyDayIsOneGap() {
        val found = gaps(tomorrow, emptyList(), morning, window)

        assertEquals(1, found.size)
        assertEquals(LocalTime.of(6, 0), found.single().start)
        assertEquals(LocalTime.of(22, 0), found.single().endInclusive)
    }

    @Test fun anEventSplitsTheDay() {
        val porada = event(tomorrow, LocalTime.of(16, 0), LocalTime.of(18, 0))

        val found = gaps(tomorrow, listOf(porada), morning, window)

        assertEquals(2, found.size)
        assertEquals(LocalTime.of(6, 0)..LocalTime.of(16, 0), found[0])
        assertEquals(LocalTime.of(18, 0)..LocalTime.of(22, 0), found[1])
    }

    /** Time that has gone is not free time, exactly as the Week screen counts it. */
    @Test fun todayStartsAtTheClock() {
        val afternoon = LocalDateTime.of(today, LocalTime.of(14, 30))

        val found = gaps(today, emptyList(), afternoon, window)

        assertEquals(LocalTime.of(14, 30), found.single().start)
    }

    @Test fun aDayAlreadyOverHasNoGaps() {
        assertTrue(gaps(today.minusDays(1), emptyList(), morning, window).isEmpty())
    }

    @Test fun anEventOutsideTheWindowTakesNothing() {
        val early = event(tomorrow, LocalTime.of(5, 0), LocalTime.of(6, 0), "Zubař")

        val found = gaps(tomorrow, listOf(early), morning, window)

        assertEquals(LocalTime.of(6, 0)..LocalTime.of(22, 0), found.single())
    }

    @Test fun touchingEventsLeaveNoSliver() {
        val first = event(tomorrow, LocalTime.of(16, 0), LocalTime.of(17, 0), id = 1)
        val second = event(tomorrow, LocalTime.of(17, 0), LocalTime.of(18, 0), id = 2)

        val found = gaps(tomorrow, listOf(first, second), morning, window)

        assertEquals(2, found.size)
        assertEquals(LocalTime.of(6, 0)..LocalTime.of(16, 0), found[0])
        assertEquals(LocalTime.of(18, 0)..LocalTime.of(22, 0), found[1])
    }

    @Test fun preferredHourIsTheMedianOfWhatWasBooked() {
        val past = listOf(
            event(today.minusDays(7), LocalTime.of(18, 0), LocalTime.of(19, 30), "Gym", id = 1),
            event(today.minusDays(5), LocalTime.of(18, 30), LocalTime.of(20, 0), "Gym", id = 2),
            event(today.minusDays(3), LocalTime.of(17, 30), LocalTime.of(19, 0), "Gym", id = 3),
        )

        assertEquals(LocalTime.of(18, 0), preferredHour(past, morning))
    }

    @Test fun preferredHourTakesTheLaterMiddleOfAnEvenNumber() {
        val past = listOf(
            event(today.minusDays(7), LocalTime.of(17, 0), LocalTime.of(18, 30), "Gym", id = 1),
            event(today.minusDays(5), LocalTime.of(18, 0), LocalTime.of(19, 30), "Gym", id = 2),
        )

        assertEquals(LocalTime.of(18, 0), preferredHour(past, morning))
    }

    /** An all-day occurrence starts at midnight and would drag the whole answer there. */
    @Test fun preferredHourIgnoresAllDayOccurrences() {
        val past = listOf(
            event(today.minusDays(9), LocalTime.MIDNIGHT, LocalTime.MIDNIGHT, "Gym", true, 1),
            event(today.minusDays(7), LocalTime.of(18, 0), LocalTime.of(19, 30), "Gym", id = 2),
            event(today.minusDays(5), LocalTime.of(18, 0), LocalTime.of(19, 30), "Gym", id = 3),
            event(today.minusDays(3), LocalTime.of(18, 0), LocalTime.of(19, 30), "Gym", id = 4),
        )

        assertEquals(LocalTime.of(18, 0), preferredHour(past, morning))
    }

    /** What is still ahead is where he was put, not where he goes. */
    @Test fun preferredHourIgnoresWhatIsStillAhead() {
        val past = listOf(
            event(today.minusDays(3), LocalTime.of(18, 0), LocalTime.of(19, 30), "Gym", id = 1),
            event(today.plusDays(2), LocalTime.of(7, 0), LocalTime.of(8, 30), "Gym", id = 2),
            event(today.plusDays(4), LocalTime.of(7, 0), LocalTime.of(8, 30), "Gym", id = 3),
        )

        assertEquals(LocalTime.of(18, 0), preferredHour(past, morning))
    }

    @Test fun preferredHourIsNullWithNoHistory() {
        assertNull(preferredHour(emptyList(), morning))
    }
}
