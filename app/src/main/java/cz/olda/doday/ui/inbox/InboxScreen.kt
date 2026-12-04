package cz.olda.doday.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.InboxAvailability
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.layout.ThumbTarget
import cz.olda.doday.ui.motion.rowMotion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * How Olda's week is going, what he wants to do regularly, and what he has captured.
 *
 * Three sections, in that order, because that is the order of the questions: how much room is
 * there, what should go in it, and what is still waiting for a day. Every number comes off his
 * own calendar through [countedFor] and [slotFor] — nothing here is a second record of what he
 * did, which is the whole promise of the screen.
 *
 * The bars and *Pravidelně* are here whether or not anything has been captured; "Inbox je
 * prázdný" is now the *Někdy* section's own line, not the screen's.
 */
@Composable
fun InboxScreen(
    items: List<InboxItem>,
    goals: List<Goal>,
    week: List<LocalDate>,
    freeMinutesOf: (LocalDate) -> Int,
    countedFor: (Goal) -> List<EventInstance>,
    slotFor: (Goal) -> LocalDateTime?,
    onOpen: (InboxItem) -> Unit,
    onDelete: (InboxItem) -> Unit,
    onNewGoal: () -> Unit,
    onEditGoal: (Goal) -> Unit,
    onDeleteGoal: (Goal) -> Unit,
    onAcceptSlot: (Goal, LocalDateTime) -> Unit,
    availability: InboxAvailability = InboxAvailability.READY,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val colors = LocalDoDayColors.current
    // Which row is open, held here rather than per row: two rows open at once would push the
    // one he is reading off the screen.
    var openGoal by remember { mutableStateOf<String?>(null) }

    // Opaque, like every tab: one slides over another and must hide what it covers.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper)
            .testTag("screen-${Destination.INBOX.name}"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                FreeWeek(
                    days = week,
                    minutesOf = freeMinutesOf,
                    heading = stringResource(R.string.inbox_free_this_week),
                )
            }

            item { Heading(stringResource(R.string.inbox_regularly)) }

            items(goals, key = { it.id }) { goal ->
                GoalRow(
                    goal = goal,
                    done = countedFor(goal),
                    slot = slotFor(goal),
                    expanded = openGoal == goal.id,
                    onExpand = { openGoal = if (openGoal == goal.id) null else goal.id },
                    onAccept = { at -> onAcceptSlot(goal, at) },
                    onEdit = { onEditGoal(goal) },
                    onDelete = { onDeleteGoal(goal) },
                )
            }

            item {
                // A task app that keeps tasks but has not shipped goals: saying so here is
                // kinder than a "+ Nový cíl" that opens a sheet nothing can be saved from.
                if (availability == InboxAvailability.NO_GOALS_YET) {
                    Text(
                        text = stringResource(R.string.inbox_goals_too_old),
                        style = DoDayType.bodySoft,
                        color = colors.quietInk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                } else {
                    Text(
                        text = "+  " + stringResource(R.string.inbox_new_goal),
                        style = DoDayType.body,
                        color = colors.accentText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inbox-new-goal")
                            .clip(DoDayShape.row)
                            .clickable(role = Role.Button, onClick = onNewGoal)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

            item { Heading(stringResource(R.string.inbox_someday)) }

            if (items.isEmpty()) {
                item {
                    Text(
                        // Empty because nothing has been written, or empty because the two apps
                        // cannot reach each other — which is not the same thing and not his
                        // fault either way, so it says which.
                        text = stringResource(
                            when (availability) {
                                InboxAvailability.NOT_INSTALLED -> R.string.inbox_no_task_app
                                InboxAvailability.NOT_PERMITTED -> R.string.inbox_no_permission
                                else -> R.string.inbox_empty
                            },
                        ),
                        style = DoDayType.bodySoft,
                        color = colors.quietInk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }

            items(items, key = { it.id }) { captured ->
                Row(
                    modifier = rowMotion()
                        .fillMaxWidth()
                        .testTag("inbox-${captured.id}")
                        .clip(DoDayShape.row)
                        .background(colors.card)
                        .clickable(role = Role.Button) { onOpen(captured) }
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = captured.title, style = DoDayType.body, color = colors.ink)
                        Text(
                            text = captured.saying(),
                            style = DoDayType.small,
                            color = colors.quietInk,
                        )
                    }
                    ThumbTarget(
                        tag = "inbox-delete-${captured.id}",
                        onClick = { onDelete(captured) },
                    ) {
                        Text(
                            text = stringResource(R.string.inbox_delete),
                            style = DoDayType.small,
                            color = colors.quietInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        style = DoDayType.heading,
        color = LocalDoDayColors.current.ink,
        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
    )
}

/** How long it needs, and the day it asked for if it asked for one. */
@Composable
private fun InboxItem.saying(): String {
    val length = stringResource(R.string.inbox_length, lengthMinutes / 60, lengthMinutes % 60)
    val wish = wishedFor ?: return length
    return DayFormats.dayHeader(wish.toLocalDate()) + " " + DayFormats.time(wish.toLocalTime()) +
        " · " + length
}
