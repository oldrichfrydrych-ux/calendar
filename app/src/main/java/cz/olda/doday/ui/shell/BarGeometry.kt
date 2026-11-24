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
