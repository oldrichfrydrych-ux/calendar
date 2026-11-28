package cz.olda.doday.ui.week

import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Which hour a point along a Týden band is.
 *
 * A band carries Olda's whole free-time window in a thumb's width, so this snaps to the hour
 * rather than the quarter: at sixteen hours across three hundred pixels, a quarter of an hour is
 * half a millimetre and the finger would be choosing the time.
 *
 * The track does not start at the band's left edge — the weekday label and the all-day marks
 * come first — which is why the left of the track is a parameter and not an assumption.
 */
class BandDropTest {

    private val trackLeft = 62f
    private val trackWidth = 320f
    private val window = FreeWindow.Default

    @Test fun theLeftOfTheTrackIsTheWindowsStart() {
        assertEquals(6 * 60, minuteOnBand(trackLeft, trackLeft, trackWidth, window))
    }

    @Test fun theRightOfTheTrackIsTheWindowsEnd() {
        assertEquals(22 * 60, minuteOnBand(trackLeft + trackWidth, trackLeft, trackWidth, window))
    }

    /** 14:40 is nearer three o'clock than two, and the band only speaks in hours. */
    @Test fun aPositionSnapsToTheWholeHour() {
        val x = trackLeft + (14 * 60 + 40 - window.startMinute) / window.minutes.toFloat() * trackWidth

        assertEquals(15 * 60, minuteOnBand(x, trackLeft, trackWidth, window))
    }

    @Test fun leftOfTheTrackIsNoTime() {
        assertNull(minuteOnBand(trackLeft - 1f, trackLeft, trackWidth, window))
    }

    @Test fun rightOfTheTrackIsNoTime() {
        assertNull(minuteOnBand(trackLeft + trackWidth + 1f, trackLeft, trackWidth, window))
    }

    /** The same pixels, a wider day: the middle of the track is still the middle of his day. */
    @Test fun aWiderWindowSpreadsTheSameTrack() {
        val middle = trackLeft + trackWidth / 2f

        assertEquals(14 * 60, minuteOnBand(middle, trackLeft, trackWidth, freeWindowOf(5, 23)))
    }
}
