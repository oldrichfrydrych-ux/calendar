package cz.olda.doday.data

import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Cutting a repeating event in two, which is what "this and all following" means in a calendar
 * provider: the old series is told to stop, and a new one starts where Olda made his change.
 *
 * The arithmetic is here because it is the part that can be wrong without looking wrong. A rule
 * that lost its `BYDAY` turns "every other Tuesday and Thursday" into "every week"; a `COUNT`
 * left in both halves runs an event more times than he ever asked for. Neither shows up on
 * screen until weeks later.
 */
class RecurrenceSplitTest {

    private val prague: ZoneId = ZoneId.of("Europe/Prague")
    private val occurrence = LocalDateTime.of(2026, 12, 2, 18, 0)

    @Test fun untilIsJustBeforeTheOccurrence() {
        val head = truncatedRrule("FREQ=WEEKLY", occurrence, prague)

        // 18:00 in Prague in December is 17:00 UTC, so the second before it is 16:59:59Z.
        assertTrue(head.contains("UNTIL=20261202T165959Z"), "the head reads $head")
        assertTrue(head.startsWith("FREQ=WEEKLY"))
    }

    /**
     * A counted series must not be counted twice.
     *
     * "Ten times" cut in two with the count left in both halves is three before the split and
     * ten after it: thirteen gym sessions from an event that promised ten.
     */
    @Test fun untilReplacesCountSoTheSeriesDoesNotRunTwice() {
        val head = truncatedRrule("FREQ=WEEKLY;COUNT=10", occurrence, prague)

        assertFalse(head.contains("COUNT"), "the head still counts: $head")
        assertTrue(head.contains("UNTIL="))
        assertTrue(head.contains("FREQ=WEEKLY"))
    }

    @Test fun aComplexRuleKeepsItsParts() {
        val head = truncatedRrule("FREQ=WEEKLY;BYDAY=TU,TH;INTERVAL=2", occurrence, prague)

        assertTrue(head.contains("BYDAY=TU,TH"), "the head lost its days: $head")
        assertTrue(head.contains("INTERVAL=2"), "the head lost its interval: $head")
    }

    /** An existing end date is an absolute instant, so the head keeps the earlier of the two. */
    @Test fun anEarlierEndSurvivesTheCut() {
        val head = truncatedRrule("FREQ=WEEKLY;UNTIL=20261210T170000Z", occurrence, prague)

        assertTrue(head.contains("UNTIL=20261202T165959Z"), "the head reads $head")
        assertEquals(1, head.split("UNTIL=").size - 1, "two ends in one rule: $head")
    }

    @Test fun theCountIsReadable() {
        assertEquals(10, countOf("FREQ=WEEKLY;COUNT=10"))
        assertNull(countOf("FREQ=WEEKLY"))
        assertNull(countOf("FREQ=WEEKLY;UNTIL=20261210T170000Z"))
    }

    /** The tail of a counted series runs the times the head did not. */
    @Test fun theTailTakesWhatIsLeftOfTheCount() {
        assertEquals("FREQ=WEEKLY;COUNT=7", withCount("FREQ=WEEKLY;COUNT=10", 7))
        assertEquals("FREQ=WEEKLY;BYDAY=TU;COUNT=2", withCount("FREQ=WEEKLY;BYDAY=TU;COUNT=5", 2))
    }

    /**
     * Cutting at the first occurrence would end the series before it began.
     *
     * There is nothing in front of the cut, so it is not a split at all — it is an edit of the
     * whole series, and an `UNTIL` before its own start would leave an empty series behind.
     */
    @Test fun theFirstOccurrenceIsRecognised() {
        val start = LocalDateTime.of(2026, 9, 1, 18, 0)

        assertTrue(occurrenceIsFirst(seriesStart = start, occurrenceStart = start))
        assertFalse(occurrenceIsFirst(seriesStart = start, occurrenceStart = occurrence))
    }
}
