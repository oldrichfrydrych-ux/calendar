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

/**
 * How far text follows the phone's text size on a screen that has to fit and cannot scroll.
 *
 * Olda's call on 29 November, when the choice was this or making Plán scroll: he kept the day
 * whole. Above 140 % the text on such a screen stops growing with the setting, because a day
 * whose hours have grown over each other is not a day he can read, and a day that no longer fits
 * is a day with hours he cannot drop on.
 *
 * It is the house answer, not a local trick: Měsíc's cells have followed it since Phase 2 and
 * Plán's hour labels follow it now. A screen that *can* grow — Agenda, the editor — should grow
 * instead, and use [scaledWidth] for any column of a fixed width.
 */
const val MOST_FONT_SCALE = 1.4f
