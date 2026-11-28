package cz.olda.doday.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.nearestColor
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme

/**
 * One calendar in the Settings sheet: whether Do-day shows it, and what colour it wears.
 *
 * The whole row is the switch, rather than a small checkbox at one end — it is the only thing
 * the row does, and a wide target is easier to hit than a 24 dp square. The swatch at the right
 * is its own target, because tapping a colour should not also turn the calendar off.
 */
@Composable
fun CalendarRow(
    calendar: DeviceCalendar,
    color: CalendarColor?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onExpand: () -> Unit,
    onPickColor: (CalendarColor) -> Unit,
    routine: Boolean,
    onToggleRoutine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current
    val shown = color != null

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar-${calendar.id}")
                .clip(DoDayShape.row)
                .clickable(role = Role.Checkbox, onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tick(on = shown)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = calendar.name,
                    style = DoDayType.body,
                    color = if (shown) colors.text else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (calendar.writable) calendar.account
                    else calendar.account + " · " + stringResource(R.string.settings_read_only),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Only for a calendar that is on: marking a hidden one as routine decides nothing.
            if (shown) {
                RoutineChip(on = routine, onClick = onToggleRoutine, calendarId = calendar.id)
            }

            Swatch(
                // A calendar Do-day does not show has no colour yet, so the swatch previews the
                // one it would get, faint — not a confident green that means nothing.
                color = (color ?: nearestColor(calendar.color)).capsule(dark)
                    .copy(alpha = if (shown) 1f else 0.3f),
                selected = false,
                modifier = Modifier
                    .testTag("calendar-color-${calendar.id}")
                    .clickable(role = Role.Button, onClick = onExpand),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeIn(Motion.quick()),
            exit = shrinkVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeOut(Motion.quick()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 48.dp, end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (choice in CalendarColor.entries) {
                    Swatch(
                        color = choice.capsule(dark),
                        selected = choice == color,
                        modifier = Modifier
                            .testTag("color-${choice.name}")
                            .clickable(role = Role.Button) { onPickColor(choice) },
                    )
                }
            }
        }
    }
}

/** A round sample of a calendar colour, ringed when it is the one in use. */
@Composable
private fun Swatch(
    color: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (selected) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier),
    )
}

/**
 * The tick that says Do-day shows this calendar. Filled when on, an empty ring when off.
 *
 * Shared with the Svátky rows in the sheet, which ask the same yes-or-no question.
 */
@Composable
internal fun Tick(on: Boolean) {
    val colors = LocalDoDayColors.current
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (on) colors.accent else colors.surface)
            .border(if (on) 0.dp else 2.dp, colors.hairline, CircleShape)
            .width(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (on) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * "Rutina" — whether this calendar's events are the ones a free day is allowed to contain.
 *
 * A word rather than another tick, because what it does is not obvious from a shape, and it is
 * the one control in the sheet that changes a number on another screen.
 */
@Composable
private fun RoutineChip(on: Boolean, onClick: () -> Unit, calendarId: Long) {
    val colors = LocalDoDayColors.current
    Text(
        text = stringResource(R.string.settings_routine),
        style = DoDayType.small,
        color = if (on) colors.accentText else colors.textSecondary,
        modifier = Modifier
            .testTag("calendar-routine-$calendarId")
            .clip(DoDayShape.chip)
            .background(if (on) colors.accentSoft else Color.Transparent)
            .border(if (on) 0.dp else 1.dp, colors.hairline, DoDayShape.chip)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
