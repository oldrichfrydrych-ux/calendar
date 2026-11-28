package cz.olda.doday.ui.day

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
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
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * A tick per snapped step, which `docs/design.md` promised the resize in Phase 2 and which
 * nothing in the app has ever actually done — there is no `performHapticFeedback` anywhere in
 * the code this task starts from.
 *
 * Counted through `LocalHapticFeedback`, so the test reads what the gesture asked the phone to
 * do rather than trying to feel it.
 */
@RunWith(AndroidJUnit4::class)
class HapticsTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.now()
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    /** Counts what the gesture asks for, and does nothing to the phone. */
    private class Ticks : HapticFeedback {
        var count = 0
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            count++
        }
    }

    private val porada = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(9, 0)),
        end = LocalDateTime.of(today, LocalTime.of(10, 0)),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(today, LocalTime.of(9, 0))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun den(): Ticks {
        val ticks = Ticks()
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides ticks) {
                DoDayTheme {
                    DoDayApp(
                        permission = CalendarPermissionState(granted = true, request = {}),
                        store = CalendarStore(FakeEventSource(listOf(porada), listOf(mine))),
                        writer = FakeEventWriter(),
                        choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    )
                }
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
        return ticks
    }

    /**
     * The middle of a quarter-hour cell near the middle of the visible grid.
     *
     * Not simply the middle of the grid: that can land a minute from a quarter's edge, where a
     * two-dp jiggle crosses it and the "does not tick" test becomes a coin toss.
     */
    private fun onTheGrid(): Offset {
        val grid = rule.onNodeWithTag("hour-grid-${LocalDate.now()}")
        val top = grid.getUnclippedBoundsInRoot().top
        val seen = grid.getBoundsInRoot()
        // The first whole hour line below the visible top: a two-dp jiggle there is under two
        // minutes, and the nearest quarter is seven and a half away.
        val hours = ((seen.top - top) / HourHeight).toInt() + 1
        val y = top + HourHeight * hours
        return Offset(((seen.left + seen.right) / 2).value, y.value)
    }

    private fun plusCentre(): Offset {
        val b = rule.onNodeWithContentDescription(context.getString(R.string.add))
            .getUnclippedBoundsInRoot()
        return Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)
    }

    @Test fun draggingAcrossQuarterHoursTicksEachTime() {
        val ticks = den()
        val from = plusCentre()
        val to = onTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()
        val landed = ticks.count

        // A quarter of an hour is sixteen dp down the grid; three of them, three more ticks.
        rule.onRoot().performTouchInput {
            moveBy(Offset(0f, 16.dp.toPx()))
            moveBy(Offset(0f, 16.dp.toPx()))
            moveBy(Offset(0f, 16.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertTrue("landing on the grid said nothing", landed >= 1)
        assertEquals(landed + 3, ticks.count)
    }

    @Test fun movingInsideOneQuarterHourDoesNotTick() {
        val ticks = den()
        val from = plusCentre()
        val to = onTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()
        val landed = ticks.count

        rule.onRoot().performTouchInput {
            moveBy(Offset(0f, 2.dp.toPx()))
            moveBy(Offset(0f, 2.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertEquals(landed, ticks.count)
    }

    @Test fun resizingAcrossAQuarterHourTicks() {
        val ticks = den()

        // The nine o'clock capsule starts out behind the day header, so it has to be brought
        // into view before a finger can reach its edge.
        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(Offset(0f, 20.dp.toPx()))
            moveBy(Offset(0f, 20.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertTrue("the resize said nothing: ${ticks.count}", ticks.count >= 2)
    }
}
