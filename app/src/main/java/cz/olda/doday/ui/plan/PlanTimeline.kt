package cz.olda.doday.ui.plan

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import cz.olda.doday.ui.layout.MOST_FONT_SCALE
import cz.olda.doday.ui.motion.Motion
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
    // Where the grid really is. Held here and not inside the BoxWithConstraints below, whose
    // content is a subcomposition of its own: a measurement written into that one was not the
    // one the registration read back.
    val owner = remember { Any() }
    var gridTop by remember { mutableStateOf(0f) }
    var gridLeft by remember { mutableStateOf(0f) }
    var seen by remember { mutableStateOf(Rect.Zero) }

    val dimmedGaps = remember(gaps, carrying) {
        carrying?.let { row -> gaps.filterNot { holds(it, row.lengthMinutes) } }
            .orEmpty()
            .map { it.startMinute }
            .toSet()
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val hourHeight = planHourHeight(maxHeight, window)
        // How far the words on this screen may follow his text size.
        //
        // Two limits, and the day wins both. The first is the house cap, which is Olda's answer
        // from 29 November to a screen that must fit and cannot scroll. The second is the hour
        // itself: a number taller than the hour it names is written over its neighbour, and at
        // the largest display size an hour is thinner than a 13 sp line even before the font is
        // touched — so on a cramped day these go below 1, deliberately, because a small number
        // can be read and two numbers on top of each other cannot. A phone set to *smaller* text
        // is followed like any other screen follows it: this caps, it never grows.
        val labelScale = minOf(
            density.fontScale,
            MOST_FONT_SCALE,
            // A tenth of headroom over the declared line height: a single line's box comes out a
            // little taller than that, because the font's own ascent and descent win when they
            // exceed it. Measured at 17.9 for a 17 sp line.
            hourHeight.value / (DoDayType.timeSmall.lineHeight.value * 1.1f),
        )
        val labelDensity = Density(density.density, labelScale)
        val hours = window.minutes / 60
        val trackWidth = maxWidth - GutterWidth
        val hourPx = with(density) { hourHeight.toPx() }
        val gutterPx = with(density) { GutterWidth.toPx() }
        val width = with(density) { maxWidth.toPx() }

        fun yOf(minute: Int): Dp =
            hourHeight * ((minute.coerceIn(window.startMinute, window.endMinute) -
                window.startMinute) / 60f)

        // Where the grid really is. The top is taken unclipped, because the time a point means
        // must not change when a parent trims the view — the Phase 4 review's Critical finding
        // was exactly that, on Den.
        // An identity of this screen's own, not the date it is showing. Den registers with the
        // same DropTarget and both days start as today, so a date made the two screens one
        // owner: the one leaving a tab change cleared the slot its successor had just taken.

        // Everything the answer depends on, kept current without re-registering.
        //
        // It used to re-register whenever any of these changed, and the registration that was
        // live during a drag could then be one built before the screen had been measured — so
        // the first drag after opening the tab was refused, with no sign of why. Registering
        // once and reading the latest is the only version with no order to get wrong.
        val answering by rememberUpdatedState(
            Answering(day, gaps, carrying, hourPx, gutterPx, width, window),
        )
        // Registered after every composition, not inside a keyed effect: an effect has to be torn
        // down and rebuilt to carry new values, and the first drag after opening the tab was
        // refused because the live registration was one built before the screen was measured.
        // The slot is taken while a chip is in the air and given back when it lands, so the
        // screen that owns the gesture is always the one asked — and Den, which stays composed
        // behind a tab change and still believes the screen is its grid, is not.
        SideEffect {
            if (carrying == null) {
                target.unregister(owner)
            } else {
                target.register(owner) { at ->
                val it = answering
                val row = it.carrying ?: return@register null
                if (!seen.contains(at)) return@register null
                val raw = it.window.startMinute + ((at.y - gridTop) / it.hourPx * 60f).toInt()
                // The raw minute, not a snapped one: `dropAt` snaps inside the stretch the
                // finger is on, because snapping first can round a point out of its stretch.
                val start = dropAt(raw, row.lengthMinutes, it.gaps) ?: return@register null
                val top = gridTop + (start - it.window.startMinute) / 60f * it.hourPx
                Drop(
                    at = LocalDateTime.of(it.day, LocalTime.of(start / 60, start % 60)),
                    bounds = Rect(
                        left = gridLeft + it.gutterPx,
                        top = top,
                        right = gridLeft + it.width,
                        bottom = top + row.lengthMinutes / 60f * it.hourPx,
                    ),
                    )
                }
            }
        }
        DisposableEffect(target) {
            onDispose { target.unregister(owner) }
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
                    CompositionLocalProvider(LocalDensity provides labelDensity) {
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
            }

            for (gap in gaps) {
                val top = yOf(gap.startMinute)
                val tall = yOf(gap.endMinute) - top
                val dim = gap.startMinute in dimmedGaps
                // On Quick, as the Motion table asks: free stretches light up and fade back
                // rather than switching.
                val lit by animateFloatAsState(
                    targetValue = if (dim) 0f else 1f,
                    animationSpec = Motion.quick(),
                    label = "gap-lit",
                )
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
                        .dashed(colors.accent, lit),
                    contentAlignment = Alignment.TopStart,
                ) {
                    // Capped with the hours, and for the same reason: "Volno 1,5 h" taller than
                    // the stretch it is written in says nothing about the stretch.
                    CompositionLocalProvider(LocalDensity provides labelDensity) {
                        Text(
                            text = freeSaying(gap.minutes),
                            style = DoDayType.small,
                            color = if (dim) colors.textSecondary else colors.accentText,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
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
private fun Modifier.dashed(color: androidx.compose.ui.graphics.Color, lit: Float): Modifier =
    drawBehind {
        val stroke = 1.5.dp.toPx()
        val radius = CornerRadius(10.dp.toPx())
        drawRoundRect(
            color = color.copy(alpha = 0.04f + 0.03f * lit),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color.copy(alpha = 0.18f + 0.82f * lit),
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

/**
 * What a drop needs to know, gathered so the registration can read the latest of it without
 * being torn down and rebuilt whenever any of it changes.
 */
private data class Answering(
    val day: LocalDate,
    val gaps: List<PlanGap>,
    val carrying: Plannable?,
    val hourPx: Float,
    val gutterPx: Float,
    val width: Float,
    val window: FreeWindow,
)
