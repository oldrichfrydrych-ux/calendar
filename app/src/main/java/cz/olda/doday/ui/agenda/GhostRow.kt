package cz.olda.doday.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/** The gutter Agenda's rows keep for the time, so a ghost lines up with the events around it. */
private val TimeWidth = 56.dp

/**
 * A suggestion as an Agenda row, sitting in the day it belongs to and in time order among the
 * events of that day.
 *
 * A row rather than Den's capsule, because Agenda is a list — but the same offer underneath, and
 * the same + that makes it an event. Dashed, because it is not his until he takes it.
 */
@Composable
fun GhostRow(
    ghost: Ghost,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("agenda-ghost-${ghost.goalId}")
            .padding(vertical = 3.dp)
            .clip(DoDayShape.row)
            .dashed(colors.accent)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = DayFormats.time(ghost.at.toLocalTime()),
            style = DoDayType.timeSmall,
            color = colors.textSecondary,
            modifier = Modifier.width(TimeWidth),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ghost.title,
                style = DoDayType.body,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.agenda_ghost_from_inbox),
                style = DoDayType.small,
                color = colors.textSecondary,
            )
        }
        // A thumb's worth of room around each; the circles inside stay the 28 dp they were.
        Box(
            modifier = Modifier
                .testTag("agenda-ghost-dismiss-${ghost.goalId}")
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
                .testTag("agenda-ghost-accept-${ghost.goalId}")
                .touchTarget()
                .clickable(role = Role.Button, onClick = onAccept),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(DoDayShape.chip)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.ghost_accept),
                    tint = colors.onAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** The same dashed outline Den's ghost wears, so the two read as the same kind of thing. */
private fun Modifier.dashed(color: androidx.compose.ui.graphics.Color): Modifier = drawBehind {
    val stroke = 1.5.dp.toPx()
    val radius = CornerRadius(18.dp.toPx())
    drawRoundRect(color = color.copy(alpha = 0.06f), cornerRadius = radius)
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = radius,
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        ),
    )
}
