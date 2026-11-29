package cz.olda.doday.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.olda.doday.ui.day.snappedMinute
import cz.olda.doday.ui.shell.Drop
import cz.olda.doday.ui.shell.LocalDropTarget
import java.time.LocalDateTime
import java.time.LocalTime
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.day.PositionedEvent
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import java.time.LocalDate
import java.util.Locale

/** The column the hour labels sit in. */
private val GutterWidth = 36.dp

/** A capsule never shrinks below this, however short the event. */
private val ShortestCapsule = 16.dp

/**
 * A day drawn as Olda's free window, whole, with the stretches that are still free marked.
 *
 * Not Den's grid: that is twenty-four hours at a fixed height inside a scroll, and Plán's whole
 * point is that the day he can see is the day he can plan into. The hours here are exactly the
 * hours [planGaps] will offer, so there is no part of this screen that can be looked at and not
 * dropped on.
 *
 * [dimmedGaps] holds the `startMinute` of each stretch that cannot take what is currently in the
 * air; empty when nothing is being dragged.
 */
@Composable
fun PlanTimeline(
    day: LocalDate,
    events: List<PositionedEvent>,
    gaps: List<PlanGap>,
    window: FreeWindow,
    colorOf: (EventInstance) -> CalendarColor,
    modifier: Modifier = Modifier,
    carrying: Plannable? = null,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current
    val target = LocalDropTarget.current
    val density = LocalDensity.current

    // What cannot take what is in the air. Nothing when his hands are empty.
    val dimmedGaps = remember(gaps, carrying) {
        carrying?.let { row -> gaps.filterNot { holds(it, row.lengthMinutes) } }
            .orEmpty()
            .map { it.startMinute }
            .toSet()
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val hourHeight = planHourHeight(maxHeight, window)
        val hours = window.minutes / 60
        val trackWidth = maxWidth - GutterWidth
        val hourPx = with(density) { hourHeight.toPx() }
        val gutterPx = with(density) { GutterWidth.toPx() }

        fun yOf(minute: Int): Dp =
            hourHeight * ((minute.coerceIn(window.startMinute, window.endMinute) -
                window.startMinute) / 60f)

        // Where the grid really is. The top is taken unclipped, because the time a point means
        // must not change when a parent trims the view — the Phase 4 review's Critical finding
        // was exactly that, on Den.
        var gridTop by remember { mutableStateOf(0f) }
        var gridLeft by remember { mutableStateOf(0f) }
        var seen by remember { mutableStateOf(Rect.Zero) }

        DisposableEffect(target, day, gaps, carrying, hourPx) {
            target.register(day) { at ->
                val row = carrying ?: return@register null
                if (!seen.contains(at)) return@register null
                val raw = window.startMinute + ((at.y - gridTop) / hourPx * 60f).toInt()
                val start = dropAt(snappedMinute(raw), row.lengthMinutes, gaps)
                    ?: return@register null
                val top = gridTop + (start - window.startMinute) / 60f * hourPx
                Drop(
                    at = LocalDateTime.of(day, LocalTime.of(start / 60, start % 60)),
                    bounds = Rect(
                        left = gridLeft + gutterPx,
                        top = top,
                        right = gridLeft + with(density) { maxWidth.toPx() },
                        bottom = top + row.lengthMinutes / 60f * hourPx,
                    ),
                )
            }
            onDispose { target.unregister(day) }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(hourHeight * hours)
                .testTag("plan-timeline")
                .onGloballyPositioned {
                    gridTop = it.positionInRoot().y
                    gridLeft = it.positionInRoot().x
                    seen = it.boundsInRoot()
                },
        ) {
            for (hour in 0..hours) {
                val y = hourHeight * hour
                Box(
                    modifier = Modifier
                        .offset(x = GutterWidth, y = y)
                        .width(trackWidth)
                        .height(1.dp)
                        .background(colors.hairline),
                )
                if (hour < hours) {
                    Text(
                        text = (window.start.hour + hour).toString(),
                        style = DoDayType.timeSmall,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .offset(y = y + 1.dp)
                            .width(GutterWidth)
                            .padding(end = 6.dp)
                            .testTag("plan-hour-${window.start.hour + hour}"),
                    )
                }
            }

            for (gap in gaps) {
                val top = yOf(gap.startMinute)
                val tall = yOf(gap.endMinute) - top
                val dim = gap.startMinute in dimmedGaps
                Box(
                    modifier = Modifier
                        .offset(x = GutterWidth + 2.dp, y = top)
                        .width(trackWidth - 4.dp)
                        .height(tall)
                        // Its own tag when it cannot take what is in the air, so that what he
                        // sees — "not this one" — is a thing a test can read. One tag and not
                        // two: a node keeps only the first it is given.
                        .testTag(
                            if (dim) "plan-gap-dim-${gap.startMinute}"
                            else "plan-gap-${gap.startMinute}",
                        )
                        // Merged: the outline is the thing a finger aims at and the thing that
                        // says how long it is, and an unmerged node gives up its child's words.
                        .semantics(mergeDescendants = true) {}
                        .dashed(colors.accent, dim),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Text(
                        text = freeSaying(gap.minutes),
                        style = DoDayType.small,
                        color = if (dim) colors.textSecondary else colors.accentText,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            for (placed in events) {
                val top = yOf(placed.startMinute)
                val tall = maxOf(yOf(placed.endMinute) - top, ShortestCapsule)
                val column = trackWidth / placed.columnCount
                val color = colorOf(placed.instance)
                Box(
                    modifier = Modifier
                        .offset(x = GutterWidth + column * placed.column, y = top)
                        .width(column - 2.dp)
                        .height(tall)
                        .testTag("plan-capsule-${placed.instance.eventId}")
                        .clip(DoDayShape.capsule(tall))
                        .background(color.capsule(dark))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = placed.instance.title,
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

/**
 * A dashed outline, which is how the mockup marks a stretch that is free rather than booked.
 *
 * Drawn rather than bordered because Compose's `border` has no dash, and because the whole thing
 * is one draw: a stretch of free time is not a thing to be tapped, so it needs no layout of its
 * own.
 */
private fun Modifier.dashed(color: androidx.compose.ui.graphics.Color, dim: Boolean): Modifier =
    drawBehind {
        val stroke = 1.5.dp.toPx()
        val radius = CornerRadius(10.dp.toPx())
        drawRoundRect(
            color = color.copy(alpha = if (dim) 0.04f else 0.07f),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color.copy(alpha = if (dim) 0.18f else 1f),
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = radius,
            style = Stroke(
                width = stroke,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                ),
            ),
        )
    }

/**
 * "Volno 2 h", "Volno 1,5 h", "Volno 45 min".
 *
 * The hour is abbreviated as the mockup abbreviates it, so it does not decline and needs no
 * three forms; under an hour it counts minutes, because "Volno 0,8 h" is not something anyone
 * reads off a screen.
 */
@Composable
private fun freeSaying(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.plan_free_minutes, minutes)
    minutes % 60 == 0 -> stringResource(R.string.plan_free_hours, (minutes / 60).toString())
    else -> stringResource(
        R.string.plan_free_hours,
        String.format(Locale.forLanguageTag("cs"), "%.1f", minutes / 60f),
    )
}
