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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate
import java.util.Locale

/** How tall the fullest day's bar is; every other day is a share of it. */
private val BarHeight = 44.dp

/** The line the hours are written on, kept clear above the tallest bar. */
private val LabelHeight = 18.dp

/** Visible even for a day with nothing left, so the week reads as seven days, not five. */
private const val SHORTEST = 0.06f

/** What is left of a day that is already behind him, as Měsíc draws a spent cell. */
private const val SPENT_ALPHA = 0.4f

/**
 * Free time across the week, one bar per day, with its hours written over it.
 *
 * Scaled to the fullest day rather than to the window, because the question Olda asks of this is
 * "which day this week" and not "how much of a day" — the shape of the week is the answer, and a
 * week of evenings scaled against sixteen hours would be seven identical stubs. That scaling is
 * also why the hours have to be written: two stubs of the same height can be an hour and four
 * hours, and the mockup writes them over each bar for exactly that reason.
 *
 * A day Olda is already past says nothing and is dimmed, as a spent cell in Měsíc is. "How much
 * is left" has no answer about yesterday, and the stub it draws is not the same thing as a day
 * ahead with nothing free, which says "0 h".
 *
 * Not tappable. Tapping a day belongs to Týden, and a bar that looked like a button but opened
 * nothing would be worse than a bar that plainly is not one.
 */
@Composable
fun FreeBars(
    days: List<LocalDate>,
    minutesOf: (LocalDate) -> Int,
    today: LocalDate,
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
            val spent = day < today
            val share = (minutesOf(day).toFloat() / fullest).coerceIn(SHORTEST, 1f)
            // Move, because the week rolling over at midnight changes every bar at once and a
            // column of numbers snapping to new heights looks like a glitch rather than a day
            // passing.
            val grown by animateFloatAsState(share, Motion.move(), label = "bar")
            val barHeight = with(LocalDensity.current) { BarHeight.toPx() }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .testTag("bar-$day")
                        .fillMaxWidth()
                        .height(BarHeight + LabelHeight),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (!spent) {
                        Text(
                            text = freeSaying(minutesOf(day)),
                            style = DoDayType.timeSmall,
                            color = colors.quietInk,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .testTag("bar-label-$day")
                                // Carried down with the bar's own top, by the same number that
                                // scales it, so the hours sit on the bar however short it is —
                                // and like the bar, without a re-layout every frame.
                                .graphicsLayer { translationY = (1f - grown) * barHeight },
                        )
                    }
                    Box(
                        modifier = Modifier
                            // The day's own tag goes on the bar itself, not on the box around
                            // it: a second `testTag` on one node is ignored, the first winning.
                            .then(
                                if (spent) {
                                    Modifier.testTag("spent-bar-$day").alpha(SPENT_ALPHA)
                                } else {
                                    Modifier
                                },
                            )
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
                    color = colors.quietInk,
                )
            }
        }
    }
}

/**
 * "4 h", "1,5 h", "45 min" — what one bar is worth, over the bar.
 *
 * The hour is abbreviated as the mockup abbreviates it, so it does not decline and needs no
 * three Czech forms; under an hour it counts minutes, because "0,8 h" is not something anyone
 * reads off a screen. A day ahead with nothing left is "0 h" and says so.
 */
@Composable
private fun freeSaying(minutes: Int): String = when {
    minutes in 1 until 60 -> stringResource(R.string.inbox_bar_minutes, minutes)
    minutes % 60 == 0 -> stringResource(R.string.inbox_bar_hours, (minutes / 60).toString())
    else -> stringResource(
        R.string.inbox_bar_hours,
        String.format(Locale.forLanguageTag("cs"), "%.1f", minutes / 60f),
    )
}

/** The heading and the bars, which is the whole top of the Inbox. */
@Composable
fun FreeWeek(
    days: List<LocalDate>,
    minutesOf: (LocalDate) -> Int,
    heading: String,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = heading,
            style = DoDayType.heading,
            color = colors.ink,
            modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
        )
        FreeBars(days = days, minutesOf = minutesOf, today = today)
    }
}
