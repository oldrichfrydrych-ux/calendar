package cz.olda.doday.ui.layout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import cz.olda.doday.ui.theme.DoDayShape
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

/**
 * A control wrapped in a thumb's worth of room, with the tap on the room.
 *
 * [touchTarget] alone is not enough for a control that paints itself — a chip with a background,
 * a coloured circle, a word in a border. Put the reservation in the same chain as the paint and
 * the paint grows with it, which is the anti-goal; so the room needs a box of its own, and the
 * box is where the tap and the test tag belong. Six controls needed exactly that, so it lives
 * here once rather than six times.
 *
 * [tag] goes on the room, because the room is what a finger and a test both aim at.
 */
@Composable
fun ThumbTarget(
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .testTag(tag)
            .touchTarget()
            .clip(DoDayShape.chip)
            .clickable(role = role, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}
