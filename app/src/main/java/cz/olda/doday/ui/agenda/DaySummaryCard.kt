package cz.olda.doday.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import kotlin.math.roundToInt

/** How tall the bar under the words is. A shape, not a timetable: the hours are elsewhere. */
private val BarHeight = 8.dp

/** The now tick, wide enough to find and narrow enough not to be mistaken for an event. */
private val TickWidth = 2.dp

/**
 * Today in one line and one bar: how much is on, how much is left, and where it all sits.
 *
 * The mockup has carried this card since the start and the app never drew it — the Dnes widget
 * on the home screen was working these very numbers out and showing them while the screen it is
 * a window onto said nothing. Under the "Dnes" header rather than pinned to the top of the
 * list, because that is where the mockup has it and because it is about today, which is one day
 * in a list that reaches a month back.
 *
 * The bar is the day's own events placed exactly as a week band places them, drawn short and
 * without hours: the question it answers is "how is today shaped", and a reader who wants the
 * times reads the rows under it.
 */
@Composable
fun DaySummaryCard(
    summary: DaySummary,
    colorOf: (EventInstance) -> CalendarColor,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("summary-card")
            .clip(DoDayShape.card)
            .background(colors.accentSoft)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            // One thing to a reader and one thing to a screen reader: "3 události, 12 h volno"
            // said once beats two labels read out of a card that is not tappable anyway.
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = eventsSaying(summary.events),
                style = DoDayType.small,
                color = colors.ink,
                modifier = Modifier.testTag("summary-events"),
            )
            // Tasks belong between these two and are not here: the count would be nought every
            // day until Agenda grows task rows, and a number that is always nought says less
            // than a gap does. See `DaySummary`.
            Text(
                text = stringResource(R.string.day_free_hours, summary.freeMinutes / 60),
                style = DoDayType.small,
                color = colors.accentText,
                modifier = Modifier.testTag("summary-free"),
            )
        }

        Layout(
            content = {
                summary.blocks.forEach { block ->
                    Box(
                        modifier = Modifier
                            .testTag("summary-block-${block.instance.eventId}")
                            .clip(DoDayShape.capsule(BarHeight))
                            .background(colorOf(block.instance).strong(dark)),
                    )
                }
                if (summary.nowFraction != null) {
                    Box(
                        modifier = Modifier
                            .testTag("summary-now")
                            .clip(DoDayShape.capsule(BarHeight))
                            .background(colors.accent),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().height(BarHeight).testTag("summary-bar"),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val tickWidth = TickWidth.roundToPx()
            val placeables = measurables.mapIndexed { index, measurable ->
                if (index < summary.blocks.size) {
                    val block = summary.blocks[index]
                    val left = (block.start * width).roundToInt()
                    val right = (block.end * width).roundToInt()
                    // Exact constraints, never a maximum: an empty Box offered a range takes
                    // nothing, which is how a bar of events draws as a bar of nothing.
                    measurable.measure(
                        Constraints.fixed((right - left).coerceAtLeast(2), height),
                    ) to left
                } else {
                    // Centred on the minute rather than starting at it, and kept inside the
                    // bar at both ends, so ten at night is a tick at the end and not half a
                    // tick past it.
                    val at = (summary.nowFraction!! * width).roundToInt()
                    measurable.measure(Constraints.fixed(tickWidth, height)) to
                        (at - tickWidth / 2).coerceIn(0, (width - tickWidth).coerceAtLeast(0))
                }
            }
            layout(width, height) {
                placeables.forEach { (placeable, left) -> placeable.place(left, 0) }
            }
        }
    }
}

/** "1 událost", "3 události", "0 událostí" — the same three words the Dnes widget says. */
@Composable
private fun eventsSaying(count: Int): String = stringResource(
    when (czechCount(count)) {
        CzechCount.ONE -> R.string.events_count_one
        CzechCount.FEW -> R.string.events_count_few
        CzechCount.MANY -> R.string.events_count_many
    },
    count,
)
