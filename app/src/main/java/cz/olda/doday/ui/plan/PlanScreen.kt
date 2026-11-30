package cz.olda.doday.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.layout.touchTarget
import cz.olda.doday.ui.day.layoutDay
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.inbox.counted
import cz.olda.doday.ui.inbox.periodOf
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** How wide the store is. Narrow on purpose: the day is what he is reading. */
private val StripWidth = 116.dp

/**
 * Plánovat: the day's free hours beside the things waiting for one.
 *
 * The screen Olda empties his store on. Everything on it comes off the events he already has —
 * the capsules through the same `layoutDay` Den uses, the free stretches through the same
 * free-time rules the Inbox's bars read — so no two screens can disagree about the same Tuesday.
 *
 * A goal's count is read against **the day on screen**, not today: walk into next week and the
 * chip shows next week's number, so planning next Tuesday moves the figure he is looking at.
 * Counting against today would leave a chip saying the same thing after he had planned it, which
 * is an invitation to plan it twice.
 */
@Composable
fun PlanScreen(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    goals: List<Goal>,
    items: List<InboxItem>,
    now: LocalDateTime,
    window: FreeWindow,
    onDayChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    colorOf: (EventInstance) -> CalendarColor = { CalendarColor.WORK },
    /** What is in the air: it decides which stretches can take it, and what a drop means. */
    carrying: Plannable? = null,
    /** Lifted, with where the finger is in root coordinates — not a delta, the position. */
    onCarry: (Plannable, Offset) -> Unit = { _, _ -> },
    /** Carried, with where the finger is now. Also the position, for the same reason. */
    onCarryMove: (Offset) -> Unit = {},
    /** Tapped rather than carried, with the minute this screen chose for it. */
    onTapRow: (Plannable, LocalDateTime) -> Unit = { _, _ -> },
    onCarryEnd: () -> Unit = {},
) {
    val colors = LocalDoDayColors.current

    // Only what is inside his window. An event wholly outside it, clamped to the edge, became
    // a stub capsule sitting on top of free time the same screen was offering.
    val placed = remember(instances, day, window) {
        layoutDay(instances, day).filter {
            it.endMinute > window.startMinute && it.startMinute < window.endMinute
        }
    }
    val gaps = remember(instances, day, choices, now, window) {
        planGaps(day, instances, choices, now, window)
    }
    val rows = remember(goals, items, instances, day) {
        plannables(
            goals = goals,
            countOf = { goal -> counted(goal, instances, periodOf(goal, day)).size },
            items = items,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            // Opaque, like every tab: one slides over another and must hide what it covers.
            .background(colors.background)
            .testTag("screen-${Destination.PLAN.name}")
            .padding(contentPadding)
            .padding(horizontal = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.plan_title),
                    style = DoDayType.title,
                    color = colors.text,
                )
                Text(
                    text = stringResource(
                        R.string.plan_subtitle,
                        DayFormats.dayTitle(day),
                    ),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("plan-day"),
                )
            }
            Arrow(
                forward = false,
                label = stringResource(R.string.plan_back),
                tag = "plan-back",
            ) { onDayChange(day.minusDays(1)) }
            Arrow(
                forward = true,
                label = stringResource(R.string.plan_forward),
                tag = "plan-forward",
            ) { onDayChange(day.plusDays(1)) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (gaps.isEmpty() && placed.isEmpty()) {
                    Text(
                        text = stringResource(R.string.plan_nothing_free),
                        style = DoDayType.bodySoft,
                        color = colors.textSecondary,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    )
                } else {
                    PlanTimeline(
                        day = day,
                        events = placed,
                        gaps = gaps,
                        window = window,
                        colorOf = colorOf,
                        carrying = carrying,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (gaps.isEmpty()) {
                        Text(
                            text = stringResource(R.string.plan_nothing_free),
                            style = DoDayType.small,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp),
                        )
                    }
                }
            }

            PlanStrip(
                rows = rows,
                modifier = Modifier.width(StripWidth).fillMaxSize(),
                // The same gaps the outlines are drawn from, so a chip that says it fits is a
                // chip the timeline beside it has room for.
                canPlace = { row -> firstFit(gaps, row.lengthMinutes) != null },
                onTap = { row ->
                    firstFit(gaps, row.lengthMinutes)?.let { minute ->
                        onTapRow(row, LocalDateTime.of(day, LocalTime.of(minute / 60, minute % 60)))
                    }
                },
                chip = { row ->
                    // Where this chip's own corner is on the screen. A gesture reports where
                    // the finger is inside the chip, so this is what turns that into a point on
                    // the day — and the ghost then starts under the finger rather than at the
                    // corner of the strip.
                    var origin by remember(row.id) { mutableStateOf(Offset.Zero) }
                    // The Motion table's lift: bigger and deeper, on Quick, so picking a thing
                    // up is something he sees as well as feels.
                    val lifted by animateFloatAsState(
                        targetValue = if (carrying?.id == row.id) 1f else 0f,
                        animationSpec = Motion.quick(),
                        label = "lift",
                    )
                    Modifier
                        .onGloballyPositioned { origin = it.positionInRoot() }
                        // Above the lift, and that order is the whole of a bug Olda met on his
                        // phone: a `graphicsLayer` outside a gesture hands it coordinates in the
                        // layer's own scale, so every eight per cent the chip grew by was eight
                        // per cent the finger moved and the ghost did not. Over a drag down to
                        // the evening — the one stretch today has left, and the longest drag on
                        // the screen — that is the better part of an hour, which put the drop
                        // before the stretch and had Plán refuse it. Tomorrow, where the whole
                        // window is free, the same error landed in the gap and nothing showed.
                        .pointerInput(row.id) {
                            detectDragGesturesAfterLongPress(
                                // Where the finger is, every time, rather than a position
                                // carried forward by adding up deltas: nothing can drift.
                                onDragStart = { at -> onCarry(row, origin + at) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onCarryMove(origin + change.position)
                                },
                                onDragEnd = onCarryEnd,
                                onDragCancel = onCarryEnd,
                            )
                        }
                        .graphicsLayer {
                            scaleX = 1f + 0.08f * lifted
                            scaleY = 1f + 0.08f * lifted
                            shadowElevation = 10.dp.toPx() * lifted
                            shape = DoDayShape.chip
                            clip = false
                        }
                },
            )
        }
    }
}

/** One day forward or back. A screen you can only walk forward through is a trap. */
@Composable
private fun Arrow(forward: Boolean, label: String, tag: String, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    Box(
        modifier = Modifier
            .testTag(tag)
            // Forty dp before Phase 7, which is the tap that misses with the phone in one hand.
            // Nothing is drawn behind the chevron, so only the room and the ripple grow.
            .touchTarget()
            .clip(DoDayShape.chip)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (forward) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
            contentDescription = label,
            tint = colors.textSecondary,
        )
    }
}
