package cz.olda.doday.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.layout.scaledWidth
import cz.olda.doday.ui.motion.dayKey
import cz.olda.doday.ui.motion.sharedDay
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import java.time.LocalDate
import kotlin.math.roundToInt

/** How tall one day's band is at the phone's own font size. Two lanes of event fit inside it. */
val BandHeight = 34.dp

/** The column on the left holding the weekday and the date. */
internal val LabelWidth = 44.dp

/**
 * A slot of its own for the all-day marks, the same width on every band whether there are marks
 * or not.
 *
 * Wide enough for two 6 dp dots. Measured out of the band rather than taken from the time track
 * because the whole point of seven stacked bands is reading a free evening straight down a
 * column: when the marks shared the track's space, the one day with a birthday on it drew its
 * evening half an hour later than the six days above and below it.
 */
internal val MarksWidth = 18.dp

/**
 * One day of the week as a horizontal band: time runs left to right across the window.
 *
 * Seven of these stacked is the whole week, and the gaps between the blocks are the point of
 * the screen — that is where Olda's free evening is.
 *
 * Blocks are placed by a `Layout` from their fractions, so the band measures once however many
 * events the day holds.
 */
@Composable
fun DayBand(
    day: LocalDate,
    blocks: List<BandBlock>,
    marks: List<EventInstance>,
    colorOf: (EventInstance) -> CalendarColor,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    /** Where this band's own time track ended up, in root coordinates. */
    onTrackPlaced: (Rect) -> Unit = {},
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current
    val isToday = day == today
    val scale = LocalDensity.current.fontScale
    // Two lines of label need the whole band at the phone's own font size and more than it at
    // any larger one, and the Row's height is a hard constraint: fixed, the date under the
    // weekday was sliced through the middle on Olda's largest font.
    val bandHeight = scaledWidth(BandHeight, scale)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(bandHeight)
            .testTag("band-$day")
            .clip(DoDayShape.row)
            .clickable(role = Role.Button) { onOpenDay(day) }
            // The band and Den's header are the same day to Compose, so the band opens into
            // the day's grid rather than being replaced by it.
            .sharedDay(dayKey(day.toEpochDay())),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(scaledWidth(LabelWidth, scale)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = DayFormats.weekdayShort(day),
                style = DoDayType.small,
                color = colors.textSecondary,
            )
            Text(
                text = DayFormats.dayOfMonth(day),
                style = DoDayType.small,
                color = if (isToday) colors.accentText else colors.text,
            )
        }

        // All-day events have no place along the axis, so they sit before it as a dot. Drawn as
        // a block they would fill the band and hide the day's actual shape. The slot is there
        // on every band, marks or none, so the tracks beside it all start at the same x.
        Row(
            modifier = Modifier.width(MarksWidth),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            marks.take(2).forEach { mark ->
                Box(
                    modifier = Modifier
                        .padding(start = 1.dp, end = 2.dp)
                        .size(6.dp)
                        .testTag("mark-${mark.eventId}")
                        .clip(CircleShape)
                        .background(colorOf(mark).strong(dark)),
                )
            }
        }

        Layout(
            content = {
                blocks.forEach { block ->
                    Box(
                        modifier = Modifier
                            .testTag("block-${block.instance.eventId}")
                            .clip(DoDayShape.capsule(bandHeight / 2))
                            .background(colorOf(block.instance).capsule(dark)),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                // Reported before its own padding, so the whole height of the band answers a
                // dropped +: measured after it, the top and bottom eighth of every band refused
                // one with nothing on screen to say why. The track starts after the label and
                // the marks slot, and both grow with the font, so where it is can only be
                // reported rather than worked out from outside.
                .onGloballyPositioned { onTrackPlaced(it.boundsInRoot()) }
                .padding(vertical = 4.dp)
                .background(colors.surface, DoDayShape.capsule(bandHeight)),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val placeables = measurables.mapIndexed { index, measurable ->
                val block = blocks[index]
                val lane = height / block.lanes
                val left = (block.start * width).roundToInt()
                val right = (block.end * width).roundToInt()
                // Exact constraints, not a maximum: the block is an empty Box, and a Box asked
                // for a size between nothing and something takes nothing, which is how seven
                // bands came up blank on Olda's phone while every test still passed.
                val blockWidth = (right - left).coerceAtLeast(2)
                val blockHeight = (lane - 2).coerceAtLeast(1)
                measurable.measure(
                    Constraints.fixed(blockWidth, blockHeight),
                ) to (left to lane * block.lane)
            }
            layout(width, height) {
                placeables.forEach { (placeable, at) -> placeable.place(at.first, at.second) }
            }
        }
    }
}
