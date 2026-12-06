package cz.olda.doday.ui.agenda

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.unit.width
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The card over today: how much is on, how much is left, and the shape of the day.
 *
 * The mockup has had it since the start and the app never drew it — the Dnes widget on the home
 * screen was working the same numbers out and showing them, while the screen the widget is a
 * window onto said nothing.
 */
@RunWith(AndroidJUnit4::class)
class DaySummaryCardTest {

    @get:Rule
    val rule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 1)
    private val window = FreeWindow.Default
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(from: LocalTime, to: LocalTime) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(day, to),
        color = 0,
        recurring = false,
        beginMillis = ids,
    )

    private fun card(
        events: List<EventInstance>,
        now: LocalDateTime = LocalDateTime.of(day, LocalTime.of(9, 0)),
    ) = rule.setContent {
        DoDayTheme {
            DaySummaryCard(
                summary = daySummary(day, events, choices, now, window),
                colorOf = { CalendarColor.WORK },
            )
        }
    }

    @Test fun itSaysHowManyEventsAndHowMuchIsLeft() {
        card(listOf(event(LocalTime.of(10, 0), LocalTime.of(11, 0))))

        rule.onNodeWithTag("summary-events", useUnmergedTree = true)
            .assertTextContains("1 událost")
        // Nine in the morning to ten at night, less the hour booked.
        rule.onNodeWithTag("summary-free", useUnmergedTree = true)
            .assertTextContains("12 h volno")
    }

    /** Czech counts three ways, and the card is where a wrong one would be read every morning. */
    @Test fun itCountsInCzech() {
        card(List(3) { event(LocalTime.of(10 + it, 0), LocalTime.of(10 + it, 30)) })

        rule.onNodeWithTag("summary-events", useUnmergedTree = true)
            .assertTextContains("3 události")
    }

    @Test fun everyEventOfTheDayGetsABlockOnTheBar() {
        val morning = event(LocalTime.of(10, 0), LocalTime.of(11, 0))
        val afternoon = event(LocalTime.of(15, 0), LocalTime.of(16, 0))
        card(listOf(morning, afternoon))

        val first = rule.onNodeWithTag("summary-block-${morning.eventId}", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val second = rule.onNodeWithTag("summary-block-${afternoon.eventId}", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertTrue("the morning sits left of the afternoon", first.left < second.left)
    }

    @Test fun theNowTickSitsOnTheBar() {
        card(emptyList(), now = LocalDateTime.of(day, LocalTime.of(14, 0)))

        val tick = rule.onNodeWithTag("summary-now", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val bar = rule.onNodeWithTag("summary-bar", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertTrue("the tick is inside the bar", tick.left >= bar.left && tick.right <= bar.right)
        // Fourteen hundred is halfway through a six-to-ten window; allow a block's rounding.
        assertTrue("the tick is about halfway", tick.left > bar.left + bar.width * 0.4f)
        assertTrue("the tick is about halfway", tick.right < bar.left + bar.width * 0.6f)
    }

    /** Outside his window there is nothing to tick, and a tick pinned to an end would lie. */
    @Test fun thereIsNoTickOutsideTheWindow() {
        card(emptyList(), now = LocalDateTime.of(day, LocalTime.of(23, 30)))

        rule.onNodeWithTag("summary-now", useUnmergedTree = true).assertDoesNotExist()
    }

    /** A quiet day still gets its card: "0 událostí" and the free hours are the answer. */
    @Test fun aQuietDayStillGetsTheCard() {
        card(emptyList())

        rule.onNodeWithTag("summary-card").assertIsDisplayed()
        rule.onNodeWithTag("summary-events", useUnmergedTree = true)
            .assertTextContains("0 událostí")
    }
}
