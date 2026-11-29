package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Taking the slot Do-day offered.
 *
 * Accepting opens the editor rather than writing the event: Olda's own rule from Phase 3 is that
 * choosing a calendar is the deliberate act that turns something into a commitment, and a
 * suggestion that wrote itself into his calendar on one tap would break it.
 */
@RunWith(AndroidJUnit4::class)
class AcceptSlotTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

    private fun shell(
        writer: FakeEventWriter = FakeEventWriter(),
        inbox: FakeInbox = FakeInbox(initialGoals = listOf(gym)),
        reminder: Int = -1,
    ) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                    settings = FakeSettings(CalendarSettings(defaultReminderMinutes = reminder)),
                )
            }
        }
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
    }

    private fun acceptTheSlot(): LocalDateTime {
        val chip = rule.onNodeWithTag("goal-slot-g1", useUnmergedTree = true)
        chip.performScrollTo().performClick()
        rule.waitForIdle()
        return LocalDateTime.now()
    }

    private fun saveInto(calendarId: Long) {
        rule.onNodeWithTag("editor-calendar").performScrollTo().performClick()
        rule.onNodeWithTag("calendar-choice-$calendarId").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test fun acceptingASlotOpensTheEditorOnIt() {
        shell()

        acceptTheSlot()

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
        rule.onNodeWithTag("editor-title").assertTextContains("Gym")
        // The slot's own hour, and an end a goal's length later.
        rule.onNodeWithTag("editor-start-time", useUnmergedTree = true)
            .assertTextContains(":", substring = true)
        rule.onNodeWithTag("editor-end-time", useUnmergedTree = true)
            .assertTextContains(":", substring = true)
    }

    /** A suggestion is an offer. Nothing reaches his calendar until he saves it. */
    @Test fun acceptingASlotWritesNothingByItself() {
        val writer = FakeEventWriter()
        shell(writer)

        acceptTheSlot()

        assertEquals(0, writer.saved.size)
    }

    @Test fun savingItMakesTheEvent() {
        val writer = FakeEventWriter()
        shell(writer)
        acceptTheSlot()

        saveInto(2)

        val saved = writer.saved.single()
        assertEquals("Gym", saved.draft.title)
        assertEquals(90, java.time.Duration.between(saved.draft.start, saved.draft.end).toMinutes())
    }

    /**
     * The reminder he set in Nastavení, not `EventDraft`'s inherited ten minutes.
     *
     * A prefilled draft used to bypass his default entirely: the editor reads the draft's own
     * reminder, and a draft nobody has given one carries ten.
     */
    @Test fun anAcceptedSlotTakesHisDefaultReminder() {
        val writer = FakeEventWriter()
        shell(writer, reminder = 30)
        acceptTheSlot()

        saveInto(2)

        assertEquals(30, writer.saved.single().draft.reminderMinutes)
    }

    @Test fun aCapturedItemTakesHisDefaultReminderToo() {
        val writer = FakeEventWriter()
        shell(
            writer,
            inbox = FakeInbox(listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60))),
            reminder = 30,
        )

        rule.onNodeWithTag("inbox-a").performScrollTo().performClick()
        rule.waitForIdle()
        saveInto(2)

        assertEquals(30, writer.saved.single().draft.reminderMinutes)
    }
}
