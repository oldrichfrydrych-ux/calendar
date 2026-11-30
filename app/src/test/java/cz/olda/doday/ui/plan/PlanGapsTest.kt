package cz.olda.doday.ui.plan

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The free stretches of a day, as Plán needs them: in minutes, with their length, and refusing
 * a day Olda is not there for.
 *
 * `gaps()` answers where a day is free; this adds the one thing it does not, because the Inbox's
 * suggester has been filtering away-days for itself. A stretch Plán lit up on a day he is on
 * leave would be a slot he cannot take, and the whole screen is only worth trusting if every
 * outline on it is real.
 */
class PlanGapsTest {

    private val window = FreeWindow.Default
    private val today: LocalDate = LocalDate.of(2026, 12, 1)
    private val later: LocalDate = today.plusDays(3)
    private val from: LocalDateTime = LocalDateTime.of(today, LocalTime.of(9, 0))

    private val routineCalendar = 36L
    private val choices = CalendarChoices(
        listOf(
            CalendarChoice(routineCalendar, CalendarColor.TASKS, routine = true),
            CalendarChoice(2, CalendarColor.WORK),
        ),
    )

    private var ids = 0L

    private fun event(day: LocalDate, fromTime: LocalTime, toTime: LocalTime) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, fromTime),
        end = LocalDateTime.of(day, toTime),
        color = 0,
        recurring = false,
        beginMillis = 0,
    )

    private fun allDay(day: LocalDate, calendarId: Long = 2, recurring: Boolean = false) =
        EventInstance(
            eventId = ++ids,
            calendarId = calendarId,
            title = if (recurring) "Narozeniny" else "Dovolená",
            location = null,
            description = null,
            allDay = true,
            start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
            end = LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT),
            color = 0,
            recurring = recurring,
            beginMillis = LocalDateTime.of(day, LocalTime.MIDNIGHT)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )

    @Test fun anEmptyLaterDayIsOneStretch() {
        val found = planGaps(later, emptyList(), choices, from, window)

        assertEquals(1, found.size)
        assertEquals(360, found.single().startMinute)
        assertEquals(1320, found.single().endMinute)
        assertEquals(960, found.single().minutes)
    }

    @Test fun anEventSplitsTheDay() {
        val porada = event(later, LocalTime.of(16, 0), LocalTime.of(18, 0))

        val found = planGaps(later, listOf(porada), choices, from, window)

        assertEquals(listOf(360 to 960, 1080 to 1320), found.map { it.startMinute to it.endMinute })
    }

    @Test fun todayStartsAtTheClock() {
        val found = planGaps(today, emptyList(), choices, from, window)

        assertEquals(540, found.single().startMinute)
    }

    /** Leave takes the day, as of 29 November — so there is nowhere on it to put anything. */
    @Test fun aDayHeIsAwayHasNoStretches() {
        val away = listOf(allDay(later))

        assertTrue(planGaps(later, away, choices, from, window).isEmpty())
    }

    @Test fun aRoutineAllDayEventLeavesTheDayAlone() {
        val birthday = listOf(allDay(later, recurring = true))

        assertEquals(960, planGaps(later, birthday, choices, from, window).single().minutes)
    }

    @Test fun aDayThatIsOverHasNoStretches() {
        assertTrue(planGaps(today.minusDays(1), emptyList(), choices, from, window).isEmpty())
    }

    /** A ninety-minute stretch holds a ninety-minute goal. A `>` here loses the slot that fits. */
    @Test fun holdsAcceptsAStretchExactlyAsLongAsTheThing() {
        assertTrue(holds(PlanGap(1080, 1170), 90))
    }

    @Test fun holdsRefusesAStretchOneMinuteShort() {
        assertEquals(false, holds(PlanGap(1080, 1169), 90))
    }

    @Test fun dropAtGivesTheMinuteWhenTheWholeThingFits() {
        assertEquals(1080, dropAt(1080, 90, listOf(PlanGap(1080, 1320))))
    }

    /** The quarter-hour grain is the drop's own, not something the caller does to the minute. */
    @Test fun dropAtSnapsToTheQuarterHour() {
        assertEquals(1095, dropAt(1099, 90, listOf(PlanGap(1080, 1320))))
    }

    /**
     * A stretch begins where the last event ended, and events end at 9:07.
     *
     * Snapping the point on its own rounds the top of such a stretch backwards, out of the
     * stretch and into the meeting before it — and the drop was then refused on the one place in
     * a free stretch he is most likely to aim at. Today every stretch starts off the quarter,
     * because the first one starts at the clock.
     */
    @Test fun dropAtKeepsTheStartInsideAStretchThatBeginsOffTheQuarter() {
        assertEquals(547, dropAt(547, 60, listOf(PlanGap(547, 1320))))
    }

    /**
     * And at the other end it slides back to the last minute that fits.
     *
     * The outline lights up for a stretch that can hold the thing, so every point inside it has
     * to take it. Refusing the lower half of a lit stretch is the screen promising what the drop
     * will not do — and because the ghost sits in the slot it will take for the whole drag, what
     * he lets go of is what he saw.
     */
    @Test fun dropAtSlidesBackToTheLastMinuteThatFits() {
        assertEquals(1230, dropAt(1260, 90, listOf(PlanGap(1080, 1320))))
    }

    /** What it does refuse: a stretch that cannot hold the thing at all. */
    @Test fun dropAtRefusesAStretchTooShortForTheThing() {
        assertNull(dropAt(1100, 90, listOf(PlanGap(1080, 1120))))
    }

    @Test fun dropAtRefusesAMinuteInNoStretch() {
        assertNull(dropAt(1000, 30, listOf(PlanGap(1080, 1320))))
    }

    @Test fun dropAtRefusesWhenNothingIsFree() {
        assertNull(dropAt(1080, 30, emptyList()))
    }

    /**
     * Where a tap puts something, as against where a drag puts it.
     *
     * The earliest stretch that can hold the thing, at that stretch's own start — "somewhere
     * sensible", which is all a tap can mean. Putting it in the *best* stretch would be the app
     * having an opinion about his day that he never asked for, and putting it exactly here is
     * what the drag is for.
     */
    @Test fun firstFitTakesTheEarliestStretchThatHoldsIt() {
        val gaps = listOf(PlanGap(360, 400), PlanGap(600, 800))
        assertEquals(600, firstFit(gaps, 90))
    }

    @Test fun firstFitRefusesWhenNothingHoldsIt() {
        assertNull(firstFit(listOf(PlanGap(360, 400)), 90))
    }

    @Test fun firstFitRefusesAnEmptyDay() {
        assertNull(firstFit(emptyList(), 30))
    }

    /** A stretch exactly as long as the thing is a stretch that holds it, as `holds` has it. */
    @Test fun firstFitTakesAStretchExactlyAsLongAsTheThing() {
        assertEquals(360, firstFit(listOf(PlanGap(360, 450)), 90))
    }

    /**
     * On today a stretch starts at the clock, and nobody plans anything for 14:07.
     *
     * The drop has the quarter-hour snap under the finger; a tap has no finger to snap, so it
     * rounds up to the next quarter itself. Up and not down, because down is a minute that has
     * already gone.
     */
    @Test fun firstFitRoundsUpToTheQuarterItCanStartOn() {
        assertEquals(855, firstFit(listOf(PlanGap(847, 1320)), 60))
    }

    /** Unless rounding up would push it past the end, in which case the exact start fits. */
    @Test fun firstFitKeepsTheExactStartWhenRoundingUpWouldNotFit() {
        assertEquals(847, firstFit(listOf(PlanGap(847, 907)), 60))
    }
}
