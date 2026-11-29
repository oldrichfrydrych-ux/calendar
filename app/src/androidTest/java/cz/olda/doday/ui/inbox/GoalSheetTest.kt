package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Typing a goal, changing it, and taking it away.
 *
 * The sheet is reached from the *Pravidelně* section's own rows and not from the shell's + : the
 * + is the capture button on every tab, and `InboxTest` guards exactly that. A goal is a
 * different kind of thing from a captured line, so it gets its own way in.
 */
@RunWith(AndroidJUnit4::class)
class GoalSheetTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

    private fun shell(inbox: FakeInbox) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                )
            }
        }
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
    }

    private fun openEditOf(id: String) {
        rule.onNodeWithTag("goal-$id").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("goal-edit-$id").performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun pick(row: String, choice: String) {
        rule.onNodeWithTag(row).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(choice).performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test fun aNewGoalCanBeAdded() {
        val inbox = FakeInbox()
        shell(inbox)

        rule.onNodeWithTag("inbox-new-goal").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("goal-sheet-title").performTextInput("Gym")
        pick("goal-sheet-length", "goal-length-90")
        pick("goal-sheet-times", "goal-times-2")
        pick("goal-sheet-period", "goal-period-WEEK")
        rule.onNodeWithTag("goal-sheet-save").performScrollTo().performClick()
        rule.waitForIdle()

        val saved = runBlocking { inbox.goals.first() }.single()
        assertEquals("Gym", saved.title)
        assertEquals(90, saved.lengthMinutes)
        assertEquals(2, saved.timesPerPeriod)
        assertEquals(GoalPeriod.WEEK, saved.period)
        assertTrue("a goal with no id", saved.id.isNotBlank())
    }

    @Test fun aBlankTitleCannotBeSaved() {
        shell(FakeInbox())

        rule.onNodeWithTag("inbox-new-goal").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("goal-sheet-save").assertIsNotEnabled()
    }

    /** A ring is a division, so the smallest a goal can ask for is once. */
    @Test fun zeroTimesCannotBeSaved() {
        shell(FakeInbox())
        rule.onNodeWithTag("inbox-new-goal").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("goal-sheet-times").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("goal-times-1").assertExists()
        rule.onNodeWithTag("goal-times-0").assertDoesNotExist()
    }

    @Test fun anExistingGoalOpensFilledIn() {
        shell(FakeInbox(initialGoals = listOf(gym)))

        openEditOf("g1")

        rule.onNodeWithTag("goal-sheet").assertIsDisplayed()
        rule.onNodeWithTag("goal-sheet-title").assertTextContains("Gym", substring = true)
        rule.onNodeWithTag("goal-sheet-length").assertTextContains("90", substring = true)
        rule.onNodeWithTag("goal-sheet-times").assertTextContains("2", substring = true)
        rule.onNodeWithTag("goal-sheet-period")
            .assertTextContains(context.getString(R.string.goal_period_week), substring = true)
    }

    /** Changing a goal must not quietly make a second one. */
    @Test fun changingAGoalKeepsItsId() {
        val inbox = FakeInbox(initialGoals = listOf(gym))
        shell(inbox)
        openEditOf("g1")

        pick("goal-sheet-times", "goal-times-3")
        rule.onNodeWithTag("goal-sheet-save").performScrollTo().performClick()
        rule.waitForIdle()

        val saved = runBlocking { inbox.goals.first() }.single()
        assertEquals("g1", saved.id)
        assertEquals(3, saved.timesPerPeriod)
        assertEquals("Gym", saved.title)
    }

    @Test fun aGoalCanBeDeleted() {
        val inbox = FakeInbox(initialGoals = listOf(gym))
        shell(inbox)

        rule.onNodeWithTag("goal-g1").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("goal-delete-g1").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(emptyList<Goal>(), runBlocking { inbox.goals.first() })
    }
}
