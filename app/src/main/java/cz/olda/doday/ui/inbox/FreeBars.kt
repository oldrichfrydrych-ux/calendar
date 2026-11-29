package cz.olda.doday.ui.inbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate

/** How tall the fullest day's bar is; every other day is a share of it. */
private val BarHeight = 44.dp

/** Visible even for a day with nothing left, so the week reads as seven days, not five. */
private const val SHORTEST = 0.06f

/**
 * Free time across the week, one bar per day.
 *
 * Scaled to the fullest day rather than to the window, because the question Olda asks of this is
 * "which day this week" and not "how much of a day" — the shape of the week is the answer, and a
 * week of evenings scaled against sixteen hours would be seven identical stubs.
 *
 * Not tappable. Tapping a day belongs to Týden, and a bar that looked like a button but opened
 * nothing would be worse than a bar that plainly is not one.
 */
@Composable
fun FreeBars(
    days: List<LocalDate>,
    minutesOf: (LocalDate) -> Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val fullest = days.maxOfOrNull(minutesOf)?.coerceAtLeast(1) ?: 1

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (day in days) {
            val share = (minutesOf(day).toFloat() / fullest).coerceIn(SHORTEST, 1f)
            // Move, because the week rolling over at midnight changes every bar at once and a
            // column of numbers snapping to new heights looks like a glitch rather than a day
            // passing.
            val grown by animateFloatAsState(share, Motion.move(), label = "bar")

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier.testTag("bar-$day").fillMaxWidth().height(BarHeight),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BarHeight)
                            // Scale rather than height: the row's own measure never changes, so
                            // a week rolling over does not re-lay out the screen every frame.
                            .graphicsLayer {
                                scaleY = grown
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.accentSoft),
                    )
                }
                Text(
                    text = DayFormats.weekdayShort(day),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/** The heading and the bars, which is the whole top of the Inbox. */
@Composable
fun FreeWeek(
    days: List<LocalDate>,
    minutesOf: (LocalDate) -> Int,
    heading: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = heading,
            style = DoDayType.heading,
            color = colors.text,
            modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
        )
        FreeBars(days = days, minutesOf = minutesOf)
    }
}
