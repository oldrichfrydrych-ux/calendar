package cz.olda.doday.data

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The repeat field's five choices, and the one thing it cannot say.
 *
 * `Repeat` came from the ancestor app with English labels and no call sites, so nobody noticed:
 * the moment the editor draws this field they are on Olda's screen, and this app says only
 * Czech.
 */
class RepeatTest {

    @Test fun everyRepeatHasACzechLabel() {
        for (repeat in Repeat.entries) {
            assertTrue(repeat.labelRes != 0, "$repeat has no label")
        }
        assertEquals(
            Repeat.entries.size,
            Repeat.entries.map { it.labelRes }.distinct().size,
            "two repeats share a label",
        )
    }

    /**
     * A rule more complicated than the five reads as its frequency and nothing more.
     *
     * Which is why a split must carry the raw rule across instead of rebuilding it from this:
     * rebuilt, "every other Tuesday and Thursday" would come back as a plain weekly event.
     */
    @Test fun aComplexRuleStillReadsAsItsFrequency() {
        assertEquals(Repeat.WEEKLY, Repeat.fromRrule("FREQ=WEEKLY;BYDAY=TU,TH"))
        assertEquals(Repeat.WEEKLY, Repeat.fromRrule("FREQ=WEEKLY;INTERVAL=2;COUNT=10"))
        assertEquals(Repeat.NONE, Repeat.fromRrule(null))
        assertEquals(Repeat.NONE, Repeat.fromRrule("FREQ=HOURLY"))
    }
}
