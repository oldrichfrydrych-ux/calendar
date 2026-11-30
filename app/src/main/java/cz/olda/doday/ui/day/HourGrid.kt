package cz.olda.doday.ui.day

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.layout.ThumbWide
import cz.olda.doday.ui.layout.touchTarget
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
import java.time.LocalTime
import kotlin.math.roundToInt

/** How tall one hour is on the grid. Twenty-four of these is a comfortable scroll. */
val HourHeight = 64.dp

/** The gutter down the left where the hour labels sit. */
private val GutterWidth = 52.dp

/** How much of a capsule.s bottom edge answers to a dragging finger. */
private val HandleHeight = 14.dp

/**
 * The day itself: hour lines down the left, event capsules placed against them, and the now
 * line where the clock is.
 *
 * Capsules are placed by a `Layout` rather than by padding, so the whole grid measures once
 * however many events there are.
 */
@Composable
fun HourGrid(
    events: List<PositionedEvent>,
    day: LocalDate,
    colorOf: (EventInstance) -> CalendarColor,
    now: LocalTime?,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    /** Reports the new end in minutes from midnight once the finger lifts. */
    onResize: (EventInstance, Int) -> Unit = { _, _ -> },
    /** A long press on the grid itself, as minutes from midnight, snapped. */
    onPickTime: (Int) -> Unit = {},
    /** Reports the event and its new start in minutes from midnight, snapped, once lifted. */
    onMove: (EventInstance, Int) -> Unit = { _, _ -> },
    /** Suggestions that fall on this day, drawn in the gaps they would fill. */
    ghosts: List<Ghost> = emptyList(),
    onAcceptGhost: (Ghost) -> Unit = {},
    onDismissGhost: (Ghost) -> Unit = {},
) {
    // Which event is being dragged and where its end is now; null when nobody is dragging.
    var dragging by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    // Which event is being carried to another hour, and where its start is now. Kept as a
    // float so a slow finger is not thrown away a fifteenth of an hour at a time.
    var moving by remember { mutableStateOf<Long?>(null) }
    var movedTo by remember { mutableStateOf(0f) }
    var movedTick by remember { mutableStateOf<Int?>(null) }
    var movedAny by remember { mutableStateOf(false) }
    // The last snapped end the thumb was told about, so a tick is one per step, not per frame.
    var ticked by remember { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current
    val density = LocalDensity.current
    val hourPx = with(density) { HourHeight.toPx() }
    // The hour labels live in this column, so it has to grow when the text does.
    val gutter = scaledWidth(GutterWidth, density.fontScale)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HourHeight * 24)
            .testTag("hour-grid-$day")
            // On the grid's own background, above the capsules in the tree but below them for
            // touch: a capsule's own clickable consumes the down on the main pass, so a long
            // press inside an event never reaches here and never makes a second event.
            .pointerInput(hourPx) {
                detectTapGestures(
                    onLongPress = { at -> minuteAtY(at.y, hourPx)?.let(onPickTime) },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(HourHeight * 24)) {
            val left = with(density) { gutter.toPx() }
            for (hour in 0..24) {
                val y = hour * hourPx
                drawLine(
                    color = colors.hairline,
                    start = Offset(left, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f,
                )
            }
        }

        // Suggestions, behind the capsules in the tree so a real event is never covered by an
        // offer. Placed by offset rather than through the Layout below, which measures only
        // what is really on the day.
        //
        // The gutter is kept with padding and not with `offset(x = …)`: an offset moves a child
        // without narrowing it, so the capsule was measured at the full width of the grid and
        // then pushed right, which put its + about two pixels on screen. The capsules below do
        // it the same way.
        for (ghost in ghosts) {
            val minute = ghost.at.hour * 60 + ghost.at.minute
            Box(
                modifier = Modifier
                    .offset(y = HourHeight * (minute / 60f))
                    .fillMaxWidth()
                    .padding(start = gutter, end = 4.dp)
                    .height(maxOf(HourHeight * (ghost.lengthMinutes / 60f), 34.dp)),
                contentAlignment = Alignment.CenterStart,
            ) {
                GhostCapsule(
                    ghost = ghost,
                    onAccept = { onAcceptGhost(ghost) },
                    onDismiss = { onDismissGhost(ghost) },
                )
            }
        }

        // Where a carried event would land, drawn while the finger is still down. Without it he
        // drags blind and the event jumps on release, which is this phase's own anti-goal: a
        // slot off by an hour is worse than no gesture at all.
        moving?.let { id ->
            events.firstOrNull { it.instance.eventId == id }?.let { placed ->
                val minute = snappedMove(placed, movedTo)
                val minutes = placed.endMinute - placed.startMinute
                Box(
                    modifier = Modifier
                        .offset(y = HourHeight * (minute / 60f))
                        .fillMaxWidth()
                        .padding(start = gutter, end = 4.dp)
                        .height(maxOf(HourHeight * (minutes / 60f), 20.dp))
                        .testTag("move-ghost")
                        .clip(DoDayShape.capsule(HourHeight * (minutes / 60f)))
                        .background(colors.accent.copy(alpha = 0.35f)),
                )
            }
        }

        Column(modifier = Modifier.width(gutter)) {
            for (hour in 0..23) {
                Box(modifier = Modifier.height(HourHeight).fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                    if (hour > 0) {
                        Text(
                            text = DayFormats.time(LocalTime.of(hour, 0)),
                            style = DoDayType.timeSmall,
                            color = colors.textSecondary,
                            // Never split an hour across two lines, whatever the column holds.
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
            }
        }

        Layout(
            content = {
                for (placed in events) {
                    val color = colorOf(placed.instance)
                    val minutes = placed.endMinute - placed.startMinute
                    // What the capsule is actually drawn at, which is what the handle below has
                    // to share: a twenty-minute event is 21 dp of screen, not 48.
                    val capsuleHeight = HourHeight * (minutes / 60f)
                    Box(
                        modifier = Modifier
                            .testTag("capsule-${placed.instance.eventId}")
                            .sharedEvent(
                                eventKey(
                                    EventSurface.DAY,
                                    placed.instance.eventId,
                                    placed.instance.beginMillis,
                                    day.toEpochDay(),
                                ),
                            )
                            .clip(DoDayShape.capsule(capsuleHeight))
                            .background(color.capsule(dark))
                            .clickable { onOpenEvent(placed.instance, day) }
                            // Picking the event up. Beside the tap rather than instead of it,
                            // as the + does it: the tap opens, the long press moves, and the
                            // handle below still stretches because a child is asked first.
                            // Only what can be resized can be moved — an all-day event has no
                            // hour to move to, and one spanning days has two ends.
                            .then(
                                if (!canResize(placed.instance)) Modifier
                                else Modifier.pointerInput(placed.instance.eventId, placed.startMinute) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            moving = placed.instance.eventId
                                            movedTo = placed.startMinute.toFloat()
                                            movedTick = placed.startMinute
                                            movedAny = false
                                        },
                                        onDragCancel = { moving = null },
                                        onDragEnd = {
                                            // A long press put down where it was picked up is
                                            // him changing his mind, which Compose reports as
                                            // an ordinary end — Phase 3 learned it on the +.
                                            if (moving != null && movedAny) {
                                                onMove(placed.instance, snappedMove(placed, movedTo))
                                            }
                                            moving = null
                                        },
                                        onDrag = { change, delta ->
                                            change.consume()
                                            if (moving == null) return@detectDragGesturesAfterLongPress
                                            movedAny = true
                                            // Vertical only: changing the day belongs to a
                                            // screen that shows more than one.
                                            movedTo += delta.y / hourPx * 60f
                                            val step = snappedMove(placed, movedTo)
                                            if (step != movedTick) {
                                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            }
                                            movedTick = step
                                        },
                                    )
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Only where there is room beside the title: a capsule at the floor
                            // height holds one line and nothing else, and the icon would push
                            // the words that line is for off the end.
                            if (minutes > SHORTEST_READABLE_MINUTES) {
                                iconFor(placed.instance.title)?.let { icon ->
                                    Icon(
                                        imageVector = icon.vector,
                                        // The title beside it already says what this is.
                                        contentDescription = null,
                                        tint = color.onCapsule(dark),
                                        modifier = Modifier
                                            .size(14.dp)
                                            .testTag("icon-${icon.name}"),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                }
                            }
                            Text(
                                text = placed.instance.title.ifBlank { stringResource(R.string.event_no_title) },
                                style = DoDayType.small,
                                color = color.onCapsule(dark),
                                // A capsule at the shortest height holds one line and no more;
                                // a second would be cut through the middle rather than clipped
                                // between lines.
                                maxLines = if (minutes <= SHORTEST_READABLE_MINUTES) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // The handle: the bottom strip of the capsule, which is the edge a
                        // finger reaches for. All-day and multi-day events have none, because
                        // dragging either would mean something this gesture cannot say.
                        if (canResize(placed.instance)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    // The strip is 14 dp to the eye; what answers a finger is up
                                    // to a thumb's worth. It can only grow inwards, because the
                                    // capsule is clipped — so a third of the capsule and no
                                    // more, which is what keeps the *centre* in the long press
                                    // that moves the event. Half of it put the handle's top edge
                                    // exactly on the middle of a ninety-minute capsule, and a
                                    // drag from the middle resized instead of moving. Never
                                    // below the 14 dp it always was: on a capsule too short to
                                    // spare a third, the editor is still the way to change it.
                                    .height(maxOf(HandleHeight, minOf(ThumbWide, capsuleHeight / 3)))
                                    .testTag("resize-${placed.instance.eventId}")
                                    .pointerInput(placed.instance.eventId, placed.startMinute) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                dragging = placed.instance.eventId to placed.endMinute
                                                ticked = placed.endMinute
                                            },
                                            onDragCancel = { dragging = null },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                val now = dragging ?: return@detectVerticalDragGestures
                                                val minutes = now.second + (dragAmount / hourPx * 60f)
                                                dragging = now.first to minutes.roundToInt()
                                                // A tick per quarter hour, which the Motion
                                                // table has promised since Phase 2 and which
                                                // this drag has never actually done.
                                                val step = resizedEnd(placed.startMinute, minutes.roundToInt())
                                                if (step != ticked) {
                                                    haptics.performHapticFeedback(
                                                        HapticFeedbackType.TextHandleMove,
                                                    )
                                                    ticked = step
                                                }
                                            },
                                            onDragEnd = {
                                                val ended = dragging ?: return@detectVerticalDragGestures
                                                val end = resizedEnd(placed.startMinute, ended.second)
                                                dragging = placed.instance.eventId to end
                                                onResize(placed.instance, end)
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(HourHeight * 24)
                .padding(start = gutter),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val placeables = measurables.mapIndexed { index, measurable ->
                val placed = events[index]
                val slot = width / placed.columnCount
                val top = (placed.startMinute / 60f * hourPx).roundToInt()
                // While a finger is on the handle the capsule follows it, so the drag shows
                // what it is doing before anything is written.
                val endMinute = dragging
                    ?.takeIf { it.first == placed.instance.eventId }
                    ?.second
                    ?: placed.endMinute
                val bottom = (endMinute / 60f * hourPx).roundToInt()
                measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        maxWidth = (slot - 4).coerceAtLeast(1),
                        minHeight = (bottom - top - 2).coerceAtLeast(1),
                        maxHeight = (bottom - top - 2).coerceAtLeast(1),
                    ),
                ) to (slot * placed.column to top)
            }
            layout(width, (24 * hourPx).roundToInt()) {
                for ((placeable, position) in placeables) {
                    placeable.place(position.first, position.second)
                }
            }
        }

        if (now != null) {
            NowLine(now = now, hourPx = hourPx, gutter = gutter)
        }
    }
}

/** Where the clock is, drawn over the capsules so it is never hidden behind one. */
@Composable
private fun NowLine(now: LocalTime, hourPx: Float, gutter: androidx.compose.ui.unit.Dp) {
    val colors = LocalDoDayColors.current
    val density = LocalDensity.current
    val minutes = now.hour * 60 + now.minute

    Canvas(modifier = Modifier.fillMaxWidth().height(HourHeight * 24).testTag("now-line")) {
        val y = minutes / 60f * hourPx
        val left = with(density) { gutter.toPx() }
        drawCircle(color = colors.accent, radius = with(density) { 4.dp.toPx() }, center = Offset(left, y))
        drawLine(
            color = colors.accent,
            start = Offset(left, y),
            end = Offset(size.width, y),
            strokeWidth = with(density) { 2.dp.toPx() },
        )
    }
}

/** All-day and multi-day events, in a strip above the hours rather than stretched down them. */
@Composable
fun AllDayStrip(
    events: List<EventInstance>,
    day: LocalDate,
    colorOf: (EventInstance) -> CalendarColor,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDoDayDarkTheme.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        for (event in events) {
            val color = colorOf(event)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("allday-${event.eventId}")
                    // It grows into the detail like any other capsule; without this an all-day
                    // event opened with the header simply appearing.
                    .sharedEvent(
                        eventKey(EventSurface.DAY, event.eventId, event.beginMillis, day.toEpochDay()),
                    )
                    .clip(DoDayShape.capsule(32.dp))
                    .background(color.capsule(dark))
                    .clickable { onOpenEvent(event, day) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = event.title.ifBlank { stringResource(R.string.event_no_title) },
                    style = DoDayType.small,
                    color = color.onCapsule(dark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Where a carried event's start lands: snapped to the quarter, and never off the end of the day.
 *
 * Its length is what bounds it. A move is not a resize, so an event cannot be pushed past
 * midnight by being dragged there — it stops with its own end against it.
 */
private fun snappedMove(placed: PositionedEvent, to: Float): Int {
    val length = placed.endMinute - placed.startMinute
    return snappedMinute(to.toInt()).coerceIn(0, MINUTES_IN_A_DAY - length)
}
