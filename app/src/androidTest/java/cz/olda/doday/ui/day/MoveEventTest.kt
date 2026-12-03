package cz.olda.doday.ui.day

import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.Repeat
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Moving an event by dragging it, in Den.
 *
 * The gesture Phase 3 wrote down as owed to Phase 5. It is a move and not a resize: the length
 * never changes, which is the whole difference between picking an event up and pulling its edge.
 * It also has to live beside two gestures already on that capsule — the tap that opens it and
 * the handle that stretches it — without eating either.
 */
@RunWith(AndroidJUnit4::class)
class MoveEventTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val today: LocalDate = LocalDate.now()

    private lateinit var writer: FakeEventWriter

    private fun instance(
        id: Long,
        at: LocalTime,
        minutes: Long = 90,
        recurring: Boolean = false,
        allDay: Boolean = false,
    ) = EventInstance(
        eventId = id,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = allDay,
        start = if (allDay) LocalDateTime.of(today, LocalTime.MIDNIGHT) else LocalDateTime.of(today, at),
        end = if (allDay) LocalDateTime.of(today.plusDays(1), LocalTime.MIDNIGHT)
        else LocalDateTime.of(today, at).plusMinutes(minutes),
        color = 0,
        recurring = recurring,
        beginMillis = LocalDateTime.of(today, if (allDay) LocalTime.MIDNIGHT else at)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun draftOf(it: EventInstance) = EventDraft(
        eventId = it.eventId,
        calendarId = 2,
        title = it.title,
        start = it.start,
        end = it.end,
        repeat = if (it.recurring) Repeat.WEEKLY else Repeat.NONE,
    )

    /** The one goal the ghost in `onlyOneUndoBarIsEverOnScreen` comes from. */
    private val theGoal = Goal("g1", "Gym", 90, 2, GoalPeriod.MONTH)

    /**
     * The hour the shell is told it is, so the suggestion lands on the day Den opens on.
     *
     * The free window ends at 22:00 and the goal above is ninety minutes, so from 20:30 the
     * suggester has no room left in today and moves to tomorrow — and then there is no ghost on
     * this screen to accept. Reading the real clock, this test passed all afternoon and failed
     * all evening.
     */
    private val morning: LocalDateTime = LocalDate.now().atTime(9, 0)

    private fun shell(events: List<EventInstance>, withAGoal: Boolean = false) {
        writer = FakeEventWriter(drafts = events.associate { it.eventId to draftOf(it) })
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events, listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(
                        initialGoals = if (withAGoal) {
                            listOf(theGoal)
                        } else {
                            emptyList()
                        },
                    ),
                    settings = FakeSettings(CalendarSettings(planCalendarId = 2L)),
                    clock = mutableStateOf(morning),
                )
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
    }

    /** One hour of the grid, measured off the capsule of a known ninety-minute event. */
    private fun hour(tag: String): Float {
        val b = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        return (b.bottom - b.top).value / 1.5f
    }

    private fun dragCapsule(tag: String, byHours: Float) {
        rule.onNodeWithTag(tag).performScrollTo()
        rule.waitForIdle()
        val step = hour(tag) * byHours
        val b = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val at = Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)
        rule.onRoot().performTouchInput {
            down(Offset(at.x.dp.toPx(), at.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(0f, step.dp.toPx() / 2f))
            moveBy(Offset(0f, step.dp.toPx() / 2f))
            up()
        }
        rule.waitForIdle()
    }

    @Test fun aCapsuleCanBePickedUpAndMoved() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))

        dragCapsule("capsule-1", byHours = 2f)

        val saved = writer.saved.single().draft
        assertTrue("it did not move: ${saved.start}", saved.start.toLocalTime() > LocalTime.of(10, 0))
    }

    @Test fun movingKeepsTheLength() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))

        dragCapsule("capsule-1", byHours = 2f)

        val saved = writer.saved.single().draft
        assertEquals(90, Duration.between(saved.start, saved.end).toMinutes())
    }

    @Test fun movingSnapsToTheQuarterHour() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))

        dragCapsule("capsule-1", byHours = 2f)

        assertEquals(0, writer.saved.single().draft.start.minute % 15)
    }

    @Test fun aSidewaysDragDoesNotChangeTheDay() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))
        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()
        val b = rule.onNodeWithTag("capsule-1").getUnclippedBoundsInRoot()
        val at = Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)

        rule.onRoot().performTouchInput {
            down(Offset(at.x.dp.toPx(), at.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(60.dp.toPx(), 40.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertEquals(today, writer.saved.single().draft.start.toLocalDate())
    }

    @Test fun aTapStillOpensTheEvent() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))

        rule.onNodeWithTag("capsule-1").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-detail").assertIsDisplayed()
        assertEquals(0, writer.saved.size)
    }

    @Test fun theResizeHandleStillResizes() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))
        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(Offset(0f, 40.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        val saved = writer.saved.single().draft
        assertEquals("the start moved on a resize", LocalTime.of(9, 0), saved.start.toLocalTime())
        assertTrue("it did not stretch", saved.end.toLocalTime() > LocalTime.of(10, 30))
    }

    @Test fun aRepeatingEventAsksTheScopeQuestion() {
        shell(listOf(instance(1, LocalTime.of(9, 0), recurring = true)))

        dragCapsule("capsule-1", byHours = 2f)

        rule.onNodeWithTag("scope-dialog").assertExists()
        assertEquals("it wrote before asking", 0, writer.saved.size)
    }

    @Test fun aMovedOneOffCanBeUndone() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))
        dragCapsule("capsule-1", byHours = 2f)

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()

        val back = writer.saved.last().draft
        assertEquals(LocalTime.of(9, 0), back.start.toLocalTime())
    }

    /**
     * A scoped move cannot be put back by writing the old time: "this one" leaves an exception
     * row behind and "this and the rest" splits the series in two. An Undo that left a mangled
     * series would be worse than no Undo at all.
     */
    @Test fun aMovedSeriesOffersNoUndo() {
        shell(listOf(instance(1, LocalTime.of(9, 0), recurring = true)))
        dragCapsule("capsule-1", byHours = 2f)

        rule.onNodeWithTag("scope-ALL").performClick()
        rule.onNodeWithTag("scope-confirm").performClick()
        rule.waitForIdle()

        assertEquals(1, writer.saved.size)
        rule.onNodeWithTag("undo-bar").assertDoesNotExist()
    }

    /**
     * The capsule shows where it will land while the finger is still down.
     *
     * Without it he drags blind and the event jumps on release — against this phase's own
     * anti-goal, that a slot off by an hour is worse than no gesture at all.
     */
    @Test fun aCarriedEventShowsWhereItWillLand() {
        shell(listOf(instance(1, LocalTime.of(9, 0))))
        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()
        val b = rule.onNodeWithTag("capsule-1").getUnclippedBoundsInRoot()
        val at = Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)

        rule.onRoot().performTouchInput {
            down(Offset(at.x.dp.toPx(), at.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(0f, 60.dp.toPx()))
        }
        rule.waitForIdle()

        rule.onNodeWithTag("move-ghost").assertExists()
    }

    /**
     * One Undo bar, whatever he has just done.
     *
     * Three kinds of undoable action each drew their own bar at the same place: the later one
     * covered the earlier, took the tap, and the hidden one's five seconds ran out in silence.
     */
    @Test fun onlyOneUndoBarIsEverOnScreen() {
        // It needs a ghost on today to accept, which [morning] guarantees: the shell is told it
        // is nine in the morning, so the suggester still has room in today whatever the hour
        // the run happens at. This used to skip itself instead, which meant it ran in the
        // afternoon and quietly stood down every evening.
        shell(listOf(instance(1, LocalTime.of(9, 0))), withAGoal = true)

        // Two different kinds of undoable thing, one after the other.
        rule.onNodeWithTag("ghost-accept-g1", useUnmergedTree = true)
            .performScrollTo().performClick()
        rule.waitForIdle()
        dragCapsule("capsule-1", byHours = 2f)

        assertEquals(1, rule.onAllNodesWithTag("undo-bar").fetchSemanticsNodes().size)
    }

    @Test fun anAllDayEventCannotBeMoved() {
        shell(listOf(instance(1, LocalTime.of(0, 0), allDay = true)))

        rule.onNodeWithTag("allday-1").performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(Offset(0f, 60.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertEquals(0, writer.saved.size)
    }
}
