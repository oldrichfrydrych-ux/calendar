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
import androidx.compose.ui.unit.DpOffset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.day.HourHeight
import cz.olda.doday.ui.day.snappedMinute
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import cz.olda.doday.ui.week.weekOf
import java.time.LocalDate
import java.time.LocalTime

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

    private fun shell() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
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

    /** The middle of the part of the grid on screen, and what time that is. */
    private fun middleOfTheGrid(): Pair<DpOffset, Int> {
        val grid = rule.onNodeWithTag("hour-grid")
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
