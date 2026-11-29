package cz.olda.doday.ui.inbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.common.Choice
import cz.olda.doday.ui.common.Picked
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.util.UUID

/** The lengths a goal can ask for: the grain Olda's calendar is written in, up to two hours. */
private val LENGTHS = listOf(15, 30, 45, 60, 90, 120)

/** How often, at most once a day for a week — more than that is a habit, not a slot to find. */
private val TIMES = 1..7

/** Which row of the sheet is open. One at a time, as the Settings sheet does it. */
private enum class Picking { LENGTH, TIMES, PERIOD }

/**
 * Typing a goal: a name, a length, how often, and over what.
 *
 * Four things, because those are the four the counting and the suggesting need and nothing else
 * is asked of him. The same shape as the editor and the Settings sheet — a text field and
 * [Picked] rows — so there is no new way of choosing to learn.
 *
 * [editing] null means a new goal; a goal means change that one, and saving keeps its id so a
 * change never quietly becomes a second goal.
 */
@Composable
fun GoalSheet(
    visible: Boolean,
    editing: Goal?,
    onSave: (Goal) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current

    // Keyed on the goal and on being opened, so the sheet is filled in afresh every time it
    // appears rather than showing what was in it when it last closed.
    var title by remember(editing, visible) { mutableStateOf(editing?.title.orEmpty()) }
    var length by remember(editing, visible) { mutableStateOf(editing?.lengthMinutes ?: 60) }
    var times by remember(editing, visible) { mutableStateOf(editing?.timesPerPeriod ?: 2) }
    var period by remember(editing, visible) {
        mutableStateOf(editing?.period ?: GoalPeriod.WEEK)
    }
    var picking by remember(editing, visible) { mutableStateOf<Picking?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("goal-sheet-scrim")
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } +
                fadeIn(Motion.quick()),
            exit = slideOutVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } +
                fadeOut(Motion.quick()),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal-sheet")
                    .clip(DoDayShape.sheet)
                    .background(colors.surface)
                    // The keyboard and the sheet move together, as the Motion table asks and as
                    // `EditorSheet` does it. Without this the window is edge to edge, so the
                    // keyboard covers the sheet: he types a name and Uložit is behind it, with
                    // nothing to scroll because the content already fits.
                    .imePadding()
                    .navigationBarsPadding()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(
                        if (editing == null) R.string.goal_sheet_new else R.string.goal_sheet_edit,
                    ),
                    style = DoDayType.title,
                    color = colors.text,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.goal_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal-sheet-title"),
                )

                Picked(
                    label = stringResource(R.string.goal_length),
                    value = stringResource(R.string.goal_length_minutes, length),
                    tag = "goal-sheet-length",
                    open = picking == Picking.LENGTH,
                    onOpen = {
                        picking = if (picking == Picking.LENGTH) null else Picking.LENGTH
                    },
                ) {
                    for (minutes in LENGTHS) {
                        Choice(
                            text = stringResource(R.string.goal_length_minutes, minutes),
                            tag = "goal-length-$minutes",
                        ) {
                            length = minutes
                            picking = null
                        }
                    }
                }

                Picked(
                    label = stringResource(R.string.goal_times),
                    value = stringResource(R.string.goal_times_count, times),
                    tag = "goal-sheet-times",
                    open = picking == Picking.TIMES,
                    onOpen = { picking = if (picking == Picking.TIMES) null else Picking.TIMES },
                ) {
                    for (count in TIMES) {
                        Choice(
                            text = stringResource(R.string.goal_times_count, count),
                            tag = "goal-times-$count",
                        ) {
                            times = count
                            picking = null
                        }
                    }
                }

                Picked(
                    label = stringResource(R.string.goal_period),
                    value = stringResource(period.wording()),
                    tag = "goal-sheet-period",
                    open = picking == Picking.PERIOD,
                    onOpen = { picking = if (picking == Picking.PERIOD) null else Picking.PERIOD },
                ) {
                    for (choice in GoalPeriod.entries) {
                        Choice(
                            text = stringResource(choice.wording()),
                            tag = "goal-period-${choice.name}",
                        ) {
                            period = choice
                            picking = null
                        }
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            Goal(
                                id = editing?.id ?: UUID.randomUUID().toString(),
                                title = title.trim(),
                                lengthMinutes = length,
                                timesPerPeriod = times,
                                period = period,
                            ),
                        )
                    },
                    // A goal with no name counts nothing — `counted` refuses a blank needle,
                    // because every title contains the empty string — so it cannot be saved.
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .testTag("goal-sheet-save"),
                ) {
                    Text(stringResource(R.string.goal_save))
                }
            }
        }
    }
}

/** "týden" or "měsíc": the word that follows "Za". */
private fun GoalPeriod.wording(): Int = when (this) {
    GoalPeriod.WEEK -> R.string.goal_period_week
    GoalPeriod.MONTH -> R.string.goal_period_month
}
