package cz.olda.doday.ui.plan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Plán as Olda reads it before a finger touches anything.
 *
 * The day's free hours on the left and the things waiting for one on the right — the screen that
 * answers "where would this go" before anything moves. Everything here comes off the same events
 * and the same free-time rules the rest of the app reads, which is why the tests put events in a
 * store rather than feeding the screen a shape.
 */
@RunWith(AndroidJUnit4::class)
class PlanScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val today: LocalDate = LocalDate.now()
    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

    private var ids = 0L

    private fun event(
        day: LocalDate,
        from: LocalTime,
        to: LocalTime,
        title: String = "Porada",
        id: Long = ++ids,
    ) = EventInstance(
        eventId = id,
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

    private fun shell(
        events: List<EventInstance> = emptyList(),
        goals: List<Goal> = listOf(gym),
        items: List<InboxItem> = emptyList(),
    ) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events, listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(items, goals),
                )
            }
        }
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()
    }

    private fun forward() {
        rule.onNodeWithTag("plan-forward").performClick()
        rule.waitForIdle()
    }

    private fun back() {
        rule.onNodeWithTag("plan-back").performClick()
        rule.waitForIdle()
    }

    @Test fun theDayShowsItsEvents() {
        shell(listOf(event(today, LocalTime.of(10, 0), LocalTime.of(11, 30), id = 1)))

        rule.onNodeWithTag("plan-capsule-1").assertExists()
    }

    @Test fun aFreeStretchSaysHowLongItIs() {
        shell()

        forward()

        // A whole empty day inside the default window: sixteen hours of it.
        rule.onNodeWithTag("plan-gap-360")
            .assertTextContains("16", substring = true)
    }

    /** Olda's call: the window is drawn whole, so the day he can see is the day he can plan. */
    @Test fun theWholeWindowIsOnScreenWithoutScrolling() {
        shell()
        // Tomorrow, not today: today's stretches start at the clock, and run late enough in the
        // evening there are none — a day with nothing free draws no timeline and so no hours.
        forward()

        rule.onNodeWithTag("plan-hour-6", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("plan-hour-21", useUnmergedTree = true).assertIsDisplayed()
    }

    /**
     * And "on screen" has to mean where he can see it and drop on it.
     *
     * The bar is opaque and floats over the tab, so a timeline measured down to the screen's own
     * bottom puts its last hour behind the bar: drawn, measured, droppable as far as the code is
     * concerned, and invisible. Plán asked for forty dp less clearance than the bar takes, which
     * is exactly the quiet failure `planHourHeight` was written to stop — and which the
     * assertion above cannot catch, since a node behind the bar is still "displayed".
     */
    @Test fun theWindowEndsAboveTheBarAndNotBehindIt() {
        shell()
        forward()

        val bar = rule.onNodeWithTag("bottom-bar").getUnclippedBoundsInRoot()
        val timeline = rule.onNodeWithTag("plan-timeline", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertTrue(
            "the timeline ends at ${timeline.bottom}, under a bar that starts at ${bar.top}",
            timeline.bottom <= bar.top,
        )
    }

    @Test fun theArrowsWalkTheDay() {
        shell()

        forward()
        rule.onNodeWithTag("plan-day").assertTextContains(
            today.plusDays(1).dayOfMonth.toString(),
            substring = true,
        )

        back()
        rule.onNodeWithTag("plan-day")
            .assertTextContains(today.dayOfMonth.toString(), substring = true)
    }

    /** A day that is over has no time left in it, and the screen says so instead of looking broken. */
    @Test fun aDayThatIsOverOffersNothingAndSaysSo() {
        shell()

        back()

        rule.onNodeWithTag("plan-gap-360", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.plan_nothing_free)).assertIsDisplayed()
    }

    @Test fun theStripHoldsGoalsAndItems() {
        shell(items = listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)))

        val goal = rule.onNodeWithTag("plan-chip-g1").getUnclippedBoundsInRoot()
        val item = rule.onNodeWithTag("plan-chip-a").getUnclippedBoundsInRoot()

        assertTrue("the item came before the goal", goal.top < item.top)
    }

    @Test fun aMetGoalIsNotInTheStrip() {
        val week = weekOfToday()
        shell(
            listOf(
                event(week, LocalTime.of(6, 0), LocalTime.of(7, 30), "Gym", id = 1),
                event(week.plusDays(1), LocalTime.of(6, 0), LocalTime.of(7, 30), "Gym", id = 2),
            ),
        )

        rule.onNodeWithTag("plan-chip-g1").assertDoesNotExist()
    }

    @Test fun anEmptyStripSaysSo() {
        shell(goals = emptyList())

        rule.onNodeWithText(context.getString(R.string.plan_nothing_waiting)).assertIsDisplayed()
    }

    /**
     * Walk into next week and the chip must show next week's count.
     *
     * Counting against today would leave it saying the same thing after he had planned it, which
     * invites planning the same goal twice.
     */
    @Test fun theStripCountsAgainstTheDayOnScreen() {
        val week = weekOfToday()
        shell(listOf(event(week, LocalTime.of(6, 0), LocalTime.of(7, 30), "Gym", id = 1)))

        rule.onNodeWithTag("plan-chip-g1")
            .assertTextContains("1", substring = true)

        repeat(8) { forward() }

        rule.onNodeWithTag("plan-chip-g1")
            .assertTextContains("0", substring = true)
    }

    /**
     * The arrow has to reach into next month.
     *
     * It was clamped to the loaded window, which ends with this month — so on the last days of
     * November there was nowhere left to walk, and the arrow did nothing without saying why.
     * The last week of a month is exactly when a week needs planning.
     */
    @Test fun theArrowsReachIntoNextMonth() {
        shell()
        val wanted = today.plusDays(12)

        repeat(12) {
            rule.onNodeWithTag("plan-forward").performClick()
            rule.waitForIdle()
        }

        rule.onNodeWithTag("plan-day")
            .assertTextContains(wanted.dayOfMonth.toString(), substring = true)
    }

    /**
     * An event wholly outside his window is not drawn at all.
     *
     * Clamped to the window's edge it became a stub capsule sitting on top of free time the
     * same screen was offering — something booked drawn over something free.
     */
    @Test fun anEventOutsideTheWindowIsNotDrawn() {
        shell(listOf(event(today, LocalTime.of(4, 0), LocalTime.of(5, 0), id = 1)))

        rule.onNodeWithTag("plan-capsule-1").assertDoesNotExist()
    }

    @Test fun anEventRunningPastTheWindowIsClippedToIt() {
        shell(listOf(event(today, LocalTime.of(5, 0), LocalTime.of(23, 0), id = 1)))

        val grid = rule.onNodeWithTag("plan-timeline").getUnclippedBoundsInRoot()
        val capsule = rule.onNodeWithTag("plan-capsule-1").getUnclippedBoundsInRoot()

        assertTrue("it started above the window", capsule.top >= grid.top)
        assertTrue("it ran past the window", capsule.bottom <= grid.bottom)
    }

    /** The Monday of the week the app is showing, so a Gym event lands in the counted period. */
    private fun weekOfToday(): LocalDate = today.minusDays((today.dayOfWeek.value - 1).toLong())
}
