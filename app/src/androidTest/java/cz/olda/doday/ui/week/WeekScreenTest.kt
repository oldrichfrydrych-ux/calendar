package cz.olda.doday.ui.week

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.inbox.Offer
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import androidx.compose.ui.unit.dp
import java.time.LocalTime

/**
 * The week as seven bands, and the one number Olda opens it for.
 *
 * A fixed Monday and a fixed clock, so "how many hours are free this week" is an arithmetic
 * question with one answer rather than whatever today happens to make it.
 */
@RunWith(AndroidJUnit4::class)
class WeekScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val monday = LocalDate.of(2026, 11, 30)
    private val now = LocalDateTime.of(monday.minusDays(3), LocalTime.of(9, 0))
    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private fun event(id: Long, day: LocalDate, hour: Int, hours: Int) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = "Událost $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(day, LocalTime.of(hour + hours, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun allDay(id: Long, day: LocalDate) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = "Narozeniny",
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun week(
        events: List<EventInstance> = emptyList(),
        at: LocalDateTime = now,
        window: FreeWindow = FreeWindow.Default,
        onOpenDay: (LocalDate) -> Unit = {},
        fontScale: Float = 1f,
        source: FakeEventSource = FakeEventSource(
            events = events,
            calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
        ),
        offers: List<Offer> = emptyList(),
        ghosts: List<Ghost> = emptyList(),
        contentPadding: PaddingValues = PaddingValues(0.dp),
    ) = rule.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
        DoDayTheme {
            WeekScreen(
                store = CalendarStore(source),
                choices = choices,
                today = at.toLocalDate(),
                now = at,
                selectedWeek = monday,
                onOpenDay = onOpenDay,
                window = window,
                contentPadding = contentPadding,
                offers = offers,
                ghosts = ghosts,
            )
        }
        }
    }

    @Test fun everyDayOfTheWeekHasABand() {
        week()

        (0L..6L).forEach { offset ->
            rule.onNodeWithTag("band-${monday.plusDays(offset)}").assertIsDisplayed()
        }
    }

    /** Seven empty days of sixteen hours, less the two this event takes. */
    @Test fun theHeaderCountsTheFreeHours() {
        week(listOf(event(1, monday, 16, 2)))

        rule.onNodeWithText("110 h volna", substring = true).assertIsDisplayed()
    }

    /** Seven days of eighteen, less the same two: the window is the whole of this number. */
    @Test fun aWiderWindowCountsMoreFreeHours() {
        week(listOf(event(1, monday, 16, 2)), window = freeWindowOf(5, 23))

        rule.onNodeWithText("124 h volna", substring = true).assertIsDisplayed()
    }

    @Test fun aPastWeekHasNoFreeHours() {
        week(at = LocalDateTime.of(monday.plusDays(21), LocalTime.of(9, 0)))

        rule.onNodeWithText("0 h volna", substring = true).assertIsDisplayed()
    }

    /**
     * The bands exist whatever happens; the blocks on them are the screen.
     *
     * The width is the assertion, not the node: an empty Box measured with a zero minimum takes
     * its content's size, which for a Box with no content is nothing at all. That shipped once,
     * and `assertExists` was happy with it — seven bands drawn empty on Olda's phone while
     * every test passed.
     */
    @Test fun anEventIsDrawnOnItsBand() {
        week(listOf(event(1, monday, 16, 2)))

        rule.onNodeWithTag("block-1", useUnmergedTree = true)
            .assertWidthIsAtLeast(8.dp)
            .assertHeightIsAtLeast(8.dp)
    }

    @Test fun tappingABandOpensThatDay() {
        var opened: LocalDate? = null
        week(onOpenDay = { opened = it })

        rule.onNodeWithTag("band-${monday.plusDays(2)}").performClick()

        assertEquals(monday.plusDays(2), opened)
    }

    /**
     * Seven bands are only readable if the same time is at the same place on all seven.
     *
     * The all-day marks used to sit beside the time track and push it right, so the one day
     * with a birthday on it drew its evening half an hour late — and most weeks have a birthday,
     * since Google Contacts writes them onto both of Olda's accounts.
     */
    @Test fun aMarkDoesNotShiftTheBand() {
        week(
            listOf(
                event(1, monday, 16, 2),
                event(2, monday.plusDays(1), 16, 2),
                allDay(3, monday),
            ),
        )

        val withMark = rule.onNodeWithTag("block-1", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().left
        val without = rule.onNodeWithTag("block-2", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().left

        assertEquals(without.value, withMark.value, 0.5f)
    }

    /** Olda's largest font: two lines of label in a fixed band were sliced through. */
    @Test fun theBandGrowsWithTheFont() {
        week(fontScale = 2f)

        rule.onNodeWithTag("band-$monday").assertHeightIsAtLeast(60.dp)
    }

    /**
     * The hours in the header answer to the same calendar as the blocks under them.
     *
     * The header loaded the week once and kept its own copy, so an event added elsewhere moved
     * a block and left the figure alone.
     */
    @Test fun theHeaderCountsAgainWhenTheCalendarChanges() {
        val source = FakeEventSource(
            events = emptyList(),
            calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
        )
        week(source = source)
        rule.onNodeWithText("112 h volna", substring = true).assertIsDisplayed()

        source.events = listOf(event(1, monday, 16, 2))
        runBlocking { source.emitChange() }
        rule.waitForIdle()

        rule.onNodeWithText("110 h volna", substring = true).assertIsDisplayed()
    }

    @Test fun swipingPagesToTheNextWeek() {
        week()

        rule.onNodeWithTag("screen-week").performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.onNodeWithTag("band-${monday.plusDays(7)}").assertIsDisplayed()
    }

    // --- "Najdi čas tento týden", under the bands ---

    private val gym = Goal("g", "Gym", 90, 2, GoalPeriod.WEEK)

    /** Thursday of the week on screen, at five. */
    private val thursday = LocalDateTime.of(monday.plusDays(3), LocalTime.of(17, 0))

    private fun offer() = Offer(gym, done = 1, at = thursday, orElse = null)

    private fun ghost() =
        Ghost(goalId = "g", title = "Gym", at = thursday, lengthMinutes = 90)

    /**
     * Under the bands and clear of the floating bar.
     *
     * `assertIsDisplayed` says nothing about what is drawn on top of a node, which is how Plán
     * kept the last hour of the day behind an opaque bar for a fortnight. Bounds, then.
     */
    @Test fun theSectionSitsUnderTheBandsAndAboveTheBar() {
        week(offers = listOf(offer()), contentPadding = PaddingValues(bottom = 96.dp))

        val lastBand = rule.onNodeWithTag("band-${monday.plusDays(6)}")
            .getUnclippedBoundsInRoot()
        val row = rule.onNodeWithTag("find-time-g").getUnclippedBoundsInRoot()
        val screen = rule.onNodeWithTag("screen-week").getUnclippedBoundsInRoot()

        assertTrue("the row starts below the last band", row.top > lastBand.bottom)
        assertTrue(
            "the row ends clear of the bar's 96 dp",
            row.bottom < screen.bottom - 96.dp,
        )
    }

    @Test fun aSuggestionIsDashedOnItsOwnDaysBand() {
        week(offers = listOf(offer()), ghosts = listOf(ghost()))

        val mark = rule.onNodeWithTag("band-ghost-g", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val band = rule.onNodeWithTag("band-${monday.plusDays(3)}")
            .getUnclippedBoundsInRoot()

        assertTrue("the mark sits on Thursday's band", mark.top >= band.top)
        assertTrue("the mark sits on Thursday's band", mark.bottom <= band.bottom)
    }

    /**
     * The section is about this week whichever week the bands are showing, so it stays — but
     * the marks go with the days they belong to, which is what makes the hint true.
     */
    @Test fun pagingAwayKeepsTheSectionAndTakesTheMarks() {
        week(offers = listOf(offer()), ghosts = listOf(ghost()))
        rule.onNodeWithTag("band-ghost-g", useUnmergedTree = true).assertIsDisplayed()

        // On a band, not on the screen: with a section under them the bands no longer reach
        // the middle of the screen, and a swipe started there is a swipe at the list.
        rule.onNodeWithTag("band-$monday").performTouchInput { swipeLeft() }
        rule.waitForIdle()

        rule.onNodeWithTag("find-time-g").assertIsDisplayed()
        // Not displayed rather than gone: the pager keeps the week either side composed, and
        // a node off the screen is still in the tree.
        rule.onNodeWithTag("band-ghost-g", useUnmergedTree = true).assertIsNotDisplayed()
    }

    @Test fun noGoalsBehindLeavesTheBandsAlone() {
        week()

        rule.onNodeWithTag("find-time").assertDoesNotExist()
        rule.onNodeWithTag("band-$monday").assertIsDisplayed()
    }
}
