package cz.olda.doday.ui.plan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate

/**
 * Letting go: the drop that makes a real event.
 *
 * A planned thing is an event in a calendar Olda picked, not a record Do-day keeps — that is the
 * promise the whole phase rests on. These put a chip on a day and then look at what the writer
 * was actually handed.
 */
@RunWith(AndroidJUnit4::class)
class PlanDropTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val other = DeviceCalendar(5, "Rodina", "olda@gmail.com", "com.google", 0, true, true)
    private val tomorrow: LocalDate = LocalDate.now().plusDays(1)

    private val zubar = InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)
    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

    private lateinit var writer: FakeEventWriter
    private lateinit var inbox: FakeInbox

    private fun shell(
        items: List<InboxItem> = listOf(zubar),
        goals: List<Goal> = emptyList(),
        planCalendarId: Long? = 2L,
        reminder: Int = -1,
    ) {
        writer = FakeEventWriter()
        inbox = FakeInbox(items, goals)
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine, other))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                    settings = FakeSettings(
                        CalendarSettings(
                            defaultReminderMinutes = reminder,
                            planCalendarId = planCalendarId,
                        ),
                    ),
                )
            }
        }
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()
        // Tomorrow, so the whole window is ahead of the clock whenever the test runs.
        rule.onNodeWithTag("plan-forward").performClick()
        rule.waitForIdle()
    }

    private fun centreOf(tag: String): Offset {
        val b = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        return Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)
    }

    /** Lifts [chip] and lets it go in the middle of the free stretch starting at [gapMinute]. */
    private fun dropOn(chip: String, gapMinute: Int = 360, nudge: Float = 0f) {
        val from = centreOf("plan-chip-$chip")
        val to = centreOf("plan-gap-$gapMinute")
        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), (to.y + nudge).dp.toPx()))
            up()
        }
        rule.waitForIdle()
    }

    @Test fun aDropWritesTheEvent() {
        shell()

        dropOn("a")

        val saved = writer.saved.single()
        assertEquals("Zubař", saved.draft.title)
        assertEquals(tomorrow, saved.draft.start.toLocalDate())
        assertEquals(60, Duration.between(saved.draft.start, saved.draft.end).toMinutes())
        assertEquals(2L, saved.draft.calendarId)
    }

    @Test fun aDroppedItemLeavesTheStore() {
        shell()

        dropOn("a")

        assertTrue(runBlocking { inbox.items.first() }.none { it.id == "a" })
    }

    /** A goal comes round again, so it stays; what changes is that the event now counts. */
    @Test fun aDroppedGoalStaysInTheStore() {
        shell(items = emptyList(), goals = listOf(gym))

        dropOn("g1")

        assertEquals(1, writer.saved.size)
        assertEquals(1, runBlocking { inbox.goals.first() }.size)
    }

    /** The bug this branch fixed twice: a draft built by hand carries ten minutes nobody chose. */
    @Test fun aDropTakesHisReminderDefault() {
        shell(reminder = 30)

        dropOn("a")

        assertEquals(30, writer.saved.single().draft.reminderMinutes)
    }

    @Test fun theFirstDropAsksWhichCalendarOnce() {
        shell(planCalendarId = null)

        dropOn("a")

        rule.onNodeWithTag("plan-calendar-sheet").assertExists()
        assertEquals("it wrote before asking", 0, writer.saved.size)

        rule.onNodeWithTag("plan-calendar-2").performClick()
        rule.waitForIdle()

        assertEquals(1, writer.saved.size)
        assertEquals(2L, writer.saved.single().draft.calendarId)
    }

    @Test fun dismissingTheCalendarQuestionWritesNothing() {
        shell(planCalendarId = null)
        dropOn("a")

        rule.onNodeWithTag("plan-calendar-scrim").performClick()
        rule.waitForIdle()

        assertEquals(0, writer.saved.size)
        assertTrue(runBlocking { inbox.items.first() }.any { it.id == "a" })
    }

    @Test fun aDropCanBeUndone() {
        shell()
        dropOn("a")

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()

        assertEquals(1, writer.deleted.size)
        assertTrue(runBlocking { inbox.items.first() }.any { it.id == "a" })
    }

    /**
     * The second drop must see the first as booked.
     *
     * Phase 4 learned this with `slots`: "never the same minute" is not "never overlapping", and
     * the provider's own change notice arrives long after the finger has moved on.
     */
    @Test fun aSecondDropIntoTheSameStretchDoesNotOverlapTheFirst() {
        shell(
            items = listOf(
                zubar,
                InboxItem(id = "b", title = "Pneumatiky", lengthMinutes = 60),
            ),
        )

        dropOn("a")
        dropOn("b")

        assertEquals(2, writer.saved.size)
        val first = writer.saved[0].draft
        val second = writer.saved[1].draft
        assertTrue(
            "they overlap: ${first.start}-${first.end} and ${second.start}-${second.end}",
            !second.start.isBefore(first.end) || !first.start.isBefore(second.end),
        )
    }

    /** A calendar that has gone cannot take anything, so it asks again rather than failing. */
    @Test fun aPlanCalendarThatHasGoneAsksAgain() {
        shell(planCalendarId = 99L)

        dropOn("a")

        rule.onNodeWithTag("plan-calendar-sheet").assertExists()
        assertEquals(0, writer.saved.size)
    }
}
