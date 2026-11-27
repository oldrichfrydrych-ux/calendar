package cz.olda.doday.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.theme.LocalDoDayColors

/** How big a tab's glyph is drawn. */
private val IconSize = 22.dp

/**
 * One tab's icon: outlined at rest, filled when chosen, and moving in its own way when tapped.
 *
 * Two drawings of the same glyph, stacked and crossfading, because Material says a navigation
 * icon fills when it is the live one and `material-icons-extended` ships both variants. Each is
 * left out of the tree entirely once its share is spent, exactly as the label beside it is:
 * that keeps the semantics clean and lets a test ask which drawing is on screen.
 *
 * [progress] is a lambda, not a value, and every number derived from it is worked out inside the
 * `graphicsLayer` block. That block runs when the icon draws rather than when it composes, so
 * the Playful spring ticking thirty times under a finger costs thirty draws of one glyph instead
 * of thirty recompositions of the tab around it. The pill above does the same with its offset,
 * for the same reason.
 *
 * [fill] stays an ordinary value: it changes only with selection, on Quick, and the two branches
 * below have to decide in composition which drawings exist at all.
 */
@Composable
fun TabIcon(destination: Destination, fill: Float, progress: () -> Float) {
    val colors = LocalDoDayColors.current

    Box(
        modifier = Modifier
            .size(IconSize)
            .graphicsLayer {
                val at = progress()
                val transform = flourishAt(destination.flourish, at)
                val pop = popAt(progress = at, fill = fill)
                rotationX = transform.rotationX
                rotationZ = transform.rotationZ
                scaleX = transform.scaleX * pop
                scaleY = transform.scaleY * pop
                // `GraphicsLayerScope` is its own `Density`, so the lift converts here rather
                // than being read from the composition.
                translationY = transform.liftDp.dp.toPx()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (fill < 0.99f) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("icon-${destination.name}-outlined")
                    .alpha(1f - fill),
            )
        }
        if (fill > 0.01f) {
            Icon(
                imageVector = destination.iconSelected,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("icon-${destination.name}-filled")
                    .alpha(fill),
            )
        }
    }
}
