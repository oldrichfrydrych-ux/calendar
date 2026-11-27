package cz.olda.doday.ui.month

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.layout.scaledWidth
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import java.time.LocalDate

/** The red a holiday's date wears. Not a calendar colour: it is not a calendar. */
private val HolidayRed = Color(0xFFC62828)
private val HolidayRedDark = Color(0xFFFF8A80)

/** How tall a cell is at the phone's own font size. Six of these is the grid. */
private val CellHeight = 58.dp

/** The circle the date number sits in, which is also the today marker. */
private val NumberSize = 30.dp

/**
 * How far the cell follows the font, below what [scaledWidth] would allow.
 *
 * Six rows at twice the height would leave the day list under the grid nothing at all, so the
 * cell grows by less than the text does. The number still has room not to be cut through.
 */
private const val MOST_SCALE = 1.4f

/**
 * One day in the month grid: its number, and a dot for each thing on it that is not routine.
 *
 * A free day is a cell with no dots. That is the whole screen — Olda opens it to see the days
 * ahead that are still his, and his routine would otherwise fill every one of them. Two things
 * therefore have to be visible beside the dots: an all-day commitment, which takes no hours and
 * so earns no dot but is not nothing, and a day that has already gone, which the header has
 * stopped counting and so must not read like a day still to come.
 */
@Composable
fun MonthCell(
    day: LocalDate,
    dots: List<CalendarColor>,
    mark: Boolean,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    spent: Boolean,
    holiday: Boolean,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current
    val scale = LocalDensity.current.fontScale.coerceAtMost(MOST_SCALE)

    Column(
        modifier = modifier
            .height(scaledWidth(CellHeight, scale))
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
                .size(scaledWidth(NumberSize, scale))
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
                    !inMonth || spent -> colors.textSecondary.copy(alpha = 0.5f)
                    holiday -> if (dark) HolidayRedDark else HolidayRed
                    else -> colors.text
                },
                maxLines = 1,
                modifier = if (holiday) Modifier.testTag("holiday-$day") else Modifier,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .then(if (spent) Modifier.testTag("spent-$day") else Modifier)
                // A spent day keeps its marks — he can still see what Tuesday held — but at the
                // weight of something already behind him.
                .alpha(if (spent) 0.4f else 1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A bar, not a dot: an all-day thing has no hour to sit at, and the dots beside it
            // are the screen's count of what does.
            if (mark) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 1.dp)
                        .width(10.dp)
                        .height(4.dp)
                        .testTag("mark-$day")
                        .clip(DoDayShape.capsule(4.dp))
                        .background(colors.textSecondary),
                )
            }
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
