package cz.olda.doday.ui.calendar

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kalendář's three levels, and that reaching them changes nothing about leaving the tab.
 *
 * They are states of one navigation destination, not three of their own, which is what keeps
 * Phase 1's back behaviour — `BackBehaviourTest` — true.
 */
@RunWith(AndroidJUnit4::class)
class LevelSwitchTest {

    @get:Rule
    val rule = createComposeRule()

    private lateinit var navigation: NavHostController

    private val granted = CalendarPermissionState(granted = true, request = {})
    private val today = java.time.LocalDate.now()
    private val store = CalendarStore(
        FakeEventSource(
            events = listOf(
                cz.olda.doday.data.EventInstance(
                    eventId = 1,
                    calendarId = 2,
                    title = "Porada",
                    location = null,
                    description = null,
                    allDay = false,
                    start = java.time.LocalDateTime.of(today, java.time.LocalTime.of(16, 0)),
                    end = java.time.LocalDateTime.of(today, java.time.LocalTime.of(18, 0)),
                    color = 0,
                    recurring = false,
                    beginMillis = 1,
                ),
            ),
            calendars = emptyList(),
        ),
    )
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private fun shell() = rule.setContent {
        navigation = rememberNavController()
        DoDayTheme {
            DoDayApp(navController = navigation, permission = granted, store = store, choices = choices)
        }
    }

    private fun openCalendar() {
        shell()
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
    }

    /** Through the shell, as Olda meets it: his Týden came up with empty bands. */
    @Test fun theWeekShowsItsEventsThroughTheShell() {
        openCalendar()

        rule.onNodeWithTag("level-TYDEN").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("block-1", useUnmergedTree = true).assertExists()
    }

    @Test fun theSwitchChangesTheLevel() {
        openCalendar()

        rule.onNodeWithTag("level-MESIC").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("screen-month").assertIsDisplayed()

        rule.onNodeWithTag("level-TYDEN").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("screen-week").assertIsDisplayed()

        rule.onNodeWithTag("level-DEN").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("screen-CALENDAR").assertIsDisplayed()
    }

    /** `docs/design.md`: "Kalendář remembers the last of Day, Week or Month." */
    @Test fun theLevelIsRememberedAcrossTabs() {
        openCalendar()
        rule.onNodeWithTag("level-MESIC").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("tab-AGENDA").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-month").assertIsDisplayed()
    }

    /** Nothing to unwind inside the tab, so back leaves it, as Phase 1 requires. */
    @Test fun backAtTheTopLevelStillLeavesForAgenda() {
        openCalendar()
        rule.onNodeWithTag("level-MESIC").performClick()
        rule.waitForIdle()

        rule.runOnIdle { navigation.popBackStack() }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-AGENDA").assertIsDisplayed()
    }
}
