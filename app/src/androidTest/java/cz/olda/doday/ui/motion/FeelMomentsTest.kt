package cz.olda.doday.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.Goal
import cz.olda.doday.data.InboxItem
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.Repeat
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Reads what the app asked the phone for, in order, and does nothing to the phone.
 *
 * Counting by [Feel] rather than by total, because a gesture that moves an event also ticks all
 * the way down the grid: the question is never "did it vibrate" but "did it say the right
 * thing once".
 */
private class Felt : HapticFeedback {
    val asked = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        asked += hapticFeedbackType
    }

    fun count(feel: Feel) = asked.count { it == feel.type() }
}

private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

@Composable
private fun Shell(
    felt: Felt,
    store: CalendarStore,
    writer: FakeEventWriter,
    inbox: FakeInbox,
    settings: FakeSettings,
) {
    CompositionLocalProvider(LocalHapticFeedback provides felt) {
        DoDayTheme {
            DoDayApp(
                permission = CalendarPermissionState(granted = true, request = {}),
                store = store,
                writer = writer,
                choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                inbox = inbox,
                settings = settings,
            )
        }
    }
}

/**
 * The four moments the day actually changes, and what each of them says.
 *
 * `docs/proposals/2026-12-03-sound-profile.md` gives every one of them a feeling; until this
 * task the app said nothing at any of them. Read through `LocalHapticFeedback`, so the test
 * sees what was asked for rather than trying to feel a phone.
 */
@RunWith(AndroidJUnit4::class)
class FeelMomentsTest {

    @get:Rule
    val rule = createComposeRule()

    private val today: LocalDate = LocalDate.now()
    private val at = LocalDateTime.of(today, LocalTime.of(16, 0))

    private lateinit var writer: FakeEventWriter

    private fun porada(recurring: Boolean = false) = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = at,
        end = at.plusMinutes(90),
        color = 0,
        recurring = recurring,
        beginMillis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun draftOf(it: EventInstance) = EventDraft(
        eventId = it.eventId,
        calendarId = 2,
        title = it.title,
        start = it.start,
        end = it.end,
        repeat = if (it.recurring) Repeat.WEEKLY else Repeat.NONE,
    )

    private fun start(
        events: List<EventInstance> = emptyList(),
        items: List<InboxItem> = emptyList(),
    ): Felt {
        val felt = Felt()
        writer = FakeEventWriter(drafts = events.associate { it.eventId to draftOf(it) })
        val inbox = FakeInbox(items, initialGoals = listOf(gym))
        val settings = FakeSettings(CalendarSettings(planCalendarId = 2L))
        val store = CalendarStore(FakeEventSource(events, listOf(mine)))
        rule.setContent { Shell(felt, store, writer, inbox, settings) }
        rule.waitForIdle()
        return felt
    }

    /** The save is the moment the calendar changed, so the save is what says Done. */
    @Test fun savingAnEventFeelsDone() {
        val felt = start()
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("goal-slot-g1", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("editor-calendar").performScrollTo().performClick()
        rule.onNodeWithTag("calendar-choice-2").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(1, felt.count(Feel.Done))
    }

    /**
     * A Plán chip tapped writes at once, with no editor in between: that write is the Done.
     *
     * `plan()` is one call site for four paths -- a Plán tap, a Plán drop, a ghost accepted
     * and the first drop that asks for a calendar -- so this one tap covers all of them. The
     * tap and not the ghost, because whether the suggester has anything to offer depends on the
     * clock and on the free window, and a test that can quietly decide not to run is no test.
     */
    @Test fun planningFromPlánFeelsDone() {
        val felt = start(items = listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)))
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()
        // Tomorrow, so the whole free window is ahead of the clock whenever this runs.
        rule.onNodeWithTag("plan-forward").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 5_000) { writer.saved.isNotEmpty() }

        assertEquals(1, felt.count(Feel.Done))
    }

    /** A move is a change to the day, and it says so once — not once per quarter-hour. */
    @Test fun movingAnEventFeelsDoneOnce() {
        val felt = start(listOf(porada()))
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()
        val b = rule.onNodeWithTag("capsule-1").getUnclippedBoundsInRoot()
        val centre = Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)
        val hour = (b.bottom - b.top).value / 1.5f
        rule.onRoot().performTouchInput {
            down(Offset(centre.x.dp.toPx(), centre.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(0f, hour.dp.toPx()))
            moveBy(Offset(0f, hour.dp.toPx()))
            up()
        }
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 5_000) { writer.saved.isNotEmpty() }

        assertEquals(1, felt.count(Feel.Done))
    }

    /** It leaves his day the moment he taps, hidden everywhere and the screen popped back. */
    @Test fun deletingAnEventFeelsGone() {
        val felt = start(listOf(porada()))
        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(1, felt.count(Feel.Gone))
        assertEquals(0, felt.count(Feel.Undone))
    }

    @Test fun tappingUndoFeelsUndone() {
        val felt = start(listOf(porada()))
        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()

        assertEquals(1, felt.count(Feel.Undone))
    }

    /**
     * Review Focus 4: a delete begun and let go.
     *
     * The only one this app has, since there is no press-and-hold: a repeating event asks which
     * occurrences the delete takes, and the question has a way out. Nothing has gone, so nothing
     * says so -- and the natural wrong place for the haptic, the detail screen's own `onDelete`,
     * is exactly the place this would catch.
     */
    @Test fun aDeleteLetGoAtTheScopeQuestionSaysNothing() {
        val felt = start(listOf(porada(recurring = true)))
        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("scope-dialog").assertExists()

        rule.onNodeWithTag("scope-cancel").performClick()
        rule.waitForIdle()

        assertEquals(0, felt.count(Feel.Gone))
        assertEquals(0, felt.count(Feel.Undone))
    }

    /** And a delete taken back inside its window never says Gone a second time. */
    @Test fun aDeleteTakenBackDoesNotSayGoneAgain() {
        val felt = start(listOf(porada()))
        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()

        assertEquals(1, felt.count(Feel.Gone))
    }
}

/**
 * Review Focus 3: the same moments with Android's "Remove animations" on.
 *
 * A feeling belongs to the action, not to the motion. At a duration scale of zero every spring
 * lands on the next frame, so anything that waited for one to finish would say nothing at all.
 */
@RunWith(AndroidJUnit4::class)
class FeelMomentsWithoutMotionTest {

    private val animationsRemoved = object : MotionDurationScale {
        override val scaleFactor: Float = 0f
    }

    @get:Rule
    val rule = createComposeRule(effectContext = animationsRemoved)

    private val today: LocalDate = LocalDate.now()
    private val at = LocalDateTime.of(today, LocalTime.of(16, 0))

    private val porada = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = at,
        end = at.plusMinutes(90),
        color = 0,
        recurring = false,
        beginMillis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    @Test fun everyOneOfThemStillFiresWithAnimationsOff() {
        val felt = Felt()
        val writer = FakeEventWriter()
        val inbox = FakeInbox(initialGoals = listOf(gym))
        val settings = FakeSettings(CalendarSettings(planCalendarId = 2L))
        val store = CalendarStore(FakeEventSource(listOf(porada), listOf(mine)))
        rule.setContent { Shell(felt, store, writer, inbox, settings) }
        rule.waitForIdle()

        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("the delete said nothing", 1, felt.count(Feel.Gone))

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()
        assertEquals("the undo said nothing", 1, felt.count(Feel.Undone))

        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("goal-slot-g1", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("editor-calendar").performScrollTo().performClick()
        rule.onNodeWithTag("calendar-choice-2").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("the save said nothing", 1, felt.count(Feel.Done))
    }
}
