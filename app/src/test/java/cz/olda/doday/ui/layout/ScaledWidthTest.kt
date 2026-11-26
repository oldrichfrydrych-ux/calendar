package cz.olda.doday.ui.layout

import androidx.compose.ui.unit.dp
import org.junit.Test
import kotlin.test.assertEquals

/**
 * A column sized for text has to grow with the text.
 *
 * Found on the phone at double text size: Agenda's time column is a fixed 56 dp, so "06:10"
 * wrapped to "06:1" and a lone "0" on the next line, and Day's hour gutter did the same to
 * "17:00". Both read as broken rather than as large.
 */
class ScaledWidthTest {

    private val base = 56.dp

    @Test fun atTheNormalTextSizeItIsTheWidthItWasGiven() {
        assertEquals(base, scaledWidth(base, fontScale = 1f))
    }

    @Test fun itGrowsWithTheText() {
        assertEquals(base * 1.5f, scaledWidth(base, fontScale = 1.5f))
        assertEquals(base * 2f, scaledWidth(base, fontScale = 2f))
    }

    /** Olda's phone is set to 0.9. Smaller text is no reason to make the column too tight. */
    @Test fun smallerTextDoesNotShrinkIt() {
        assertEquals(base, scaledWidth(base, fontScale = 0.9f))
    }

    /** However far a phone lets the text scale, the column must leave room for the event. */
    @Test fun itStopsGrowingSomewhere() {
        assertEquals(scaledWidth(base, fontScale = 2f), scaledWidth(base, fontScale = 10f))
    }
}
