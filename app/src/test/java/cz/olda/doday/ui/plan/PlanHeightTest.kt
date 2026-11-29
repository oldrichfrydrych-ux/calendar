package cz.olda.doday.ui.plan

import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import org.junit.Test
import kotlin.test.assertEquals

/**
 * How tall an hour is on Plán.
 *
 * Olda's call, 29 November: Plán draws his free window whole, without scrolling. Den's 64 dp an
 * hour would put eight of his sixteen on screen and the rest behind the floating bar, and the
 * app has no edge auto-scroll while dragging — so emptying a store would be scroll, drag,
 * scroll, drag, which is not the gesture the five-minute test judges.
 */
class PlanHeightTest {

    @Test fun theWindowFillsTheSpaceItIsGiven() {
        assertEquals(38.dp, planHourHeight(608.dp, FreeWindow.Default))
    }

    @Test fun aShorterWindowGetsTallerHours() {
        assertEquals(76.dp, planHourHeight(608.dp, freeWindowOf(8, 16)))
    }

    /** Below the floor an hour is too small to drop on honestly, so it scrolls instead. */
    @Test fun itNeverGoesBelowTheFloor() {
        assertEquals(PlanMinHourHeight, planHourHeight(300.dp, freeWindowOf(0, 23)))
    }

    @Test fun noSpaceAtAllIsStillTheFloor() {
        assertEquals(PlanMinHourHeight, planHourHeight(0.dp, FreeWindow.Default))
    }
}
