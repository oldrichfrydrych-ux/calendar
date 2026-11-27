package cz.olda.doday.ui.month

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Měsíc to Den and back, through the shell.
 *
 * Through the shell because that is where the level lives: a cell tapped twice is a level
 * change, and back inside Kalendář has to unwind that change rather than leave the tab — the
 * invariant `BackBehaviourTest` guards from the other side.
 */
@RunWith(AndroidJUnit4::class)
class MonthZoomTest {

    @get:Rule
    val rule = createComposeRule()

    private lateinit var navigation: NavHostController

    private val granted = CalendarPermissionState(granted = true, request = {})
    private val today = LocalDate.now()
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))
    private val store = CalendarStore(
        FakeEventSource(
            events = listOf(
                EventInstance(
                    eventId = 1,
                    calendarId = 2,
                    title = "Porada",
                    location = null,
                    description = null,
                    allDay = false,
                    start = LocalDateTime.of(today, LocalTime.of(16, 0)),
                    end = LocalDateTime.of(today, LocalTime.of(18, 0)),
                    color = 0,
                    recurring = false,
                    beginMillis = 1,
                ),
            ),
            calendars = emptyList(),
        ),
    )

    private fun openMonth() {
        rule.setContent {
            navigation = rememberNavController()
            DoDayTheme {
                DoDayApp(
                    navController = navigation,
                    permission = granted,
                    store = store,
                    choices = choices,
                )
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("level-MESIC").performClick()
        rule.waitForIdle()
    }

    private fun tapToday() {
        rule.onNodeWithTag("cell-$today").performClick()
        rule.waitForIdle()
    }

    /** The system's own back, so the test exercises the handler rather than the navigator. */
    private fun pressBack() {
        val activity = rule.runOnIdle {
            ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .first() as ComponentActivity
        }
        rule.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test fun theSelectedDaysEventsAreListed() {
        openMonth()

        tapToday()

        rule.onNodeWithTag("event-1-$today").assertIsDisplayed()
        rule.onNodeWithTag("icon-MEETING", useUnmergedTree = true).assertExists()
    }

    @Test fun tappingTheSelectedDayAgainOpensDen() {
        openMonth()

        tapToday()
        tapToday()

        rule.onNodeWithTag("screen-CALENDAR").assertIsDisplayed()
    }

    @Test fun backFromDenReturnsToMesic() {
        openMonth()
        tapToday()
        tapToday()

        pressBack()

        rule.onNodeWithTag("screen-month").assertIsDisplayed()
    }

    /**
     * A zoom lands on Den's header — the thing the cell grows into.
     *
     * The header tucks away with the week strip when Olda scrolls, and that state belongs to the
     * shell, so it outlived the level change: after scrolling anything at all, zooming into a
     * day arrived at a Den with no header, and the cell had nothing to grow into.
     */
    @Test fun aZoomArrivesOnTheDaysHeader() {
        rule.setContent {
            navigation = rememberNavController()
            DoDayTheme {
                DoDayApp(
                    navController = navigation,
                    permission = granted,
                    store = store,
                    choices = choices,
                )
            }
        }
        rule.onNodeWithTag("screen-AGENDA").performTouchInput { swipeUp() }
        rule.waitForIdle()

        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("level-MESIC").performClick()
        rule.waitForIdle()
        tapToday()
        tapToday()

        rule.onNodeWithText(DayFormats.dayTitle(today)).assertIsDisplayed()
    }

    /** Unwinding the zoom is one press; the next one still leaves the tab, as Phase 1 pinned. */
    @Test fun backTwiceLeavesForAgenda() {
        openMonth()
        tapToday()
        tapToday()

        pressBack()
        pressBack()

        rule.onNodeWithTag("screen-AGENDA").assertIsDisplayed()
    }
}
