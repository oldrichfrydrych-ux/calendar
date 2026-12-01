package cz.olda.doday.ui.theme

import androidx.annotation.FontRes
import cz.olda.doday.R

/**
 * The face Do-day is set in.
 *
 * **This is a trial, not a setting.** Olda asked to see Inter, IBM Plex Sans and Noto Sans on
 * his own day rather than in a specimen, so the four of them are bundled and the row in
 * Nastavení switches between them live. When he has picked one, the winner becomes the single
 * face in `docs/design.md` → Look, the other three files leave the APK, and this enum and its
 * row go with them.
 *
 * Each face carries its own weights, because the weights are the one thing that cannot be
 * copied across. The Option 2 scale asks for 700, 800 and 900, and those numbers were chosen
 * while looking at Nunito: it is rounded, its strokes are open, and it needs the weight to hold
 * a line together at 13sp. A grotesk drawn on the same numbers is a shout — the titles turn
 * into a headline and the meta lines stop being quiet. So the grotesks substitute 500/600/700,
 * which is the same three steps of contrast two notches down.
 *
 * Sizes, line heights, letter spacing and the tabular figures are identical for all four, so
 * the only thing that changes when the row is switched is the typeface itself.
 */
enum class FontChoice(
    @FontRes val file: Int,
    /** What this face uses where the scale asks for 700. */
    private val quiet: Int,
    /** …for 800. */
    private val solid: Int,
    /** …for 900. */
    private val loud: Int,
) {
    /** The face the app has worn since Phase 0, and the one the others are being judged against. */
    NUNITO(R.font.nunito, quiet = 700, solid = 800, loud = 900),
    INTER(R.font.inter, quiet = 500, solid = 600, loud = 700),
    PLEX(R.font.ibmplexsans, quiet = 500, solid = 600, loud = 700),
    NOTO(R.font.notosans, quiet = 500, solid = 600, loud = 700),
    ;

    /**
     * This face's weight where the scale asks for [design].
     *
     * The three the named styles use are mapped deliberately; anything else — the few weights
     * the Material `Typography` slots below them ask for — is scaled by the same distance, so a
     * stray `Text` lands in the same register as the app around it.
     */
    fun weightFor(design: Int): Int = when (design) {
        700 -> quiet
        800 -> solid
        900 -> loud
        else -> (design - (900 - loud)).coerceIn(100, 1000)
    }
}
