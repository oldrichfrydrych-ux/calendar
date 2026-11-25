package cz.olda.doday.ui.permission

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Without calendar access there is nothing to show, so Do-day says so rather than drawing an
 * empty day that reads as a free one.
 *
 * The permission state is passed in rather than read from the device. Granting and revoking a
 * real permission mid-test needs another test library and, for revoking, restarts the process
 * the test is running in — both worse than injecting the one boolean the gate turns on.
 */
@RunWith(AndroidJUnit4::class)
class CalendarPermissionTest {

    @get:Rule
    val rule = createComposeRule()

    private fun shell(granted: Boolean, onRequest: () -> Unit = {}) = rule.setContent {
        DoDayTheme {
            DoDayApp(permission = CalendarPermissionState(granted = granted, request = onRequest))
        }
    }

    @Test fun withoutAccessTheScreenAsksForIt() {
        shell(granted = false)

        rule.onNodeWithTag("screen-permission").assertIsDisplayed()
        rule.onNodeWithTag("screen-${Destination.AGENDA.name}").assertDoesNotExist()
    }

    /** The bar stays, so the app still looks like itself while it waits. */
    @Test fun theBarIsStillThereWithoutAccess() {
        shell(granted = false)

        for (destination in Destination.entries) {
            rule.onNodeWithTag("tab-${destination.name}").assertIsDisplayed()
        }
    }

    @Test fun withAccessTheDayIsShown() {
        shell(granted = true)

        rule.onNodeWithTag("screen-${Destination.AGENDA.name}").assertIsDisplayed()
        rule.onNodeWithTag("screen-permission").assertDoesNotExist()
    }

    @Test fun theButtonAsksForAccess() {
        var asked = false
        shell(granted = false, onRequest = { asked = true })

        rule.onNodeWithTag("permission-button").performClick()

        assertTrue("the button did not ask for access", asked)
    }
}
