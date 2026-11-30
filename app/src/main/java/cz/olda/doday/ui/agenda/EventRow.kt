package cz.olda.doday.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EventInstance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.icon.iconFor
import cz.olda.doday.ui.icon.vector
import cz.olda.doday.ui.layout.scaledWidth
import cz.olda.doday.ui.motion.EventSurface
import cz.olda.doday.ui.motion.eventKey
import cz.olda.doday.ui.motion.sharedEvent
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import java.time.LocalDate

/**
 * One event in Agenda: its time down the left, its title in a capsule in its calendar's colour.
 *
 * The time column is a fixed width in tabular figures, so a column of them lines up and the eye
 * can run down it without re-reading each one.
 */
@Composable
fun EventRow(
    instance: EventInstance,
    color: CalendarColor,
    day: LocalDate,
    onClick: () -> Unit,
    // Which screen this row is on. Agenda and Měsíc both draw rows, and either can be on the
    // screen beside Den's capsule for the same hour while one view replaces another; half of
    // the shared element's key is what keeps those drawings from being paired with each other.
    surface: EventSurface,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(DoDayShape.row)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(scaledWidth(56.dp, LocalDensity.current.fontScale)),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            if (instance.allDay || instance.firstDay < day) {
                Text(
                    text = stringResource(R.string.all_day),
                    style = DoDayType.timeSmall,
                    color = colors.textSecondary,
                )
            } else {
                Text(
                    text = DayFormats.time(instance.start.toLocalTime()),
                    style = DoDayType.time,
                    color = colors.text,
                )
                Text(
                    text = DayFormats.time(instance.end.toLocalTime()),
                    style = DoDayType.timeSmall,
                    color = colors.textSecondary,
                )
            }
        }

        Row(
            // The capsule alone is what travels to the event detail and back: the time column
            // beside it belongs to the list, and a box that included it would read as a
            // rectangle sliding about rather than this pill growing.
            modifier = Modifier
                .fillMaxWidth()
                .sharedEvent(
                    eventKey(surface, instance.eventId, instance.beginMillis, day.toEpochDay()),
                )
                .clip(DoDayShape.capsule(48.dp))
                .background(color.capsule(dark))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Only when the title says what the event is. Most rows have none, which is
                    // what makes the ones that do worth noticing.
                    iconFor(instance.title)?.let { icon ->
                        Icon(
                            imageVector = icon.vector,
                            // The title beside it already says what this is.
                            contentDescription = null,
                            tint = color.onCapsule(dark),
                            modifier = Modifier.size(16.dp).testTag("icon-${icon.name}"),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                Text(
                    text = instance.title.ifBlank { stringResource(R.string.event_no_title) },
                    style = DoDayType.body,
                    color = color.onCapsule(dark),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                }
                instance.location?.takeIf { it.isNotBlank() }?.let { place ->
                    Text(
                        text = place,
                        style = DoDayType.small,
                        color = color.onCapsule(dark),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

