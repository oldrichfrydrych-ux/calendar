package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.InboxAvailability
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the Inbox says when it cannot reach the task app.
 *
 * The four states were written and tested at the data layer; this is the half that Olda sees,
 * and the half that was missing — an Inbox that says nothing while it cannot save anything is
 * an Inbox he will read as broken. One sentence per screen, in the section whose "+ Nový cíl"
 * it replaces, because that is the button that would otherwise do nothing.
 */
@RunWith(AndroidJUnit4::class)
class InboxStatesTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private fun shell(reach: InboxAvailability, items: List<InboxItem> = emptyList()) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(items, emptyList(), reach),
                )
            }
        }
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
    }

    /** No task app at all. Nothing can be typed, so nothing offers to. */
    @Test fun withNoTaskAppItSaysSoAndOffersNoNewGoal() {
        shell(InboxAvailability.NOT_INSTALLED)

        rule.onNodeWithText(context.getString(R.string.inbox_no_task_app)).assertIsDisplayed()
        rule.onNodeWithTag("inbox-new-goal").assertDoesNotExist()
    }

    /** Both apps there, different signing keys: a different sentence and the same silence. */
    @Test fun aRefusedPermissionSaysThatInstead() {
        shell(InboxAvailability.NOT_PERMITTED)

        rule.onNodeWithText(context.getString(R.string.inbox_no_permission)).assertIsDisplayed()
        rule.onNodeWithTag("inbox-new-goal").assertDoesNotExist()
    }

    /** A task app that keeps tasks but not goals: Někdy still works, Pravidelně says why not. */
    @Test fun aTaskAppWithoutGoalsStillShowsWhatHeCaptured() {
        shell(InboxAvailability.NO_GOALS_YET, items = listOf(InboxItem("i1", "Lékárna", 30)))

        rule.onNodeWithText(context.getString(R.string.inbox_goals_too_old)).assertIsDisplayed()
        rule.onNodeWithTag("inbox-i1").assertExists()
        rule.onNodeWithTag("inbox-new-goal").assertDoesNotExist()
    }

    /** Everything reachable: the button is back and no apology is on the screen. */
    @Test fun aReadyInboxOffersANewGoalAndExplainsNothing() {
        shell(InboxAvailability.READY)

        rule.onNodeWithTag("inbox-new-goal").assertExists()
        rule.onNodeWithText(context.getString(R.string.inbox_no_task_app)).assertDoesNotExist()
    }
}
