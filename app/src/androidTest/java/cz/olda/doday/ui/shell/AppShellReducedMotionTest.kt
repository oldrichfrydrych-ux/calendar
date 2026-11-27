package cz.olda.doday.ui.shell

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shell with Android's "Remove animations" on.
 *
 * Compose reads that setting as a motion duration scale of zero and ends every animation on the
 * next frame. The risk is not that the app looks dull; it is that something waits for an
 * animation that now never runs, and the tab never changes. This drives the whole bar at
 * scale zero to prove nothing is waiting.
 */
@RunWith(AndroidJUnit4::class)
class AppShellReducedMotionTest {

    private val animationsRemoved = object : MotionDurationScale {
        override val scaleFactor: Float = 0f
    }

    /** These tests are about the shell, not about access; the gate is held open. */
    private val granted = CalendarPermissionState(granted = true, request = {})

    /** These tests are about the shell, not events: a fake store keeps them off the provider. */
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    @get:Rule
    val rule = createComposeRule(effectContext = animationsRemoved)

    /**
     * The icons say which tab is live even when nothing is allowed to move.
     *
     * The fill morph is an animation, so with the setting on it has to land on its end state on
     * the next frame rather than sitting half way or not starting: selection is the one thing
     * in the bar that must never depend on motion.
     */
    @Test fun selectionStillReadsWithAnimationsRemoved() {
        rule.setContent { DoDayTheme { DoDayApp(permission = granted, store = emptyStore) } }

        for (destination in Destination.entries) {
            rule.onNodeWithTag("tab-${destination.name}").performClick()
            rule.waitForIdle()

            rule.onNodeWithTag("icon-${destination.name}-filled", useUnmergedTree = true)
                .assertExists()
            rule.onNodeWithTag("icon-${destination.name}-outlined", useUnmergedTree = true)
                .assertDoesNotExist()
        }
    }

    @Test fun everyTabStillSwitchesWithAnimationsRemoved() {
        rule.setContent { DoDayTheme { DoDayApp(permission = granted, store = emptyStore) } }

        for (destination in Destination.entries) {
            rule.onNodeWithTag("tab-${destination.name}").performClick()
            rule.waitForIdle()

            rule.onNodeWithTag("screen-${destination.name}").assertIsDisplayed()
            rule.onNodeWithTag("tab-${destination.name}").assertIsSelected()
        }
    }
}
