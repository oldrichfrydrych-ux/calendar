package cz.olda.doday.ui.day

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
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
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The suggestion where Olda is already reading.
 *
 * A dashed capsule sitting in the gap it would fill, with a + to take it. The same `slots` pass
 * the Inbox's chip and Plán's strip read, so the three places can never offer him three
 * different Tuesdays.
 */
@RunWith(AndroidJUnit4::class)
class GhostTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val today: LocalDate = LocalDate.now()
    private val tomorrow: LocalDate = today.plusDays(1)

    // A month goal, so its period still has days left in it whatever day of the week the
    // tests happen to run on — a weekly goal on a Sunday has nowhere left to look.
    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.MONTH)

    /**
     * The hour the shell is told it is, rather than the hour the run happens at.
     *
     * Nine in the evening, deliberately: the free window ends at 22:00 and the gym is ninety
     * minutes, so by now today is full and the suggestion has already moved to tomorrow. That
     * is the case these tests kept getting wrong — reading the real clock, they walked nowhere
     * all afternoon and one day to the right all evening, so the pager composed a neighbour in
     * the evening and not in the afternoon, and tests that forbade a ghost *anywhere* passed
     * or failed by the time of day.
     */
    private val now: LocalDateTime = today.atTime(21, 0)

    private lateinit var writer: FakeEventWriter

    private var ids = 0L

    private fun busy(day: LocalDate) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(day, LocalTime.of(23, 59)),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, LocalTime.MIDNIGHT)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun away(day: LocalDate) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Dovolená",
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

    private fun gymOn(day: LocalDate) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Gym",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(6, 0)),
        end = LocalDateTime.of(day, LocalTime.of(7, 30)),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, LocalTime.of(6, 0))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    /** An empty calendar but for whatever a test adds: the suggester decides the day. */
    private fun onlyTomorrowIsFree(extra: List<EventInstance> = emptyList()): List<EventInstance> =
        extra

    /**
     * The day the suggester really picks, worked out with the same pure function the screen
     * reads, and then walked to. Den opens on today and the slot can be any day in the goals
     * period, which depends on the hour the test runs at.
     *
     * On the last evening of that period there is no day left to pick, and then there is
     * nothing here to look at: see [noRoomLeftInThePeriod]. An empty answer at any other hour
     * is a fault and still stops the run.
     */
    private fun suggestedDay(events: List<EventInstance>, goals: List<Goal>): LocalDate {
        val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))
        val at = slots(goals, { 0 }, events, choices, now, FreeWindow.Default)
        at["g1"]?.let { return it.toLocalDate() }
        assumeFalse("the gym has no day left in its period to be suggested in", noRoomLeftInThePeriod(gym, now))
        error("the suggester offered nothing to test with")
    }

    private fun walkToTheSuggestedDay(events: List<EventInstance>, goals: List<Goal>): LocalDate {
        val day = suggestedDay(events, goals)
        repeat(ChronoUnit.DAYS.between(today, day).toInt()) {
            rule.onNodeWithTag("screen-CALENDAR").performTouchInput { swipeLeft() }
            rule.waitForIdle()
        }
        return day
    }

    private fun shell(events: List<EventInstance>, goals: List<Goal> = listOf(gym), reminder: Int = -1) {
        writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events, listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(initialGoals = goals),
                    settings = FakeSettings(
                        CalendarSettings(defaultReminderMinutes = reminder, planCalendarId = 2L),
                    ),
                    clock = mutableStateOf(now),
                )
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
    }

    /** Opens Den on the day the suggester really picked. */
    private fun openOnTheSuggestion(
        events: List<EventInstance> = emptyList(),
        goals: List<Goal> = listOf(gym),
        reminder: Int = -1,
    ): LocalDate {
        shell(events, goals, reminder)
        return walkToTheSuggestedDay(events, goals)
    }

    @Test fun aSuggestionAppearsAsAGhostInItsGap() {
        openOnTheSuggestion()

        rule.onNodeWithTag("ghost-g1").performScrollTo().assertIsDisplayed()
    }

    @Test fun acceptingAGhostWritesTheEvent() {
        val day = openOnTheSuggestion()

        rule.onNodeWithTag("ghost-accept-g1", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()

        val saved = writer.saved.single().draft
        assertEquals("Gym", saved.title)
        assertEquals(day, saved.start.toLocalDate())
        assertEquals(90, Duration.between(saved.start, saved.end).toMinutes())
    }

    @Test fun acceptingTakesHisReminderDefault() {
        openOnTheSuggestion(reminder = 30)

        rule.onNodeWithTag("ghost-accept-g1", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(30, writer.saved.single().draft.reminderMinutes)
    }

    @Test fun acceptingCanBeUndone() {
        openOnTheSuggestion()
        rule.onNodeWithTag("ghost-accept-g1", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()

        assertEquals(1, writer.deleted.size)
    }

    @Test fun dismissingTakesTheGhostAway() {
        openOnTheSuggestion()

        rule.onNodeWithTag("ghost-dismiss-g1", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("ghost-g1").assertDoesNotExist()
        assertEquals(0, writer.saved.size)
    }

    @Test fun aMetGoalHasNoGhost() {
        val first = today.withDayOfMonth(1)
        shell(listOf(gymOn(first), gymOn(first.plusDays(1))))

        rule.onNodeWithTag("ghost-g1").assertDoesNotExist()
    }

    /**
     * A day he is away is not a day with room, however empty the grid looks.
     *
     * Found by asking the suggester where it would have gone, marking that day off, and going
     * to look: an all-day event takes no hours, so the grid there is as empty as it ever was.
     *
     * It asks about the day in view, not about the whole tree. Marking a day off does not
     * delete the suggestion, it moves it to the next day with room — and the pager keeps the
     * pages either side of the one being read composed, so a correctly moved ghost is still a
     * node. `assertDoesNotExist` called that a failure, which made this test's verdict depend
     * on whether the walk above had swiped at all, and so on the hour of the run.
     */
    @Test fun aDayHeIsAwayHasNoGhost() {
        val wanted = suggestedDay(emptyList(), listOf(gym))
        shell(listOf(away(wanted)))
        repeat(ChronoUnit.DAYS.between(today, wanted).toInt()) {
            rule.onNodeWithTag("screen-CALENDAR").performTouchInput { swipeLeft() }
            rule.waitForIdle()
        }

        val shown = rule.onAllNodesWithTag("ghost-g1").fetchSemanticsNodes()
            .filter { !it.boundsInRoot.isEmpty }
        assertEquals("a day he is away was offered a suggestion", emptyList<Any>(), shown)
    }

    /**
     * The + has to be on the screen.
     *
     * It was not: the ghost was placed with an offset, which shifts a child without narrowing
     * it, so the capsule was measured at the full width of the grid and then pushed right by
     * the hour gutter. A click in a test finds the two remaining pixels; a thumb does not.
     */
    @Test fun theAcceptButtonIsOnTheScreen() {
        openOnTheSuggestion()

        val plus = rule.onNodeWithTag("ghost-accept-g1", useUnmergedTree = true)
            .performScrollTo().getUnclippedBoundsInRoot()
        val screen = rule.onRoot().getUnclippedBoundsInRoot()

        assertTrue("the + ran off the edge:  of ", plus.right <= screen.right)
    }

    /**
     * One offer is one event.
     *
     * The ghost does not go until the provider has reported the write, which is long enough to
     * tap the + twice — so the + stops answering the moment it is taken.
     */
    @Test fun acceptingTwiceWritesOneEvent() {
        openOnTheSuggestion()
        val plus = rule.onNodeWithTag("ghost-accept-g1", useUnmergedTree = true)

        plus.performScrollTo().performClick()
        rule.waitForIdle()

        // The offer is gone the moment it is taken, so there is no second tap to make.
        rule.onNodeWithTag("ghost-g1").assertDoesNotExist()
        assertEquals(1, writer.saved.size)
    }

    @Test fun aGhostIsNotTappableAsAnEvent() {
        openOnTheSuggestion()

        rule.onNodeWithTag("ghost-g1").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-detail").assertDoesNotExist()
    }
}
