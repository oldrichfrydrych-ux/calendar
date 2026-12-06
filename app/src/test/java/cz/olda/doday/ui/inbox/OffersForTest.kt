package cz.olda.doday.ui.inbox

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * A suggestion and the one time to fall back on, which is what Týden's section draws.
 *
 * The first time is `slots`' own answer and nothing else — the app, the widgets and this screen
 * may never offer Olda three different Tuesdays. The second is the same question asked again
 * with the chosen day off the table, so "or else" always means another day: two chips an hour
 * apart would be a choice between two halves of the same evening, which is not a choice.
 */
class OffersForTest {

    private val window = FreeWindow.Default
    private val today: LocalDate = LocalDate.of(2026, 12, 1)
    private val now: LocalDateTime = LocalDateTime.of(today, LocalTime.of(9, 0))

    private val choices = CalendarChoices(
        listOf(
            CalendarChoice(2, CalendarColor.WORK),
            CalendarChoice(3, CalendarColor.PERSONAL, routine = true),
        ),
    )

    private val gym = Goal("g", "Gym", 90, 2, GoalPeriod.WEEK)
    private val run = Goal("r", "Běh", 45, 3, GoalPeriod.WEEK)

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
        beginMillis = LocalDateTime.of(day, fromTime)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    /** Every hour of [day] inside the window spoken for. */
    private fun packed(day: LocalDate) =
        (6..21).map { event(day, LocalTime.of(it, 0), LocalTime.of(it + 1, 0)) }

    private fun offers(
        goals: List<Goal>,
        counted: (Goal) -> Int,
        instances: List<EventInstance> = emptyList(),
    ) = offersFor(
        goals = goals,
        counted = counted,
        instances = instances,
        choices = choices,
        now = now,
        window = window,
    )

    private fun ghosts(
        goals: List<Goal>,
        counted: (Goal) -> Int,
        instances: List<EventInstance> = emptyList(),
    ) = ghostsFor(
        goals = goals,
        counted = counted,
        instances = instances,
        choices = choices,
        now = now,
        window = window,
    )

    /** The screen beside the bands and the ghost on the bands are the same offer. */
    @Test fun anOfferCarriesTheSameTimeTheGhostDoes() {
        val offered = offers(listOf(gym, run), counted = { 0 })
        val drawn = ghosts(listOf(gym, run), counted = { 0 })

        assertEquals(drawn.map { it.goalId to it.at }, offered.map { it.goal.id to it.at })
    }

    @Test fun anOfferCarriesTheGoalsOwnTitleAndLength() {
        val offered = offers(listOf(run), counted = { 0 }).first()

        assertEquals("Běh", offered.goal.title)
        assertEquals(45, offered.goal.lengthMinutes)
    }

    @Test fun theSecondTimeIsOnAnotherDay() {
        val offered = offers(listOf(gym), counted = { 0 }).first()

        assertNotEquals(null, offered.orElse)
        assertNotEquals(offered.at.toLocalDate(), offered.orElse?.toLocalDate())
    }

    /** Nowhere else to go is no second chip, not an empty one. */
    @Test fun aWeekWithOnlyOneOpenDayHasNoSecondTime() {
        val rest = (1L..5L).flatMap { packed(today.plusDays(it)) }

        assertNull(offers(listOf(gym), counted = { 0 }, instances = rest).first().orElse)
    }

    /**
     * Four times, four minutes. A second goal's fall-back landing on the first goal's — or on
     * another fall-back — would double-book him the moment he took both.
     */
    @Test fun noTwoTimesOfferedAreTheSameMinute() {
        val offered = offers(listOf(gym, run), counted = { 0 })
        val times = offered.map { it.at } + offered.mapNotNull { it.orElse }

        assertEquals(4, times.size)
        assertEquals(times.size, times.toSet().size)
    }

    @Test fun aGoalThatIsNotBehindMakesNoOffer() {
        assertTrue(offers(listOf(gym), counted = { 2 }).isEmpty())
    }

    @Test fun aGoalWithNowhereToGoMakesNoOffer() {
        val week = (0L..6L).flatMap { packed(today.plusDays(it)) }

        assertTrue(offers(listOf(gym), counted = { 0 }, instances = week).isEmpty())
    }

    /** The order the goals came in, exactly as the ghosts keep it. */
    @Test fun theOffersKeepTheOrderTheGoalsCameIn() {
        val counted = { _: Goal -> 0 }

        assertEquals(listOf("g", "r"), offers(listOf(gym, run), counted).map { it.goal.id })
        assertEquals(listOf("r", "g"), offers(listOf(run, gym), counted).map { it.goal.id })
    }
}
