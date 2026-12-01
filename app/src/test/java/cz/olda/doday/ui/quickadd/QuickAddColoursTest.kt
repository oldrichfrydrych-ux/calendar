package cz.olda.doday.ui.quickadd

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recognised words, coloured where they were typed.
 *
 * `docs/design.md` → Motion: "Typing a quick-add · recognised words get a colour with a small
 * pop". Phase 3 built the chips under the line instead, which carry the tap that gives a word
 * back; the line itself stayed plain, and the carried-out note has said so since.
 *
 * Pure, and tested here rather than on the phone, because the hard part is arithmetic on
 * ranges that the parser wrote against a line that may already have been edited underneath it.
 */
class QuickAddColoursTest {

    private val accent = Color(0xFF5B4DD6)
    private val line = "zítra v 15 porada"

    /** 11..16 is "porada"; 0..4 is "zítra". */
    private fun styled(
        text: String = line,
        spans: List<QuickAddSpan> = listOf(QuickAddSpan(0..4, SpanKind.DAY)),
        popped: Set<IntRange> = emptySet(),
        pop: Float = 0f,
    ) = quickAddStyles(text, spans, accent, popped, pop)

    @Test fun theWholeLineIsStillThere() {
        assertEquals(line, styled().text)
    }

    @Test fun aRecognisedWordIsColoured() {
        val styles = styled().spanStyles
        assertEquals(1, styles.size)
        assertEquals(0, styles.single().start)
        assertEquals(5, styles.single().end)
        assertEquals(accent, styles.single().item.color)
    }

    @Test fun whatWasNotRecognisedIsLeftAlone() {
        assertTrue(styled(spans = emptyList()).spanStyles.isEmpty())
    }

    /**
     * The parser reads the line it was given; the field may have moved on since. A range that
     * no longer fits is dropped rather than thrown, because a crash while typing is the one
     * thing the capture box may never do.
     */
    @Test fun aRangePastTheEndOfTheTextIsDropped() {
        assertTrue(styled(text = "zít", spans = listOf(QuickAddSpan(0..4, SpanKind.DAY))).spanStyles.isEmpty())
        assertTrue(styled(text = "", spans = listOf(QuickAddSpan(0..0, SpanKind.TIME))).spanStyles.isEmpty())
        assertEquals("zít", styled(text = "zít", spans = listOf(QuickAddSpan(0..4, SpanKind.DAY))).text)
    }

    @Test fun aBackwardsOrEmptyRangeIsDropped() {
        assertTrue(styled(spans = listOf(QuickAddSpan(5..2, SpanKind.TIME))).spanStyles.isEmpty())
    }

    /** Two readings of the same characters would be two styles on one letter; the first wins. */
    @Test fun overlappingSpansAreTakenOnce() {
        val styles = styled(
            spans = listOf(QuickAddSpan(0..6, SpanKind.DAY), QuickAddSpan(4..9, SpanKind.TIME)),
        ).spanStyles
        assertEquals(1, styles.size)
        assertEquals(0, styles.single().start)
    }

    /** The pop: just arrived words are a little larger, and only those. */
    @Test fun onlyAFreshWordPops() {
        val fresh = styled(popped = setOf(0..4), pop = 1f).spanStyles.single().item
        val settled = styled(popped = emptySet(), pop = 1f).spanStyles.single().item
        assertEquals(1.06f, fresh.fontSize.value, 0.001f)
        assertTrue("a settled word should keep its size", settled.fontSize.value.isNaN())
    }

    @Test fun thePopIsOverWhenItIsOver() {
        val done = styled(popped = setOf(0..4), pop = 0f).spanStyles.single().item
        assertEquals(1f, done.fontSize.value, 0.001f)
    }
}
