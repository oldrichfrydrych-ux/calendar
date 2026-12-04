package cz.olda.doday.ui.editor

import cz.olda.doday.ui.quickadd.SpanKind
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * How long a captured line says it needs — and when it says nothing at all.
 *
 * The quick-add parser gives every line an end, because an event has to have one: a line with no
 * length lasts an hour. A line captured into the Inbox is not an event, and that hour is the
 * parser's assumption rather than something Olda typed. Carried into the Inbox it came back as
 * "1 h 0 min" on the row, which reads exactly like a fact — and he would have to correct a
 * number he never gave.
 *
 * Zero is what the task app already means by "no duration", so the two sides agree: an item
 * whose length nobody stated carries none, and `plannables` is where an hour is assumed, once,
 * for the one thing that needs a number.
 */
class CapturedLengthTest {

    private val now = LocalDateTime.of(2026, 12, 4, 9, 20)
    private val prefill = LocalDateTime.of(2026, 12, 4, 10, 0)

    private fun captureOf(line: String) =
        EditorState(prefill = prefill, now = now).apply { retype(line) }.captured()

    @Test fun aLineThatSaysNothingAboutItsLengthCarriesNone() {
        assertEquals(0, captureOf("koupit kolo").lengthMinutes)
    }

    @Test fun aLineThatSaysHowLongKeepsIt() {
        val captured = captureOf("koupit kolo na 90 min")

        assertEquals(90, captured.lengthMinutes)
    }

    @Test fun aLineWithARangeKeepsTheLengthTheRangeMakes() {
        assertEquals(120, captureOf("zubař 14-16").lengthMinutes)
    }

    /** The day stays a wish whether or not a length came with it. */
    @Test fun aLineWithADayStillWishesForIt() {
        val captured = captureOf("zubař zítra")

        assertEquals(0, captured.lengthMinutes)
        assertEquals(LocalDateTime.of(2026, 12, 5, 10, 0), captured.wishedFor)
    }

    /** A length on its own is not a day: the parser's own rule, and the capture follows it. */
    @Test fun aLengthAloneLeavesTheDayUnwished() {
        assertEquals(null, captureOf("koupit kolo na 30 min").wishedFor)
        assertEquals(SpanKind.LENGTH, EditorState(prefill = prefill, now = now)
            .apply { retype("koupit kolo na 30 min") }.spans.single().kind)
    }
}
