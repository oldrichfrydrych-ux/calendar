package cz.olda.doday.ui.month

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import java.time.LocalDate

/** The red a holiday's date wears. Not a calendar colour: it is not a calendar. */
private val HolidayRed = Color(0xFFC62828)
private val HolidayRedDark = Color(0xFFFF8A80)

/**
 * One day in the month grid: its number, and a dot for each thing on it that is not routine.
 *
 * A free day is a cell with no dots. That is the whole screen — Olda opens it to see the days
 * ahead that are still his, and his routine would otherwise fill every one of them.
 */
@Composable
fun MonthCell(
    day: LocalDate,
    dots: List<CalendarColor>,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    holiday: Boolean,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current

    Column(
        modifier = modifier
            .aspectRatio(0.9f)
            .testTag("cell-$day")
            .clip(CircleShape)
            .then(
                if (isSelected) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier,
            )
            .clickable(role = Role.Button) { onSelect(day) }
            .semantics { selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .then(if (isToday) Modifier.testTag("today-$day") else Modifier)
                .clip(CircleShape)
                .background(if (isToday) colors.accent else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = DayFormats.dayOfMonth(day),
                style = DoDayType.small,
                color = when {
                    isToday -> colors.onAccent
                    !inMonth -> colors.textSecondary.copy(alpha = 0.5f)
                    holiday -> if (dark) HolidayRedDark else HolidayRed
                    else -> colors.text
                },
                modifier = if (holiday) Modifier.testTag("holiday-$day") else Modifier,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            dots.forEachIndexed { index, dot ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 1.dp)
                        .size(5.dp)
                        .testTag("dot-$day-$index")
                        .clip(CircleShape)
                        .background(dot.strong(dark)),
                )
            }
        }
    }
}
