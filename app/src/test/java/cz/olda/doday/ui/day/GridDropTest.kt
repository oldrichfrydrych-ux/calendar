package cz.olda.doday.ui.day

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Which minute a point down Den's grid is.
 *
 * The grid is an hour every 64 dp, so this is the one piece of arithmetic standing between a
 * finger and an event at the wrong time. Pure, and tested in pixels rather than on a phone.
 */
class GridDropTest {

    private val hourPx = 64f

    @Test fun theTopOfTheGridIsMidnight() {
        assertEquals(0, minuteAtY(0f, hourPx))
    }

    /** 14:37 is seven minutes past the half hour, so it is the half hour. */
    @Test fun aPositionSnapsToTheQuarterHour() {
        val y = (14 * 60 + 37) / 60f * hourPx

        assertEquals(14 * 60 + 30, minuteAtY(y, hourPx))
    }

    @Test fun aboveTheGridIsNoTime() {
        assertNull(minuteAtY(-1f, hourPx))
    }

    @Test fun belowTheGridIsNoTime() {
        assertNull(minuteAtY(24.5f * hourPx, hourPx))
    }

    /** The last minutes of the day round to a start an event can still have. */
    @Test fun theBottomOfTheGridStillLeavesRoomForAnEvent() {
        assertEquals(23 * 60 + 45, minuteAtY(23.98f * hourPx, hourPx))
    }
}
