package cz.olda.doday.ui.quickadd

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

/** How much larger a word is at the top of its pop. `docs/design.md` → Motion says 106 %. */
private const val POP = 0.06f

/**
 * The line as it should be drawn: the recognised words in [colour], the rest as typed.
 *
 * `docs/design.md` → Motion has asked for this since Phase 0 — "recognised words get a colour
 * with a small pop" — and Phase 3 built the chips under the line instead. The chips carry the
 * tap that gives a word back, and keep it: inside an editable line a tap belongs to the cursor.
 * This is the other half, the one that says what was understood where it was typed.
 *
 * Pure, and forgiving by design. The spans were read from the line as it was a moment ago and
 * the field may have moved on since, so a range that no longer fits the text is dropped rather
 * than thrown: a crash while typing is the one thing a capture box may never do.
 *
 * @param popped the ranges that have only just been recognised, which are the ones that pop.
 * @param pop where that pop is, from 0 at rest to 1 at its largest.
 */
fun quickAddStyles(
    text: String,
    spans: List<QuickAddSpan>,
    colour: Color,
    popped: Set<IntRange> = emptySet(),
    pop: Float = 0f,
): AnnotatedString = AnnotatedString.Builder(text).apply {
    val taken = mutableListOf<IntRange>()
    for (span in spans) {
        val range = span.range
        if (range.isEmpty() || range.first < 0 || range.last >= text.length) continue
        if (taken.any { it.first <= range.last && range.first <= it.last }) continue
        taken += range
        addStyle(
            style = SpanStyle(
                color = colour,
                fontSize = if (range in popped) (1f + POP * pop).em else TextUnit.Unspecified,
            ),
            start = range.first,
            end = range.last + 1,
        )
    }
}.toAnnotatedString()
