package cz.olda.doday.ui.agenda

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The way from the calendar into the tasks.
 *
 * Agenda has no top bar, so the door is a second floating circle beside the settings one, and it
 * is **not drawn at all** when there is nothing behind it. A disabled button or a toast saying
 * "not installed" would be a control that teaches Olda to distrust the corner it sits in.
 */
@RunWith(AndroidJUnit4::class)
class TaskAppButtonTest {

    @get:Rule
    val rule = createComposeRule()

    private val today: LocalDate = LocalDate.of(2026, 12, 2)
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    private fun agenda(onOpenTasks: (() -> Unit)?) {
        rule.setContent {
            DoDayTheme {
                AgendaScreen(
                    store = emptyStore,
                    choices = null,
                    onOpenEvent = { _, _ -> },
                    today = today,
                    onOpenTasks = onOpenTasks,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test fun anOpenDoorIsACircleInTheCorner() {
        agenda(onOpenTasks = {})

        rule.onNodeWithTag("agenda-taskapp").assertIsDisplayed()
    }

    /** The settings circle keeps its place, so Olda's thumb does not have to learn a new one. */
    @Test fun theSettingsCircleIsStillThere() {
        agenda(onOpenTasks = {})

        rule.onNodeWithTag("agenda-settings").assertIsDisplayed()
    }

    /** A phone without the task app, which is every phone but Olda's. */
    @Test fun aShutDoorDrawsNoButton() {
        agenda(onOpenTasks = null)

        rule.onNodeWithTag("agenda-taskapp").assertDoesNotExist()
        rule.onNodeWithTag("agenda-settings").assertIsDisplayed()
    }

    @Test fun pressingItOpensTheTasks() {
        var opened = 0
        agenda(onOpenTasks = { opened++ })

        rule.onNodeWithTag("agenda-taskapp").performClick()

        assertEquals(1, opened)
    }
}
