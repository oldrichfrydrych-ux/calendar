package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the rows below a removed one do.
 *
 * `docs/design.md` → Motion: "List changes · rows that appear, disappear or move slide into
 * place · `Modifier.animateItem()`". Until now they jumped: a deleted row was gone between one
 * frame and the next, and everything under it was already in its new place.
 *
 * Measured with the clock held, because the whole question is what the middle of the change
 * looks like — at the end of it both the jump and the slide agree.
 */
@RunWith(AndroidJUnit4::class)
class RowMotionTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private fun shell(inbox: FakeInbox) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                )
            }
        }
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
    }

    @Test fun theRowsBelowADeletedOneSlideUpRatherThanJump() {
        shell(
            FakeInbox(
                listOf(
                    InboxItem(id = "a", title = "Zubař", lengthMinutes = 60),
                    InboxItem(id = "b", title = "Pneumatiky", lengthMinutes = 60),
                    InboxItem(id = "c", title = "Vyřídit pojistku", lengthMinutes = 60),
                ),
            ),
        )
        val last = rule.onNodeWithTag("inbox-c")
        val before = last.getBoundsInRoot().top

        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("inbox-delete-b", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(40)
        val during = last.getBoundsInRoot().top

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val after = last.getBoundsInRoot().top

        assertTrue("nothing moved at all: $before to $after", (before - after).value > 10f)
        assertTrue(
            "the row was already home after one frame: $before → $during, settles at $after",
            during > after,
        )
        assertTrue("it never set off: $before → $during", during < before)
    }
}
