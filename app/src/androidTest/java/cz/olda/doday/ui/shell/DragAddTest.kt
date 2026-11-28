package cz.olda.doday.ui.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.day.HourHeight
import cz.olda.doday.ui.day.snappedMinute
import cz.olda.doday.ui.editor.prefillFor
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import cz.olda.doday.ui.week.weekOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Dragging the + onto a place, which is Olda's own idea of how an event at a particular time
 * should be made.
 *
 * Driven in root coordinates on the whole window, because that is the space the bounds are
 * measured in and the gesture crosses half the screen: it starts on a button in the floating bar
 * and ends somewhere inside a scrolled grid several hundred dp away.
 *
 * The + has to keep its tap. That is the anti-goal of this piece — a gesture that eats the
 * ordinary way in — so it is pinned here beside the drag it could eat.
 */
@RunWith(AndroidJUnit4::class)
class DragAddTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    /** Long enough that Compose has called it a long press. */
    private val longPress = 800L

    private val porada = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(LocalDate.now(), LocalTime.of(9, 0)),
        end = LocalDateTime.of(LocalDate.now(), LocalTime.of(10, 0)),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(LocalDate.now(), LocalTime.of(9, 0))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun shell() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    // One event, so Den auto-scrolls to an hour before it. An empty day never
                    // scrolls, and a grid that never scrolls hid a twelve-hour error: the drop
                    // was measured from the top of the viewport instead of from midnight.
                    store = CalendarStore(FakeEventSource(listOf(porada), listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                )
            }
        }
    }

    private fun den() {
        shell()
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
    }

    /** Týden, waited for: the level change is an `AnimatedContent` and the bands arrive late. */
    private fun tyden() {
        den()
        rule.onNodeWithTag("level-TYDEN").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag("screen-week").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    private fun plusCentre(): DpOffset {
        val b = rule.onNodeWithContentDescription(context.getString(R.string.add))
            .getUnclippedBoundsInRoot()
        return DpOffset((b.left + b.right) / 2, (b.top + b.bottom) / 2)
    }

    /** The middle of the part of [day]'s grid that is on screen, and what time that is. */
    private fun middleOfTheGrid(day: LocalDate = LocalDate.now()): Pair<DpOffset, Int> {
        val grid = rule.onNodeWithTag("hour-grid-$day")
        val seen = grid.getBoundsInRoot()
        val top = grid.getUnclippedBoundsInRoot().top
        val y = (seen.top + seen.bottom) / 2
        return DpOffset((seen.left + seen.right) / 2, y) to
            snappedMinute(((y - top) / HourHeight * 60f).toInt())
    }

    @Test fun draggingThePlusOntoTheGridOpensTheEditorAtThatTime() {
        den()
        val from = plusCentre()
        val (to, minute) = middleOfTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(to.x.toPx(), to.y.toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertExists()
        rule.onNodeWithTag("editor-start-time")
            .assertTextContains(DayFormats.time(LocalTime.MIDNIGHT.plusMinutes(minute.toLong())))
    }

    /**
     * Swiped back a day, then dropped: the event lands on the day on screen.
     *
     * The pager keeps the neighbouring days composed, and on a backward swipe the *departing*
     * page is the later one in composition order — so it took the drop slot and then disposed of
     * it, leaving nothing at all to accept a drop until the grid moved again.
     */
    @Test fun aDropAfterSwipingBackLandsOnTheDayOnScreen() {
        den()
        rule.onNodeWithTag("screen-CALENDAR").performTouchInput { swipeRight() }
        rule.waitForIdle()
        val yesterday = LocalDate.now().minusDays(1)
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag("hour-grid-$yesterday").fetchSemanticsNodes().isNotEmpty()
        }
        val from = plusCentre()
        val (to, _) = middleOfTheGrid(yesterday)

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(to.x.toPx(), to.y.toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertExists()
        rule.onNodeWithTag("editor-start-date").assertTextContains(DayFormats.dayHeader(yesterday))
    }

    @Test fun theGhostFollowsTheFinger() {
        den()
        val from = plusCentre()
        val (to, _) = middleOfTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(to.x.toPx(), to.y.toPx()))
        }
        rule.waitForIdle()
        rule.onNodeWithTag("drag-ghost").assertExists()

        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
        rule.onNodeWithTag("drag-ghost").assertDoesNotExist()
    }

    /**
     * Picked up, thought better of, let go: nothing is committed.
     *
     * `detectDragGesturesAfterLongPress` starts the moment the long press lands and cancels if
     * the finger lifts without moving — and the shell could not tell a cancel from a drop, so it
     * asked what was under the + itself. The floating bar sits over Den's grid, so the grid
     * answered and he got an event at an arbitrary hour for changing his mind. This is the
     * design's own anti-goal: if the two ever fight, the tap wins.
     */
    @Test fun lettingThePlusGoWithoutMovingCommitsNothing() {
        den()
        val from = plusCentre()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            up()
        }
        rule.waitForIdle()

        // Either nothing opened, or the tap did — and the tap offers the next full hour, never
        // a time read off the grid under the bar.
        val tapWouldOffer = DayFormats.time(prefillFor(LocalDate.now(), LocalDateTime.now()).toLocalTime())
        if (rule.onAllNodesWithTag("screen-editor").fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithTag("editor-start-time").assertTextContains(tapWouldOffer)
        }
    }

    /** The anti-goal: a gesture that ate the ordinary way in. */
    @Test fun aTapOnThePlusStillJustOpensTheSheet() {
        den()

        rule.onNodeWithContentDescription(context.getString(R.string.add)).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertExists()
        rule.onNodeWithTag("drag-ghost").assertDoesNotExist()
    }

    /** A band is sixteen hours in a thumb's width, so it speaks in whole hours. */
    @Test fun draggingThePlusOntoABandOpensTheEditorAtThatHour() {
        tyden()
        val from = plusCentre()
        val wednesday = weekOf(LocalDate.now())[2]
        val band = rule.onNodeWithTag("band-$wednesday").getBoundsInRoot()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(((band.left + band.right) / 2).toPx(), ((band.top + band.bottom) / 2).toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertExists()
        rule.onNodeWithTag("editor-start-date").assertTextContains(DayFormats.dayHeader(wednesday))
        rule.onNodeWithTag("editor-start-time").assertTextContains(":00", substring = true)
    }

    /**
     * The top of a band is part of it.
     *
     * The track was reported after its own four dp of vertical padding, so the top and bottom
     * eighth of every 34 dp band refused a drop with nothing to show why.
     */
    @Test fun theTopEdgeOfABandIsStillTheBand() {
        tyden()
        val from = plusCentre()
        val wednesday = weekOf(LocalDate.now())[2]
        val band = rule.onNodeWithTag("band-$wednesday").getBoundsInRoot()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(((band.left + band.right) / 2).toPx(), (band.top + 2.dp).toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertExists()
    }

    /** The four dp between two bands is not a time. */
    @Test fun draggingOntoTheGapBetweenBandsOpensNothing() {
        tyden()
        val from = plusCentre()
        val week = weekOf(LocalDate.now())
        val first = rule.onNodeWithTag("band-${week[0]}").getBoundsInRoot()
        val second = rule.onNodeWithTag("band-${week[1]}").getBoundsInRoot()
        val gap = (first.bottom + second.top) / 2

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(((first.left + first.right) / 2).toPx(), gap.toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertDoesNotExist()
    }

    @Test fun draggingOntoAgendaOpensNothing() {
        shell()
        val from = plusCentre()
        val list = rule.onNodeWithTag("screen-AGENDA").getBoundsInRoot()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.toPx(), from.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(((list.left + list.right) / 2).toPx(), ((list.top + list.bottom) / 2).toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertDoesNotExist()
    }
}
