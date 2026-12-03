package cz.olda.doday.ui.motion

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
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.day.HourHeight
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * One snapped step of a drag, felt and heard: never one without the other, never two for one.
 *
 * The proposal's first rule is that haptics lead and sound adds, so the two are counted together
 * rather than apart: a click with no tick would be a sound where the finger felt nothing, and a
 * tick with no click on a phone that is not on silent would be half the step.
 *
 * This replaced `ui/day/HapticsTest`, which drove the same two gestures through the same fixture
 * and counted every feeling rather than the ticks -- so a fixture that let a drop write would
 * have broken it with no change to the app.
 */
@RunWith(AndroidJUnit4::class)
class DragStepTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.now()
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private class Heard : Clicks {
        var count = 0
        override fun tick() {
            count++
        }
    }

    /**
     * Counts the ticks only.
     *
     * Not the total: a drag that ends in a write also asks for `Feel.Done`, and comparing a
     * total against the clicks would then pass or fail on whether the fixture happened to let
     * the write through -- a test that breaks when somebody tidies the fake.
     */
    private class Felt : HapticFeedback {
        var ticks = 0
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            if (hapticFeedbackType == Feel.Tick.type()) ticks++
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

    /** The real draft behind `porada`, so a resize actually reaches the writer. */
    private val poradaDraft = EventDraft(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        start = porada.start,
        end = porada.end,
    )

    private lateinit var heard: Heard
    private lateinit var felt: Felt

    private fun den() {
        heard = Heard()
        felt = Felt()
        rule.setContent {
            CompositionLocalProvider(
                LocalClicks provides heard,
                LocalHapticFeedback provides felt,
            ) {
                DoDayTheme {
                    DoDayApp(
                        permission = CalendarPermissionState(granted = true, request = {}),
                        store = CalendarStore(FakeEventSource(listOf(porada), listOf(mine))),
                        writer = FakeEventWriter(drafts = mapOf(1L to poradaDraft)),
                        choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    )
                }
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
    }

    /** As `HapticsTest.onTheGrid`: a whole hour line, so a jiggle cannot cross a quarter. */
    private fun onTheGrid(): Offset {
        val grid = rule.onNodeWithTag("hour-grid-$today")
        val top = grid.getUnclippedBoundsInRoot().top
        val seen = grid.getBoundsInRoot()
        val hours = ((seen.top - top) / HourHeight).toInt() + 1
        val y = top + HourHeight * hours
        return Offset(((seen.left + seen.right) / 2).value, y.value)
    }

    private fun plusCentre(): Offset {
        val b = rule.onNodeWithContentDescription(context.getString(R.string.add))
            .getUnclippedBoundsInRoot()
        return Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)
    }

    @Test fun aDragAcrossThreeQuarterHoursStepsThreeTimes() {
        den()
        val from = plusCentre()
        val to = onTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()
        val landed = heard.count

        rule.onRoot().performTouchInput {
            moveBy(Offset(0f, 16.dp.toPx()))
            moveBy(Offset(0f, 16.dp.toPx()))
            moveBy(Offset(0f, 16.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertTrue("landing on the grid said nothing", landed >= 1)
        assertEquals("the clicks", landed + 3, heard.count)
        assertEquals("the ticks", felt.ticks, heard.count)
    }

    /** Review Focus 2: inside one quarter-hour there is nothing to say, so nothing is said. */
    @Test fun movingInsideOneQuarterHourSaysNothing() {
        den()
        val from = plusCentre()
        val to = onTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()
        val landed = heard.count

        rule.onRoot().performTouchInput {
            moveBy(Offset(0f, 2.dp.toPx()))
            moveBy(Offset(0f, 2.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertEquals("the clicks", landed, heard.count)
        assertEquals("the ticks", felt.ticks, heard.count)
    }

    /** Haptics lead, sound adds: neither of them ever steps without the other. */
    @Test fun everyTickIsAlsoAClick() {
        den()
        val from = plusCentre()
        val to = onTheGrid()

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
            moveBy(Offset(0f, 16.dp.toPx()))
            moveBy(Offset(0f, 16.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertTrue("the drag said nothing at all", heard.count >= 1)
        assertEquals(felt.ticks, heard.count)
    }

    /** The resize is the other tick, and it has the other half too. */
    @Test fun theResizeClicksAsWellAsTicks() {
        den()
        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(Offset(0f, 20.dp.toPx()))
            moveBy(Offset(0f, 20.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        assertTrue("the resize made no sound: ${heard.count}", heard.count >= 2)
        assertEquals(felt.ticks, heard.count)
    }
}
