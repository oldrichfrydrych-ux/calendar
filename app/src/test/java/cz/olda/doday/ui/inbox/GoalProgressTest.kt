package cz.olda.doday.ui.inbox

import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A goal's progress read off the calendar Olda already keeps.
 *
 * Nothing here is a separate record of what he did: the events in his calendar are the record,
 * so the count can never disagree with what he can see. That is also why the match is on the
 * title and nothing else — he writes "Ráno · Matematika" and means his goal.
 */
class GoalProgressTest {

    /** A Tuesday, so a week's edges are visible on both sides of today. */
    private val today: LocalDate = LocalDate.of(2026, 12, 1)

    private val gym = Goal("g", "Gym", 90, 2, GoalPeriod.WEEK)

    private fun event(
        title: String,
        day: LocalDate,
        at: LocalTime = LocalTime.of(18, 0),
        allDay: Boolean = false,
        id: Long = 1,
    ) = EventInstance(
        eventId = id,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = allDay,
        start = if (allDay) LocalDateTime.of(day, LocalTime.MIDNIGHT) else LocalDateTime.of(day, at),
        end = if (allDay) {
            LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT)
        } else {
            LocalDateTime.of(day, at).plusMinutes(90)
        },
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, if (allDay) LocalTime.MIDNIGHT else at)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    @Test fun aWeekRunsMondayToSunday() {
        val period = periodOf(gym, today)

        assertEquals(LocalDate.of(2026, 11, 30), period.start)
        assertEquals(LocalDate.of(2026, 12, 6), period.endInclusive)
    }

    @Test fun aMonthRunsEndToEnd() {
        val period = periodOf(gym.copy(period = GoalPeriod.MONTH), today)

        assertEquals(LocalDate.of(2026, 12, 1), period.start)
        assertEquals(LocalDate.of(2026, 12, 31), period.endInclusive)
    }

    @Test fun aNeedleCatchesHisOwnTitles() {
        val period = periodOf(gym, today)
        val matematika = Goal("m", "Matematika", 60, 3, GoalPeriod.WEEK)

        assertEquals(
            1,
            counted(matematika, listOf(event("Ráno · Matematika", today)), period).size,
        )
        assertEquals(
            2,
            counted(
                gym,
                listOf(event("Gym", today), event("Gym s Petrem", today, id = 2)),
                period,
            ).size,
        )
    }

    @Test fun accentsAndCaseDoNotMatter() {
        val period = periodOf(gym, today)
        val lower = gym.copy(title = "gym")

        assertEquals(
            2,
            counted(lower, listOf(event("GYM", today), event("Gým", today, id = 2)), period).size,
        )
    }

    @Test fun anEventOutsideThePeriodDoesNotCount() {
        val period = periodOf(gym, today)

        assertTrue(counted(gym, listOf(event("Gym", LocalDate.of(2026, 12, 7))), period).isEmpty())
    }

    /** Booked counts: a slot he has already made for himself is the goal met, not a wish. */
    @Test fun aBookedFutureEventCounts() {
        val period = periodOf(gym, today)

        assertEquals(1, counted(gym, listOf(event("Gym", LocalDate.of(2026, 12, 4))), period).size)
    }

    @Test fun anAllDayEventCounts() {
        val period = periodOf(gym, today)

        assertEquals(1, counted(gym, listOf(event("Gym", today, allDay = true)), period).size)
    }

    /** The screen shows him which events it counted, so the list is the answer, not a number. */
    @Test fun itCountsTheEventsNotJustHowMany() {
        val period = periodOf(gym, today)
        val evening = event("Gym", today, at = LocalTime.of(18, 0), id = 1)
        val morning = event("Gym s Petrem", today, at = LocalTime.of(7, 0), id = 2)

        val found = counted(gym, listOf(evening, morning), period)

        assertEquals(listOf(morning, evening), found)
    }

    /** A plain substring match catches more than he meant, and says so rather than hiding it. */
    @Test fun aNeedleThatMatchesMoreThanHeMeantStillCounts() {
        val period = periodOf(gym, today)
        val school = event("Gymnázium", today)

        assertEquals(listOf(school), counted(gym, listOf(school), period))
    }

    @Test fun aBlankNeedleCountsNothing() {
        val period = periodOf(gym, today)

        assertTrue(counted(gym.copy(title = "  "), listOf(event("Gym", today)), period).isEmpty())
    }

    /** The first of the month is a Tuesday here: the week reaches back into November. */
    @Test fun aWeekStraddlingAMonthIsStillTheWeek() {
        val period = periodOf(gym, today)

        assertEquals(
            1,
            counted(gym, listOf(event("Gym", LocalDate.of(2026, 11, 30))), period).size,
        )
    }
}
