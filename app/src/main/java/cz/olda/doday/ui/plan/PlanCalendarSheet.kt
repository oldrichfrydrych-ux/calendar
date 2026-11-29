package cz.olda.doday.ui.plan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.ui.common.Choice
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/**
 * The one question Plán asks, once: where do the things he plans go?
 *
 * Phase 3's rule is that choosing a calendar is the deliberate act that turns something into a
 * commitment, and the roadmap wants a week planned in five minutes. Both hold if the act happens
 * once rather than once per drop — so this appears on the first drop and never again, and lives
 * in Nastavení afterwards for when he changes his mind.
 *
 * The list is only calendars Do-day shows and can write to. A thing written into a calendar the
 * app cannot read would never appear on the grid he dropped it onto, and no goal's ring would
 * move — which is the second record this phase exists to avoid.
 */
@Composable
fun PlanCalendarSheet(
    visible: Boolean,
    calendars: List<DeviceCalendar>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("plan-calendar-scrim")
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } +
                fadeIn(Motion.quick()),
            exit = slideOutVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } +
                fadeOut(Motion.quick()),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan-calendar-sheet")
                    .clip(DoDayShape.sheet)
                    .background(colors.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.plan_calendar_title),
                    style = DoDayType.heading,
                    color = colors.text,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                )
                for (calendar in calendars) {
                    Choice(
                        text = calendar.name,
                        tag = "plan-calendar-${calendar.id}",
                    ) { onPick(calendar.id) }
                }
            }
        }
    }
}
