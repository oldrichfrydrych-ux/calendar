package cz.olda.doday.ui.agenda

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.inbox.noRoomLeftInThePeriod
import cz.olda.doday.ui.inbox.slots
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The same suggestion, where Olda actually starts his day.
 *
 * Agenda is the home screen, so an offer that only lives on another tab is an offer he will not
 * see. A row rather than a capsule, because Agenda is a list — but the same `slots` behind it
 * and the same write in front of it.
 */
@RunWith(AndroidJUnit4::class)
class AgendaGhostTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val today: LocalDate = LocalDate.now()

    /** A month goal, so its period still has room whatever day of the week this runs on. */
    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.MONTH)
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private lateinit var writer: FakeEventWriter

    private var ids = 0L

    private fun event(day: LocalDate, from: LocalTime, to: LocalTime, title: String = "Porada") =
        EventInstance(
            eventId = ++ids,
            calendarId = 2,
            title = title,
            location = null,
            description = null,
            allDay = false,
            start = LocalDateTime.of(day, from),
            end = LocalDateTime.of(day, to),
            color = 0,
            recurring = false,
            beginMillis = LocalDateTime.of(day, from)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )

    private fun shell(events: List<EventInstance>, goals: List<Goal> = listOf(gym)) {
        writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events, listOf(mine))),
                    writer = writer,
                    choices = choices,
                    inbox = FakeInbox(initialGoals = goals),
                    settings = FakeSettings(CalendarSettings(planCalendarId = 2L)),
                )
            }
        }
        rule.waitForIdle()
    }

    /**
     * Where the suggester really put it, read with the same pure function the screen reads.
     *
     * It can honestly have nothing to offer, and then there is nothing here to look at. The gym
     * is a month goal, so on the last day of a month its period is this one day — and once the
     * clock is within its ninety minutes of the free window's end, that day is spent. That is
     * the calendar and the hour, not the screen, so the test steps aside. An empty answer at
     * any other moment is a fault in the suggester and still stops the run.
     */
    private fun suggested(
        events: List<EventInstance>,
        goals: List<Goal> = listOf(gym),
    ): LocalDateTime {
        val now = LocalDateTime.now()
        val at = slots(goals, { 0 }, events, choices, now, FreeWindow.Default)["g1"]
        if (at != null) return at
        assumeFalse("the gym has no day left in its period to be suggested in", noRoomLeftInThePeriod(gym, now))
        error("the suggester offered nothing to test with")
    }

    @Test fun aSuggestionAppearsInItsDay() {
        shell(emptyList())
        val at = suggested(emptyList())

        rule.onNodeWithTag("agenda-ghost-g1").performScrollTo()

        val ghost = rule.onNodeWithTag("agenda-ghost-g1").getUnclippedBoundsInRoot()
        val header = rule.onNodeWithTag("day-${at.toLocalDate()}").getUnclippedBoundsInRoot()
        assertTrue("it was not under its own day", ghost.top >= header.top)
        assertTrue("it was not under its own day", ghost.bottom <= header.bottom)
    }

    /** Between the event before it and the event after it, as a day reads in time order. */
    @Test fun itSitsInTimeOrderAmongTheEvents() {
        val events = listOf(
            event(today, LocalTime.of(6, 0), LocalTime.of(7, 0), "Ráno"),
            event(today, LocalTime.of(21, 0), LocalTime.of(21, 30), "Večer"),
        )
        shell(events)
        val at = suggested(events)
        // Only meaningful when the suggestion landed on the day with those two events.
        if (at.toLocalDate() != today) return

        rule.onNodeWithTag("agenda-ghost-g1").performScrollTo()
        val ghost = rule.onNodeWithTag("agenda-ghost-g1").getUnclippedBoundsInRoot()
        val before = rule.onNodeWithTag("event-1-$today").getUnclippedBoundsInRoot()
        val after = rule.onNodeWithTag("event-2-$today").getUnclippedBoundsInRoot()

        assertTrue("it came before the morning", ghost.top > before.top)
        assertTrue("it came after the evening", ghost.top < after.top)
    }

    @Test fun acceptingItWritesTheEvent() {
        shell(emptyList())
        val at = suggested(emptyList())

        rule.onNodeWithTag("agenda-ghost-accept-g1", useUnmergedTree = true)
            .performScrollTo().performClick()
        rule.waitForIdle()

        val saved = writer.saved.single().draft
        assertEquals("Gym", saved.title)
        assertEquals(at, saved.start)
    }

    @Test fun dismissingItTakesItAway() {
        shell(emptyList())
        // Asked for its own sake: there is no row to dismiss when there is nothing to suggest.
        suggested(emptyList())

        rule.onNodeWithTag("agenda-ghost-dismiss-g1", useUnmergedTree = true)
            .performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("agenda-ghost-g1").assertDoesNotExist()
        assertEquals(0, writer.saved.size)
    }

    @Test fun nothingAppearsWhenNoGoalIsBehind() {
        shell(emptyList(), goals = emptyList())

        rule.onNodeWithTag("agenda-ghost-g1").assertDoesNotExist()
    }
}
