package cz.olda.doday.ui.layout

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Android's own minimum for anything a finger is meant to hit. */
val ThumbWide: Dp = 48.dp

/**
 * Reserve a thumb's worth of room around a control, without changing what it draws.
 *
 * Goes *outside* the `size` that paints the circle or the icon's background and outside the
 * `clickable`, so the drawn thing keeps its own size and only the box that answers a finger
 * grows. Plán's arrows were 40 dp and the ghosts' accept and dismiss 24, which are the taps that
 * miss with the phone in one hand — and growing the paint instead would have been the spec's
 * anti-goal, a target that changes the look to buy its room.
 *
 * In dp rather than following the font: a thumb is the same size whatever text size he has set,
 * so this neither grows with it nor shrinks below it.
 */
fun Modifier.touchTarget(): Modifier = sizeIn(minWidth = ThumbWide, minHeight = ThumbWide)
