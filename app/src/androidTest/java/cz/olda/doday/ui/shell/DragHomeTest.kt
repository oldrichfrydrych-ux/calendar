package cz.olda.doday.ui.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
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
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The + carried somewhere that is not a time, and let go.
 *
 * `docs/design.md` → Motion has carried the words "(A spring back to the button on Playful is
 * still to do)" since Phase 3. Until now the ghost was simply deleted where it stood, which
 * reads as dropping something and watching it disappear rather than as putting it back.
 *
 * Agenda has no drop target of its own, so anywhere on it is "not a time" — which is exactly
 * the case the spring home is for.
 */
@RunWith(AndroidJUnit4::class)
class DragHomeTest {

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

    private fun plusCentre(): DpOffset {
        val b = rule.onNodeWithContentDescription(context.getString(R.string.add))
            .getUnclippedBoundsInRoot()
        return DpOffset((b.left + b.right) / 2, (b.top + b.bottom) / 2)
    }

    @Test fun aGhostLetGoOverNothingSpringsBackToTheButton() {
        shell()
        val home = plusCentre()
        // Half a screen up the Agenda list: far from the button, and nothing there accepts it.
        val away = DpOffset(home.x, home.y - androidx.compose.ui.unit.Dp(300f))

        rule.onRoot().performTouchInput {
            down(Offset(home.x.toPx(), home.y.toPx()))
            advanceEventTime(longPress)
            moveTo(Offset(away.x.toPx(), away.y.toPx()))
        }
        rule.waitForIdle()
        rule.onNodeWithTag("drag-ghost").assertExists()
        // Measured in pixels, not in bounds: the ghost is placed through a layer, and a layer
        // translation does not move the node a test can measure. What the eye sees is paint.
        val ghostColour = with(rule.density) {
            rule.onRoot().captureToImage().toPixelMap()[
                away.x.roundToPx(), away.y.roundToPx(),
            ]
        }
        val outThere = requireNotNull(middleOfThePaint(ghostColour)) { "no ghost painted" }

        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithTag("drag-ghost").assertExists()
        val onItsWay = requireNotNull(middleOfThePaint(ghostColour)) { "the ghost stopped being painted" }
        assertTrue(
            "it has not set off home: let go at $outThere, 60 ms later at $onItsWay",
            onItsWay > outThere,
        )
        val button = with(rule.density) { home.y.roundToPx() }
        assertTrue(
            "it arrived inside 60 ms, which is not a spring: $onItsWay against the button at $button",
            button - onItsWay > 20f,
        )

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("drag-ghost").assertDoesNotExist()
    }


    /** Where the paint of this exact colour sits, up and down the screen, or null if none. */
    private fun middleOfThePaint(colour: Color): Float? {
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        var sum = 0.0
        var found = 0
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                if (pixels[x, y] == colour) { sum += y; found++ }
                x += 4
            }
            y += 4
        }
        return if (found == 0) null else (sum / found).toFloat()
    }
}
