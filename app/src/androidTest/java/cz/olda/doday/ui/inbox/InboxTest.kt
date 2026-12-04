package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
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
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A line with no calendar, and where it goes.
 *
 * Olda's own decision, and the reason the Inbox exists at all this early: the calendar field
 * starts empty every time, so choosing one is the deliberate act that turns something captured
 * into a commitment. What is captured has to land somewhere he can see, or the capture box is
 * a hole.
 */
@RunWith(AndroidJUnit4::class)
class InboxTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private fun shell(inbox: FakeInbox = FakeInbox(), writer: FakeEventWriter = FakeEventWriter()) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                )
            }
        }
    }

    private fun capture(line: String) {
        rule.onNodeWithContentDescription(context.getString(R.string.add)).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("editor-line").performTextInput(line)
        rule.onNodeWithTag("editor-line").performImeAction()
        rule.waitForIdle()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test fun aLineWithNoCalendarBecomesAnInboxItem() {
        val inbox = FakeInbox()
        val writer = FakeEventWriter()
        shell(inbox, writer)

        capture("zubař 3.12. v 9")

        assertEquals("it wrote an event instead", 0, writer.saved.size)
        val item = runBlocking { inbox.items.first() }.single()
        assertEquals("zubař", item.title)
        // No length: the line said a day and a time and nothing about how long. This asserted 60
        // until 4 December, which was the quick-add parser's assumed hour arriving as if Olda had
        // typed it — and then showing on the row as "1 h 0 min", a number he would have to
        // correct. Plán assumes the hour back where a row needs a height.
        assertEquals(0, item.lengthMinutes)
        assertEquals(3, item.wishedFor?.dayOfMonth)
    }

    @Test fun theInboxListsWhatWasCaptured() {
        shell(FakeInbox(listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60))))

        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("inbox-a").assertIsDisplayed().assertTextContains("Zubař", substring = true)
    }

    @Test fun anEmptyInboxSaysSo() {
        shell()

        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()

        rule.onNodeWithText(context.getString(R.string.inbox_empty)).assertIsDisplayed()
    }

    /** Tapping one opens the sheet with it in, so a calendar turns it into a real event. */
    @Test fun tappingAnItemOpensTheSheetWithItInIt() {
        shell(FakeInbox(listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60))))
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("inbox-a").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
        rule.onNodeWithTag("editor-title").assertTextContains("Zubař")
    }

    /**
     * Looking at a captured line and backing out must not lose it.
     *
     * Olda's: an item he had opened and left disappeared from the Inbox a while later. The sheet
     * remembers which item it was opened for, so that a save can take it out of the list — and
     * the back button closed the sheet without forgetting it, so the *next* event he saved
     * anywhere took the untouched item with it.
     */
    @Test fun lookingAtAnItemAndBackingOutKeepsIt() {
        val inbox = FakeInbox(listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)))
        val writer = FakeEventWriter()
        shell(inbox, writer)
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("inbox-a").performClick()
        rule.waitForIdle()

        pressBack()

        // Something else entirely, saved into a calendar.
        rule.onNodeWithContentDescription(context.getString(R.string.add)).performClick()
        rule.waitForIdle()
        // A blank sheet with its line, not the item he just looked at.
        rule.onNodeWithTag("editor-line").assertExists()
        rule.onNodeWithTag("editor-line").performTextInput("porada zítra v 15")
        rule.onNodeWithTag("editor-line").performImeAction()
        rule.onNodeWithTag("editor-calendar").performScrollTo().performClick()
        rule.onNodeWithTag("calendar-choice-2").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals("the event was not written", 1, writer.saved.size)
        assertEquals(
            "the captured line was taken away with it",
            1,
            runBlocking { inbox.items.first() }.size,
        )
    }

    private fun pressBack() {
        val activity = rule.runOnIdle {
            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                .first() as androidx.activity.ComponentActivity
        }
        rule.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test fun anItemCanBeDeleted() {
        val inbox = FakeInbox(listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)))
        shell(inbox)
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("inbox-delete-a").performClick()
        rule.waitForIdle()

        assertEquals(emptyList<InboxItem>(), runBlocking { inbox.items.first() })
    }
}
