package cz.olda.doday.ui.inbox

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The suggestions as drawable things, for the app and for the home screen.
 *
 * `DoDayApp` built these inside a composable, which meant a widget could only have offered Olda
 * its own second opinion about Tuesday. This is that work lifted out whole: the same `slots`
 * underneath, so the two can never disagree about a time.
 *
 * Dismissals are deliberately not here. They live in the shell's memory and are written nowhere,
 * so a widget cannot know about them and must not pretend to.
 */
class GhostsForTest {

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

    private fun slotsFor(
        goals: List<Goal>,
        counted: (Goal) -> Int,
        instances: List<EventInstance> = emptyList(),
    ) = slots(
        goals = goals,
        counted = counted,
        instances = instances,
        choices = choices,
        from = now,
        window = window,
    )

    /** The same time `slots` chose, never a second opinion. */
    @Test fun aGoalWithASlotBecomesAGhostAtThatTime() {
        val found = ghosts(listOf(gym), counted = { 0 })

        assertEquals(1, found.size)
        assertEquals("g", found.first().goalId)
        assertEquals(slotsFor(listOf(gym), counted = { 0 })["g"], found.first().at)
    }

    @Test fun aGoalThatIsNotBehindIsNotAGhost() {
        assertEquals(emptyList<Ghost>(), ghosts(listOf(gym), counted = { 2 }))
    }

    /**
     * The ghosts come out in the order the goals went in, which is what the shell did before
     * this was lifted out of it — the Inbox decides its own order, and Plán and the ghosts read
     * this list as it stands.
     */
    @Test fun theGhostsKeepTheOrderTheGoalsCameIn() {
        val counted = { _: Goal -> 0 }

        assertEquals(listOf("g", "r"), ghosts(listOf(gym, run), counted).map { it.goalId })
        assertEquals(listOf("r", "g"), ghosts(listOf(run, gym), counted).map { it.goalId })
    }

    @Test fun aGhostCarriesTheGoalsOwnTitleAndLength() {
        val found = ghosts(listOf(run), counted = { 0 }).first()

        assertEquals("Běh", found.title)
        assertEquals(45, found.lengthMinutes)
    }

    @Test fun noGoalsMeansNoGhosts() {
        assertEquals(emptyList<Ghost>(), ghosts(emptyList(), counted = { 0 }))
    }

    /** A day packed solid leaves nowhere to put it, and a ghost with no time is not a ghost. */
    @Test fun aGoalWithNowhereToGoIsNotAGhost() {
        val packed = (6..21).map { event(today, LocalTime.of(it, 0), LocalTime.of(it + 1, 0)) }
        val week = (0..6).flatMap { d ->
            (6..21).map { event(today.plusDays(d.toLong()), LocalTime.of(it, 0), LocalTime.of(it + 1, 0)) }
        }

        assertEquals(emptyList<Ghost>(), ghosts(listOf(gym), counted = { 0 }, instances = packed + week))
    }
}
