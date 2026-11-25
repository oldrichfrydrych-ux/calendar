package cz.olda.doday.ui.shell

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Back from any tab returns to Agenda; back on Agenda leaves the app.
 *
 * This is one line of navigation options in DoDayApp and it is correct by inspection, which is
 * exactly why it is worth a test: a later phase that adds a nested graph, or an
 * `inclusive = true`, flips it silently, and the failure is a user pressing back twice to get
 * out of the app.
 */
@RunWith(AndroidJUnit4::class)
class BackBehaviourTest {

    /** These tests are about the shell, not about access; the gate is held open. */
    private val granted = CalendarPermissionState(granted = true, request = {})

    /** These tests are about the shell, not events: a fake store keeps them off the provider. */
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    @get:Rule
    val rule = createComposeRule()

    private lateinit var navigation: NavHostController

    private fun shell() = rule.setContent {
        navigation = rememberNavController()
        DoDayTheme { DoDayApp(navController = navigation, permission = granted, store = emptyStore) }
    }

    private fun route() = rule.runOnIdle { navigation.currentDestination?.route }

    @Test fun backFromAnyTabReturnsToAgenda() {
        shell()

        for (destination in Destination.entries - Destination.AGENDA) {
            rule.onNodeWithTag("tab-" + destination.name).performClick()
            rule.waitForIdle()
            assertEquals(destination.route, route())

            rule.runOnIdle { navigation.popBackStack() }
            rule.waitForIdle()

            assertEquals(
                "back from " + destination.name + " did not return to Agenda",
                Destination.AGENDA.route,
                route(),
            )
        }
    }

    /** Nothing left to pop is how the system knows to leave the app rather than go somewhere. */
    @Test fun backOnAgendaLeavesTheApp() {
        shell()

        assertEquals(Destination.AGENDA.route, route())
        assertFalse(
            "Agenda still had somewhere to go back to, so the app would not exit",
            rule.runOnIdle { navigation.popBackStack() },
        )
    }

    /** Two tabs deep is still one press out, because only Agenda is ever underneath. */
    @Test fun theBackStackNeverGrowsPastTwo() {
        shell()

        rule.onNodeWithTag("tab-" + Destination.CALENDAR.name).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab-" + Destination.PLAN.name).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab-" + Destination.INBOX.name).performClick()
        rule.waitForIdle()

        rule.runOnIdle { navigation.popBackStack() }
        rule.waitForIdle()

        assertEquals(Destination.AGENDA.route, route())
    }
}
