package cz.olda.doday.ui.shell

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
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
 * What is on the screen while one tab replaces another.
 *
 * Olda, 30 November: leaving Agenda for Kalendář made the events overlap oddly. Two things
 * were wrong at once, and the frames of the change showed both. The screens cross-faded, and
 * neither painted a background, so Agenda's dates and Den's hour labels were drawn on top of
 * each other for the length of it. And the same hour was one shared element on both screens,
 * so Compose paired Agenda's capsule with Den's and both vanished until the change was over.
 *
 * Both tests hold the clock and look at the middle of the change, which is the only place
 * either fault was ever visible.
 */
@RunWith(AndroidJUnit4::class)
class TabTransitionTest {

    @get:Rule
    val rule = createComposeRule()

    private val granted = CalendarPermissionState(granted = true, request = {})
    private val today: LocalDate = LocalDate.now()
    private fun event(id: Long, title: String, from: Int, to: Int) = EventInstance(
        eventId = id,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(from, 0)),
        end = LocalDateTime.of(today, LocalTime.of(to, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private val store = CalendarStore(
        FakeEventSource(
            events = listOf(event(1, "Porada", 9, 10), event(2, "Oběd", 12, 13)),
            calendars = emptyList(),
        ),
    )
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private fun shell() = rule.setContent {
        val navigation = rememberNavController()
        DoDayTheme {
            DoDayApp(
                navController = navigation,
                permission = granted,
                store = store,
                choices = choices,
            )
        }
    }

    /** Far enough into the change for both screens to be on stage, nowhere near the end. */
    private fun midChange() {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(100)
    }

    /**
     * Kalendář does not appear over Agenda; it pushes it off the side, the way the pill in the
     * bar moves. Two screens in the same place at the same time is what made the words collide.
     */
    @Test fun agendaIsCarriedOffTheSideRatherThanFadedThrough() {
        shell()
        val row = rule.onNodeWithTag("event-1-$today")
        val before: DpRect = row.getBoundsInRoot()

        midChange()

        val during = row.getBoundsInRoot()
        val left = (before.left - during.left).value
        assertTrue(
            "Agenda should be on its way out to the left; its row moved ${left}dp",
            left > 100f,
        )
        rule.mainClock.autoAdvance = true
    }

    /**
     * The capsules stay painted the whole way across.
     *
     * The colour is read off the screen rather than worked out from the palette, so the test
     * says the same thing in either theme: whatever Agenda's capsule is painted with before
     * the change, there is still a good deal of it half way through.
     */
    @Test fun theEventsKeepTheirCapsulesThroughTheChange() {
        shell()
        val bounds = rule.onNodeWithTag("event-1-$today").getBoundsInRoot()
        val sample = with(rule.density) {
            // Three quarters across the row is inside the capsule, past the time column.
            (bounds.left + (bounds.right - bounds.left) * 0.75f).roundToPx() to
                (bounds.top + (bounds.bottom - bounds.top) / 2).roundToPx()
        }
        // One capture for both questions: a screen of this phone is fourteen megabytes of
        // bitmap, and a suite that takes more of them than it needs runs the process out.
        val screen = rule.onRoot().captureToImage().toPixelMap()
        val capsule = screen[sample.first, sample.second]
        val before = count(capsule, screen)
        assertTrue("no capsule to lose: only $before pixels of $capsule", before > 2_000)

        midChange()

        val during = count(capsule)
        assertTrue(
            "the capsules went missing mid-change: $during pixels left of $before",
            during > before / 4,
        )
        rule.mainClock.autoAdvance = true
    }

    /** How much of the screen is painted in [colour], sampled on a grid to keep it quick. */
    private fun count(
        colour: Color,
        pixels: PixelMap = rule.onRoot().captureToImage().toPixelMap(),
    ): Int {
        var found = 0
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                if (pixels[x, y] == colour) found++
                x += 4
            }
            y += 4
        }
        return found
    }
}
