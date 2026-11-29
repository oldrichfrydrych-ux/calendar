package cz.olda.doday.ui.day

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.layout.ThumbWide
import cz.olda.doday.ui.layout.touchTarget
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDateTime

/** A suggestion as a thing on a grid: which goal, when, and for how long. */
data class Ghost(
    val goalId: String,
    val title: String,
    val at: LocalDateTime,
    val lengthMinutes: Int,
)

/**
 * The suggestion sitting in the gap it would fill.
 *
 * Dashed rather than solid, because it is not his yet — the + is what makes it an event, and
 * tapping the body does nothing, since there is no event there to open.
 *
 * The Motion table's "Accept a suggestion" row, owed since the table was written: the capsule
 * fills from the + outwards and its dashed border turns solid. The fill is a flourish and never
 * a gate — the write goes out on the tap, not when the animation lands.
 */
@Composable
fun GhostCapsule(
    ghost: Ghost,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    var taken by remember(ghost.goalId, ghost.at) { mutableStateOf(false) }
    val filled by animateFloatAsState(
        targetValue = if (taken) 1f else 0f,
        animationSpec = Motion.move(),
        label = "ghost-fill",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ghost-${ghost.goalId}")
            .clip(DoDayShape.capsule(40.dp))
            .filling(colors.accent, filled)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = ghost.title + " · " + DayFormats.time(ghost.at.toLocalTime()),
            style = DoDayType.small,
            color = colors.accentText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // A thumb's worth of room around each, with the circle inside still drawn at 24 dp: the
        // capsule is only as tall as the thing is long, so what grows is what answers a finger.
        Box(
            modifier = Modifier
                .testTag("ghost-dismiss-${ghost.goalId}")
                .touchTarget()
                .clip(DoDayShape.chip)
                .clickable(role = Role.Button, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.ghost_dismiss),
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Box(
            modifier = Modifier
                .testTag("ghost-accept-${ghost.goalId}")
                .touchTarget()
                // Once. The offer does not go until the provider has reported the event, and
                // two taps in that gap wrote two.
                .clickable(role = Role.Button, enabled = !taken) {
                    taken = true
                    onAccept()
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(DoDayShape.chip)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.ghost_accept),
                    tint = colors.onAccent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * A dashed outline that fills from its right-hand end — where the + is — as it is accepted,
 * the border going solid with it.
 */
private fun Modifier.filling(
    color: androidx.compose.ui.graphics.Color,
    filled: Float,
): Modifier = drawBehind {
    val stroke = 1.5.dp.toPx()
    val radius = CornerRadius(14.dp.toPx())
    drawRoundRect(color = color.copy(alpha = 0.07f), cornerRadius = radius)
    if (filled > 0f) {
        val wide = size.width * filled
        drawRoundRect(
            color = color.copy(alpha = 0.35f),
            topLeft = Offset(size.width - wide, 0f),
            size = Size(wide, size.height),
            cornerRadius = radius,
        )
    }
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = radius,
        style = Stroke(
            width = stroke,
            // Solid once it is his: the dashes are what say "not yet".
            pathEffect = if (filled >= 1f) null else PathEffect.dashPathEffect(
                floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
            ),
        ),
    )
}
