package cz.olda.doday.ui.plan

import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.free.FreeWindow
import org.junit.Test
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * How tall an hour is drawn, which on Plán is the same question as "does the day fit".
 *
 * Olda's call on 29 November: Plán shows the whole free window and never scrolls. That makes the
 * height arithmetic the only thing standing between him and a day whose last hours are off the
 * bottom of a screen that cannot be scrolled — and an hour off the bottom is an hour he cannot
 * drop on.
 */
class PlanHeightTest {

    private val his = FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0))

    /** His own window on his own phone: sixteen hours of about 540 dp. */
    @Test fun anHourFillsTheSpaceTheWindowHas() {
        assertEquals(34.dp, planHourHeight(544.dp, his))
    }

    /**
     * A window taller than the screen must still fit on it.
     *
     * Twenty-three hours at the largest display size is 644 dp of wanted height in perhaps 400 dp
     * of room. The floor used to win that argument and the bottom of the day was simply clipped
     * away — undrawn, and so undroppable, with nothing on screen saying so.
     */
    @Test fun aWindowTallerThanTheScreenStillFitsOnIt() {
        val window = FreeWindow(LocalTime.MIDNIGHT, LocalTime.of(23, 0))
        val hours = window.minutes / 60
        val tall = planHourHeight(400.dp, window) * hours
        assertTrue(tall <= 400.dp, "the window needs $tall of 400.dp")
    }

    /** His window at the largest display size, where the room shrinks rather than the window. */
    @Test fun andSoDoesHisOwnWindowOnACrampedScreen() {
        val tall = planHourHeight(390.dp, his) * (his.minutes / 60)
        assertTrue(tall <= 390.dp, "the window needs $tall of 390.dp")
    }

    /** A window of nothing has no hours to divide by. */
    @Test fun aWindowWithNoHoursFallsBackToTheSmallestHour() {
        val none = FreeWindow(LocalTime.of(9, 0), LocalTime.of(9, 0))
        assertEquals(PlanMinHourHeight, planHourHeight(500.dp, none))
    }
}
