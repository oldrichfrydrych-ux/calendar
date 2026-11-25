package cz.olda.doday.ui.day

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate

/**
 * The week the chosen day sits in, as seven pills.
 *
 * The chosen day's pill is accent-filled; today's is marked even when another day is chosen, so
 * Olda can always see how far he has wandered from it.
 */
@Composable
fun WeekStrip(
    week: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(DoDayShape.card)
            .background(colors.surface)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (date in week) {
            DayPill(
                date = date,
                chosen = date == selected,
                isToday = date == today,
                onClick = { onSelect(date) },
            )
        }
    }
}

@Composable
private fun DayPill(date: LocalDate, chosen: Boolean, isToday: Boolean, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    val background by animateColorAsState(
        targetValue = if (chosen) colors.accent else Color.Transparent,
        animationSpec = Motion.quick(),
        label = "day pill",
    )
    val text = when {
        chosen -> colors.onAccent
        isToday -> colors.accentText
        else -> colors.text
    }

    Column(
        modifier = Modifier
            .width(40.dp)
            .clip(DoDayShape.capsule(56.dp))
            .background(background)
            .clickable(onClick = onClick)
            .testTag("weekday-$date")
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        androidx.compose.material3.Text(
            text = DayFormats.weekdayShort(date),
            style = DoDayType.small,
            color = if (chosen) colors.onAccent else colors.textSecondary,
        )
        androidx.compose.material3.Text(
            text = DayFormats.dayOfMonth(date),
            style = DoDayType.body,
            color = text,
        )
    }
}
