package cz.olda.doday.ui.shell

import androidx.compose.ui.unit.Dp

/**
 * How the floating bar divides its width between the tabs, and where the pill sits.
 *
 * Pulled out of the composable because it is the one piece of arithmetic in the bar that can be
 * wrong without looking wrong: a pill half a tab off reads as a design choice until someone
 * measures it.
 *
 * @param narrow the width of a tab that is not chosen: its icon, and nothing else.
 * @param wide the width of the chosen tab, which also has to hold a word.
 */
internal data class BarGeometry(val narrow: Dp, val wide: Dp) {

    /**
     * A tab's width for how chosen it is: 0 for a tab at rest, 1 for the chosen one, and the
     * values between while the choice moves.
     */
    fun widthOf(share: Float): Dp = narrow + (wide - narrow) * share

    /**
     * Where the pill's left edge goes for a position in tab indices, whole or fractional.
     *
     * It is simply the position in narrow widths, and that is exact rather than approximate:
     * when tab i is chosen, every tab before it is narrow, so tab i starts at i narrow widths.
     */
    fun pillLeft(position: Float): Dp = narrow * position

    /**
     * Part way from this geometry to [other]: 0 is this one, 1 is that one.
     *
     * The bar folds its labels away rather than dropping them, so the width has to be measured
     * mid-fold. Interpolating both widths keeps every promise the geometry makes at either
     * end: the four tabs still add up to exactly the bar, and the pill still starts at the
     * chosen tab's left edge, because every tab before it is still a narrow one.
     */
    fun towards(other: BarGeometry, t: Float): BarGeometry = BarGeometry(
        narrow = narrow + (other.narrow - narrow) * t,
        wide = wide + (other.wide - wide) * t,
    )
}

/**
 * Splits [total] between [tabCount] tabs.
 *
 * With labels, one tab is wide and the rest are [narrowTab]. Without them there is nothing to
 * make room for, so every tab is an equal share and [BarGeometry.widthOf] stops varying — the
 * same arithmetic, with the difference between narrow and wide gone to zero.
 */
internal fun barGeometry(total: Dp, tabCount: Int, narrowTab: Dp, labelled: Boolean): BarGeometry {
    if (!labelled) {
        val equal = total / tabCount
        return BarGeometry(narrow = equal, wide = equal)
    }
    val narrow = narrowTab
    val wide = (total - narrow * (tabCount - 1)).coerceAtLeast(narrow)
    return BarGeometry(narrow = narrow, wide = wide)
}

/**
 * Past this text size the labels come off altogether.
 *
 * At twice the normal size "Kalendář" no longer fits the pill and renders as "Kale...", which
 * tells the reader less than the icon does. Dropping the word is the honest answer; capping how
 * far it scales would not be, since someone who asked for text that large meant it.
 */
private const val MAX_LABEL_FONT_SCALE = 1.5f

/**
 * Whether the bar has room for a word beside the icon.
 *
 * Both reasons to go without end here, so there is one narrow bar rather than two: the text is
 * too big for the word to fit, or Olda is scrolling and the day wants the room more than the
 * bar does.
 */
internal fun barShowsLabels(fontScale: Float, slim: Boolean): Boolean =
    !slim && fontScale <= MAX_LABEL_FONT_SCALE
