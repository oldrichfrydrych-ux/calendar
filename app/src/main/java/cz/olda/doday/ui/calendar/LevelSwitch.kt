package cz.olda.doday.ui.calendar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import kotlin.math.roundToInt

private val SwitchHeight = 36.dp
private val Inset = 3.dp

/**
 * Den · Týden · Měsíc, with the chosen one carrying a pill.
 *
 * Built by hand rather than from Material's segmented button, which does not look like the rest
 * of this app; the pill slides on the Move spring the way the bottom bar's does, so the two
 * switches in the app move the same way.
 */
@Composable
fun LevelSwitch(
    level: CalendarLevel,
    onPick: (CalendarLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val levels = CalendarLevel.entries
    val position by animateFloatAsState(
        targetValue = levels.indexOf(level).toFloat(),
        animationSpec = Motion.move(),
        label = "level pill",
    )

    BoxWithConstraints(
        modifier = modifier
            .height(SwitchHeight)
            .clip(DoDayShape.capsule(SwitchHeight))
            .background(colors.surface),
    ) {
        val segment = maxWidth / levels.size
        val segmentPx = with(LocalDensity.current) { segment.toPx() }

        Box(
            modifier = Modifier
                .offset { IntOffset((segmentPx * position).roundToInt(), 0) }
                .padding(vertical = Inset)
                .width(segment)
                .fillMaxHeight()
                .background(colors.accentSoft, DoDayShape.capsule(SwitchHeight - Inset * 2)),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            levels.forEach { entry ->
                val chosen = entry == level
                Box(
                    modifier = Modifier
                        .width(segment)
                        .fillMaxHeight()
                        .testTag("level-${entry.name}")
                        // Inset and clipped before the click, so the ripple is the pill's shape.
                        .padding(vertical = Inset)
                        .clip(DoDayShape.capsule(SwitchHeight - Inset * 2))
                        .selectable(selected = chosen, role = Role.Tab) { onPick(entry) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(entry.labelRes),
                        style = DoDayType.small,
                        color = if (chosen) colors.accentText else colors.textSecondary,
                    )
                }
            }
        }
    }
}
