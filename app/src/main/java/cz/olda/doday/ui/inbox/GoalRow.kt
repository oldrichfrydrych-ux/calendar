package cz.olda.doday.ui.inbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.layout.ThumbTarget
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDateTime

private val RingSize = 26.dp
private val RingStroke = 3.dp

/**
 * One goal: how it is going, and the one slot Do-day would put it in.
 *
 * The ring, the word and the count are all the same fact said three ways, because the fact is
 * the point of the screen — the count is Olda's own calendar read back to him, not a record
 * Do-day keeps. Tapping the row opens it to the events that were counted, which is how he
 * notices when the title matched something he did not mean.
 *
 * A goal at or past its target shows neither the chip nor the "nevejde se" line: there is
 * nothing to find, and an empty right-hand side says that better than a word would.
 */
@Composable
fun GoalRow(
    goal: Goal,
    done: List<EventInstance>,
    slot: LocalDateTime?,
    expanded: Boolean,
    onExpand: () -> Unit,
    onAccept: (LocalDateTime) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val met = done.size >= goal.timesPerPeriod

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(DoDayShape.row)
            .background(colors.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("goal-${goal.id}")
                .clickable(role = Role.Button, onClick = onExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Ring(done = done.size, target = goal.timesPerPeriod)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.title,
                    style = DoDayType.body,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = goal.counting(done.size),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("goal-count-${goal.id}"),
                )
            }

            when {
                met -> Unit
                slot != null -> ThumbTarget(
                    tag = "goal-slot-${goal.id}",
                    onClick = { onAccept(slot) },
                ) {
                    Text(
                        text = slot.saying(),
                        style = DoDayType.timeSmall,
                        color = colors.accentText,
                        modifier = Modifier
                            .clip(DoDayShape.chip)
                            .background(colors.accentSoft)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                else -> Text(
                    text = stringResource(R.string.inbox_no_slot, stringResource(goal.saying())),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeIn(Motion.quick()),
            exit = shrinkVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeOut(Motion.quick()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (instance in done) {
                    Text(
                        text = instance.start.saying() + " · " + instance.title,
                        style = DoDayType.small,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("goal-counted-${instance.eventId}"),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Word(
                        text = stringResource(R.string.inbox_edit),
                        tag = "goal-edit-${goal.id}",
                        onClick = onEdit,
                    )
                    Word(
                        text = stringResource(R.string.inbox_delete),
                        tag = "goal-delete-${goal.id}",
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

/** "1 ze 2 tento týden", with the preposition the target number takes. */
@Composable
private fun Goal.counting(done: Int): String = stringResource(
    when (czechCount(timesPerPeriod)) {
        CzechCount.ONE -> R.string.inbox_goal_count_one
        CzechCount.FEW -> R.string.inbox_goal_count_few
        CzechCount.MANY -> R.string.inbox_goal_count_many
    },
    done,
    timesPerPeriod,
    stringResource(saying()),
)

/**
 * The stretch this goal is counted over: "tento týden" or "tento měsíc".
 *
 * The count and the "nevejde se" line both used to say the week whatever the goal's period was,
 * so a monthly goal showed a month's number under a sentence about this week.
 */
private fun Goal.saying(): Int = when (period) {
    GoalPeriod.WEEK -> R.string.inbox_this_week
    GoalPeriod.MONTH -> R.string.inbox_this_month
}

/**
 * "čt 3. 18:00" — a weekday, the day of month and a time.
 *
 * The day of month because a weekday alone repeats: a monthly goal's chip can be three weeks
 * out, and its counted events can be four Thursdays, which "čt 18:00" four times over does not
 * tell apart. Telling them apart is the whole reason the row opens.
 */
@Composable
private fun LocalDateTime.saying(): String = stringResource(
    R.string.inbox_when,
    DayFormats.weekdayShort(toLocalDate()),
    DayFormats.dayOfMonth(toLocalDate()),
    DayFormats.time(toLocalTime()),
)

/**
 * How much of the goal is done, as a ring filling clockwise from the top.
 *
 * Move when the count changes, so an event saved elsewhere arrives as the ring closing rather
 * than as a different picture. A target of zero cannot happen — the sheet's smallest choice is
 * one — but the guard is here because a ring is a division.
 */
@Composable
private fun Ring(done: Int, target: Int) {
    val colors = LocalDoDayColors.current
    val share = if (target <= 0) 1f else (done.toFloat() / target).coerceIn(0f, 1f)
    val filled by animateFloatAsState(share, Motion.move(), label = "ring")

    Canvas(modifier = Modifier.size(RingSize)) {
        val stroke = RingStroke.toPx()
        val inset = stroke / 2
        val box = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = colors.hairline,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = box,
            style = Stroke(width = stroke),
        )
        if (filled > 0f) {
            drawArc(
                color = colors.accent,
                startAngle = -90f,
                sweepAngle = 360f * filled,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** A word that does something: the pattern the detail screen already uses. */
@Composable
private fun Word(text: String, tag: String, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    ThumbTarget(tag = tag, onClick = onClick) {
        Text(
            text = text,
            style = DoDayType.small,
            color = colors.textSecondary,
            modifier = Modifier
                .clip(DoDayShape.chip)
                .background(Color.Transparent)
                .border(1.dp, colors.hairline, DoDayShape.chip)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
