package cz.olda.doday.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals

/**
 * The sheet arriving out of the place it was asked for.
 *
 * `docs/design.md` has promised since Phase 0 that the editor "grows out of the + button", and
 * until now it slid up from the bottom. These are the two things a test can say about motion
 * honestly: that it starts smaller than it ends, and that it still arrives when Android's
 * "Remove animations" has turned every animation off — which is the clock not advancing at all.
 */
@RunWith(AndroidJUnit4::class)
class EditorGrowthTest {

    @get:Rule
    val rule = createComposeRule()

    private val day = LocalDateTime.of(2026, 12, 1, 10, 0)
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    /**
     * Composed hidden and then opened, because `AnimatedVisibility` that is visible on its first
     * composition does not animate at all — it simply is. The first version of this test watched
     * a sheet that had never moved.
     */
    private fun openable(anchor: Offset?): () -> Unit {
        val shown = mutableStateOf(false)
        rule.setContent {
            val visible by shown
            DoDayTheme {
                EditorSheet(
                    visible = visible,
                    writer = FakeEventWriter(),
                    calendars = listOf(mine),
                    prefill = day,
                    now = day,
                    onDismiss = {},
                    anchor = anchor,
                )
            }
        }
        return { shown.value = true }
    }

    private fun sheet(anchor: Offset?) {
        rule.setContent {
            DoDayTheme {
                EditorSheet(
                    visible = true,
                    writer = FakeEventWriter(),
                    calendars = listOf(mine),
                    prefill = day,
                    now = day,
                    onDismiss = {},
                    anchor = anchor,
                )
            }
        }
    }

    /**
     * Measured in pixels, not in layout bounds: the growth is a scale in a graphics layer, which
     * leaves the layout exactly where it is. So the question is what is actually painted, and the
     * answer is read from the screen — the corner furthest from the anchor is still background
     * while the sheet is arriving, and is the sheet once it has.
     */
    @Test fun anAnchoredSheetStartsSmallerThanItEnds() {
        // Bottom right, which is where the + is: the growth comes from there, so the bottom
        // left is the last corner to be filled.
        val open = openable(anchor = Offset(900f, 2000f))
        rule.mainClock.autoAdvance = false
        open()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()

        val arriving = rule.onRoot().captureToImage().toPixelMap()
        val background = arriving[4, 4]
        val cornerWhileArriving = arriving[4, arriving.height - 4]

        rule.mainClock.advanceTimeBy(2_000)
        val cornerWhenSettled = rule.onRoot().captureToImage().toPixelMap()
            .let { it[4, it.height - 4] }

        assertEquals("the corner was already filled while it arrived", background, cornerWhileArriving)
        assertNotEquals("the corner never filled", background, cornerWhenSettled)
    }

    /** With animations off there is no frame to animate in, and the sheet is simply there. */
    @Test fun theSheetArrivesWithAnimationsOff() {
        rule.mainClock.autoAdvance = false
        sheet(anchor = Offset(900f, 2000f))
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
        rule.onNodeWithTag("editor-title").assertIsDisplayed()
    }

    /** Opened from the Inbox or the detail screen, with nothing to grow from. */
    @Test fun anUnanchoredSheetStillArrives() {
        sheet(anchor = null)

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
        rule.onNodeWithTag("editor-start-time").assertIsDisplayed()
    }
}
