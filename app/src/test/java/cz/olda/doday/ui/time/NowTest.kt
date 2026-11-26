package cz.olda.doday.ui.time

import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The wait between ticks of the clock that drives the now line and the date. */
class NowTest {

    private fun at(second: Int, nano: Int = 0) =
        LocalDateTime.of(2026, 11, 26, 17, 30, second, nano)

    @Test fun onTheMinuteItWaitsAWholeMinute() {
        assertEquals(60_000L, millisToNextMinute(at(second = 0)))
    }

    @Test fun itWaitsOnlyForWhatIsLeftOfTheMinute() {
        assertEquals(30_000L, millisToNextMinute(at(second = 30)))
        assertEquals(1_000L, millisToNextMinute(at(second = 59)))
    }

    /** Sub-second counts too, or every tick lands a fraction early and the wait drifts. */
    @Test fun itCountsThePartSecond() {
        assertEquals(29_250L, millisToNextMinute(at(second = 30, nano = 750_000_000)))
    }

    @Test fun itNeverAsksForNoWaitAtAll() {
        for (second in 0..59) {
            assertTrue(millisToNextMinute(at(second)) > 0, "a zero wait at $second seconds spins")
        }
    }
}
