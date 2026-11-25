package cz.olda.doday.ui.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shell as a user meets it: which screen is up, which tab looks chosen, and that a switch
 * always finishes somewhere sensible.
 *
 * What these tests deliberately do not claim: that the transition is *visibly* a fade. Three
 * attempts at asserting that were tried and all three passed against a navigation host
 * configured with no transition at all — the host keeps the outgoing entry composed for several
 * frames regardless, so neither coexistence, nor frames elapsed, nor the pixels partway through
 * separate the two cases. The look of the transition is checked where it can be: by eye in a
 * release build, in Task 7. What is checked here is the part that can silently break — that a
 * switch ends on the right tab and leaves exactly one screen behind.
 *
 * Tabs are found by test tag rather than by their Czech labels, so renaming a label is not a
 * test failure; the labels are asserted once, where they are the thing being tested.
 */
@RunWith(AndroidJUnit4::class)
class AppShellTest {

    /** These tests are about the shell, not about access; the gate is held open. */
    private val granted = CalendarPermissionState(granted = true, request = {})

    /** These tests are about the shell, not events: a fake store keeps them off the provider. */
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    @get:Rule
    val rule = createComposeRule()

    /**
     * Hand the clock back before the rule tears the activity down.
     *
     * A test that pauses the clock and leaves it paused takes the frame clock down with it, so
     * the activity never finishes its exit and the *next* test's activity races it: the suite
     * started failing at random with "no compose hierarchies found", in whichever test happened
     * to follow one of the paused ones.
     */
    @After fun letTheClockRunAgain() {
        rule.mainClock.autoAdvance = true
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun shell() = rule.setContent { DoDayTheme { DoDayApp(permission = granted, store = emptyStore) } }

    private fun screen(destination: Destination) = rule.onNodeWithTag("screen-${destination.name}")

    private fun tab(destination: Destination) = rule.onNodeWithTag("tab-${destination.name}")

    @Test fun startsOnAgenda() {
        shell()

        screen(Destination.AGENDA).assertIsDisplayed()
        tab(Destination.AGENDA).assertIsSelected()
    }

    @Test fun eachTabShowsItsOwnScreen() {
        shell()

        for (destination in Destination.entries) {
            tab(destination).performClick()
            rule.waitForIdle()

            screen(destination).assertIsDisplayed()
            tab(destination).assertIsSelected()
        }
    }

    /**
     * Two taps faster than one transition. The second wins, and nothing of the first is left
     * over: no half-faded screen, and the pill does not end up on the tab that lost.
     */
    @Test fun aSecondTapDuringTheTransitionWins() {
        rule.mainClock.autoAdvance = false
        shell()
        rule.mainClock.advanceTimeByFrame()

        tab(Destination.CALENDAR).performClick()
        rule.mainClock.advanceTimeByFrame()
        tab(Destination.INBOX).performClick()
        rule.mainClock.advanceTimeBy(1_000)

        screen(Destination.INBOX).assertIsDisplayed()
        tab(Destination.INBOX).assertIsSelected()
        tab(Destination.CALENDAR).assertIsNotSelected()
        screen(Destination.AGENDA).assertDoesNotExist()
        screen(Destination.CALENDAR).assertDoesNotExist()
    }

    /**
     * A switch settles, and settles once. Both screens share the tree while it runs, which is
     * what makes a crossfade possible at all; a second later exactly one is left. A transition
     * that never ends, or an entry that is never disposed, fails here.
     */
    @Test fun aSwitchSettlesOnExactlyOneScreen() {
        rule.mainClock.autoAdvance = false
        shell()
        rule.mainClock.advanceTimeByFrame()

        tab(Destination.PLAN).performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()

        screen(Destination.AGENDA).assertExists()
        screen(Destination.PLAN).assertExists()

        rule.mainClock.advanceTimeBy(1_000)

        screen(Destination.PLAN).assertIsDisplayed()
        tab(Destination.PLAN).assertIsSelected()
        screen(Destination.AGENDA).assertDoesNotExist()
    }

    @Test fun theAddButtonIsReachable() {
        shell()

        rule.onNodeWithContentDescription(context.getString(R.string.add)).assertIsDisplayed()
    }

    @Test fun everyTabCarriesItsLabelForAccessibility() {
        shell()

        for (destination in Destination.entries) {
            rule.onNodeWithContentDescription(context.getString(destination.labelRes))
                .assertExists()
        }
    }
}
