package cz.olda.doday.ui.inbox

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The one slot Do-day offers a goal that is behind.
 *
 * One, not a plan: Phase 5 is where a week gets arranged. What this has to get right is that the
 * slot is somewhere Olda would actually go — the hour he usually goes at, in a gap long enough
 * to hold it, on a day he is not away — because a slot he has to decline is worse than none.
 */
class SuggestTest {

    private val window = FreeWindow.Default

    /** A Tuesday, so the rest of the week is still ahead. */
    private val today: LocalDate = LocalDate.of(2026, 12, 1)
    private val wednesday: LocalDate = LocalDate.of(2026, 12, 2)
    private val thursday: LocalDate = LocalDate.of(2026, 12, 3)
    private val sunday: LocalDate = LocalDate.of(2026, 12, 6)

    private val from: LocalDateTime = LocalDateTime.of(today, LocalTime.of(9, 0))

    private val choices = CalendarChoices(
        listOf(
            CalendarChoice(2, CalendarColor.WORK),
            CalendarChoice(3, CalendarColor.PERSONAL, routine = true),
        ),
    )

    private val gym = Goal("g", "Gym", 90, 2, GoalPeriod.WEEK)

    private var ids = 0L

    private fun event(
        day: LocalDate,
        fromTime: LocalTime,
        toTime: LocalTime,
        title: String = "Porada",
    ) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, fromTime),
        end = LocalDateTime.of(day, toTime),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, fromTime)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun allDay(day: LocalDate, title: String, calendarId: Long) = EventInstance(
        eventId = ++ids,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, LocalTime.MIDNIGHT)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    /** What he has already done, at the hour he does it. */
    private fun history(at: LocalTime, title: String = "Gym") = listOf(
        event(today.minusDays(7), at, at.plusMinutes(90), title),
        event(today.minusDays(5), at, at.plusMinutes(90), title),
        event(today.minusDays(3), at, at.plusMinutes(90), title),
    )

    private fun blocked(day: LocalDate, fromTime: LocalTime = LocalTime.of(6, 0)) =
        event(day, fromTime, LocalTime.of(22, 0))

    @Test fun itPrefersTheHourTheGoalUsuallyHas() {
        val instances = history(LocalTime.of(18, 0)) +
            event(today, LocalTime.of(12, 0), LocalTime.of(22, 0))

        val slot = suggest(gym, listOf(today, wednesday), instances, choices, emptyList(), from, window)

        assertEquals(LocalDateTime.of(wednesday, LocalTime.of(18, 0)), slot)
    }

    /** Nothing to go on, so the evening: that is when a goal gets done, not nine in the morning. */
    @Test fun withNoHistoryItTakesTheEvening() {
        val instances = listOf(event(today, LocalTime.of(11, 0), LocalTime.of(17, 30)))

        val slot = suggest(gym, listOf(today), instances, choices, emptyList(), from, window)

        assertEquals(LocalDateTime.of(today, LocalTime.of(17, 30)), slot)
    }

    @Test fun withNoEveningItTakesWhatThereIs() {
        val instances = listOf(event(today, LocalTime.of(11, 0), LocalTime.of(22, 0)))

        val slot = suggest(gym, listOf(today), instances, choices, emptyList(), from, window)

        assertEquals(LocalDateTime.of(today, LocalTime.of(9, 0)), slot)
    }

    @Test fun aGapTooShortIsNotOffered() {
        val instances = listOf(
            event(today, LocalTime.of(9, 40), LocalTime.of(18, 0)),
            event(today, LocalTime.of(20, 0), LocalTime.of(22, 0)),
        )

        val slot = suggest(gym, listOf(today), instances, choices, emptyList(), from, window)

        assertEquals(LocalDateTime.of(today, LocalTime.of(18, 0)), slot)
    }

    @Test fun nothingThatFitsGivesNull() {
        val instances = listOf(event(today, LocalTime.of(9, 40), LocalTime.of(22, 0)))

        assertNull(suggest(gym, listOf(today), instances, choices, emptyList(), from, window))
    }

    /**
     * A whole day marked off is a day he is not there, and the grid being empty does not make it
     * free. A routine all-day event — a name day, a birthday — is not that.
     */
    @Test fun aDayHeIsAwayGetsNothing() {
        val away = listOf(allDay(wednesday, "Dovolená", calendarId = 2))

        assertNull(suggest(gym, listOf(wednesday), away, choices, emptyList(), from, window))

        val nameDay = listOf(allDay(wednesday, "Svátek má Blanka", calendarId = 3))

        assertNotNull(suggest(gym, listOf(wednesday), nameDay, choices, emptyList(), from, window))
    }

    /** Two goals must not be sent to the same minute, so a slot already handed out is gone. */
    @Test fun itNeverOffersASlotAlreadyTaken() {
        val instances = history(LocalTime.of(18, 0))
        val taken = listOf(LocalDateTime.of(wednesday, LocalTime.of(18, 0)))

        val slot = suggest(gym, listOf(wednesday, thursday), instances, choices, taken, from, window)

        assertEquals(LocalDateTime.of(thursday, LocalTime.of(18, 0)), slot)
    }

    @Test fun aMonthGoalLooksPastThisWeek() {
        val monday = LocalDate.of(2026, 12, 7)
        val week = listOf(today, wednesday, thursday) +
            listOf(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 5), sunday)
        val instances = history(LocalTime.of(18, 0)) +
            blocked(today, LocalTime.of(9, 0)) +
            week.drop(1).map { blocked(it) }

        val slot = suggest(
            gym.copy(period = GoalPeriod.MONTH),
            week + monday,
            instances,
            choices,
            emptyList(),
            from,
            window,
        )

        assertEquals(LocalDateTime.of(monday, LocalTime.of(18, 0)), slot)
    }

    @Test fun theSlotSnapsToTheQuarterHour() {
        val instances = history(LocalTime.of(18, 7))

        val slot = suggest(gym, listOf(wednesday), instances, choices, emptyList(), from, window)

        assertEquals(LocalDateTime.of(wednesday, LocalTime.of(18, 0)), slot)
    }

    @Test fun aPreferredHourTooLateInItsGapFallsBackToTheGapStart() {
        val instances = history(LocalTime.of(17, 45)) + listOf(
            event(wednesday, LocalTime.of(6, 0), LocalTime.of(17, 0)),
            event(wednesday, LocalTime.of(18, 0), LocalTime.of(22, 0)),
        )

        assertNull(suggest(gym, listOf(wednesday), instances, choices, emptyList(), from, window))

        val shorter = gym.copy(lengthMinutes = 45)

        assertEquals(
            LocalDateTime.of(wednesday, LocalTime.of(17, 0)),
            suggest(shorter, listOf(wednesday), instances, choices, emptyList(), from, window),
        )
    }

    /**
     * One gap and two goals that both fit: it goes to the one with the least room left to catch
     * up. A goal missing three occurrences is not saved by one slot; a goal missing one is.
     */
    @Test fun theGoalWithLeastRoomToMoveGetsTheGap() {
        val behind = Goal("b", "Běh", 90, 4, GoalPeriod.WEEK)
        val instances = listOf(
            blocked(today, LocalTime.of(9, 0)),
            blocked(wednesday),
            blocked(thursday),
            blocked(LocalDate.of(2026, 12, 4)),
            blocked(LocalDate.of(2026, 12, 5)),
            event(sunday, LocalTime.of(6, 0), LocalTime.of(20, 0)),
            event(sunday, LocalTime.of(21, 30), LocalTime.of(22, 0)),
        )

        val found = slots(listOf(gym, behind), { 1 }, instances, choices, from, window)

        assertEquals(LocalDateTime.of(sunday, LocalTime.of(20, 0)), found["g"])
        assertNull(found["b"])
    }

    /**
     * A goal he has only ever done late at night must not take the app down with it.
     *
     * A preferred hour is the median of what is in his calendar and nothing clamps it, so one
     * event at five to midnight snapped to the quarter is 1440 minutes — a time of day that does
     * not exist. It was built before the guard that would have refused it, and `slots` runs in
     * the shell's own composition, so the whole app went down from every tab.
     */
    @Test fun aLateNightHabitDoesNotOverflowTheDay() {
        val instances = history(LocalTime.of(23, 55))

        val slot = suggest(gym, listOf(wednesday), instances, choices, emptyList(), from, window)

        assertNotNull(slot)
        assertTrue(
            slot.toLocalTime() >= LocalTime.of(6, 0) && slot.toLocalTime() <= LocalTime.of(22, 0),
            "offered outside his window: ${slot.toLocalTime()}",
        )
    }

    /**
     * Two goals must not be offered hours that overlap, not merely hours that differ.
     *
     * A slot handed out is ninety minutes of his evening, not a minute: the second goal has to
     * see it as booked, or accepting both chips double-books him.
     */
    @Test fun twoGoalsAreNeverOfferedOverlappingHours() {
        val beh = Goal("b", "Běh", 60, 2, GoalPeriod.WEEK)
        val instances = history(LocalTime.of(18, 0)) +
            history(LocalTime.of(18, 30), "Běh") +
            blocked(today, LocalTime.of(9, 0)) +
            listOf(thursday, LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 5), sunday)
                .map { blocked(it) }

        val found = slots(listOf(gym, beh), { 1 }, instances, choices, from, window)

        assertEquals(LocalDateTime.of(wednesday, LocalTime.of(18, 0)), found["g"])
        assertEquals(LocalDateTime.of(wednesday, LocalTime.of(17, 0)), found["b"])
    }

    /**
     * A wide-open day is one long gap, and its start is six in the morning.
     *
     * Preferring a gap that *starts* in the evening answers the question only on a day that is
     * already busy; on an empty day — which is every day for a goal he has just typed — it
     * offered him the gym at six. The preference has to be about where in the gap the slot goes.
     */
    @Test fun withNoHistoryAWideOpenDayIsStillAnEvening() {
        val slot = suggest(gym, listOf(wednesday), emptyList(), choices, emptyList(), from, window)

        assertEquals(LocalDateTime.of(wednesday, LocalTime.of(17, 0)), slot)
    }

    @Test fun aMetGoalGetsNoSlotFromSlots() {
        val found = slots(listOf(gym), { 2 }, emptyList(), choices, from, window)

        assertFalse("g" in found)
    }
}
