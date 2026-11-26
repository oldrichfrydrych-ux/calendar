package cz.olda.doday.ui.layout

import androidx.compose.ui.unit.Dp

/** Past this the column would take more of the screen than the event it is labelling. */
private const val WIDEST_SCALE = 2f

/**
 * A fixed column that holds text, widened for whatever text size the phone is set to.
 *
 * Agenda's times and Day's hour labels sit in columns of a known width, and a width in dp does
 * not know about sp. At double text size "06:10" wrapped to "06:1" with a lone "0" underneath,
 * which reads as broken rather than as large.
 *
 * It never goes below [base]: a phone set to smaller text is not a reason to make a column so
 * tight that the next thing to widen breaks it.
 */
fun scaledWidth(base: Dp, fontScale: Float): Dp = base * fontScale.coerceIn(1f, WIDEST_SCALE)
