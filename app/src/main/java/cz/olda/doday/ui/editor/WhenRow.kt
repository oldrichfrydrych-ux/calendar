package cz.olda.doday.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.common.FieldGutterGap
import cz.olda.doday.ui.common.FieldIconSize
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * One end of an event: the day it is on, and the time it is at, each its own tap target.
 *
 * Two targets rather than one row, because the row already draws the two things side by side and
 * they are what Olda is pointing at — the date to change the day, the time to change the hour.
 * Until this existed an event's time could not be changed at all: the quick-add line is hidden
 * on an edit, on purpose, and these words were not clickable.
 *
 * An all-day event has no time half. There is nothing to pick, and a row that offered one would
 * be asking a question with no answer.
 *
 * [leading] is the icon gutter: Od wears a clock, Do passes `FieldIcon(null)` and takes the room
 * without the mark. The row already spaces its children by 8, so the slot makes up the other 2
 * of the gutter gap itself rather than through a Spacer, which the arrangement would double.
 */
@Composable
fun WhenRow(
    label: String,
    at: LocalDateTime,
    allDay: Boolean,
    tag: String,
    leading: (@Composable () -> Unit)? = null,
    onPick: (LocalDateTime) -> Unit,
) {
    val colors = LocalDoDayColors.current
    var picking by remember { mutableStateOf<Opening?>(null) }

    val date: @Composable () -> Unit = {
        Half(
            text = DayFormats.dayHeader(at.toLocalDate()),
            tag = "$tag-date",
            onClick = { picking = Opening.DATE },
        )
    }
    val time: @Composable () -> Unit = {
        if (!allDay) {
            Half(
                text = DayFormats.time(at.toLocalTime()),
                tag = "$tag-time",
                onClick = { picking = Opening.TIME },
            )
        }
    }

    if (LocalDensity.current.fontScale >= StackAbove) {
        // A label, a day and a time cannot share 360 dp at a big font — and the label is the
        // weighted child, so it is the one measured down to nothing. Past 1.3x the row stacks:
        // the label on its own line, the two pickers under it, every word whole. The pickers
        // keep the gutter's indent so they still read as belonging to the label above.
        Column(modifier = Modifier.fillMaxWidth().testTag(tag)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RowGap),
            ) {
                if (leading != null) {
                    Box(modifier = Modifier.padding(end = FieldGutterGap - RowGap)) { leading() }
                }
                Label(label)
            }
            Row(
                modifier = Modifier.padding(
                    start = if (leading != null) FieldIconSize + FieldGutterGap else 0.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RowGap),
            ) {
                date()
                time()
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            if (leading != null) {
                Box(modifier = Modifier.padding(end = FieldGutterGap - RowGap)) { leading() }
            }
            Box(modifier = Modifier.weight(1f)) { Label(label) }
            date()
            time()
        }
    }

    when (picking) {
        Opening.TIME -> TimeDialog(
            initial = at.toLocalTime(),
            onDismiss = { picking = null },
            onPick = { time ->
                picking = null
                onPick(LocalDateTime.of(at.toLocalDate(), time))
            },
        )
        Opening.DATE -> DateDialog(
            initial = at.toLocalDate(),
            onDismiss = { picking = null },
            onPick = { date ->
                picking = null
                onPick(LocalDateTime.of(date, at.toLocalTime()))
            },
        )
        null -> Unit
    }
}

/** How far apart the row sets its own pieces. */
private val RowGap = 8.dp

/**
 * The text scale at which the row gives up on one line.
 *
 * Measured, not guessed: at 2.0 on a 360 dp screen the label was 0 dp wide. At 1.3 the three
 * pieces still fit with room to spare, so the break happens before the squeeze rather than after.
 */
private const val StackAbove = 1.3f

/** The label, in one place, because both layouts draw it. */
@Composable
private fun Label(text: String) {
    Text(text = text, style = DoDayType.bodySoft, color = LocalDoDayColors.current.quietInk)
}

/** Which of the row's two halves is open. */
private enum class Opening { DATE, TIME }

/** One half of the row: words that are a button, with the ripple and the role to say so. */
@Composable
private fun Half(text: String, tag: String, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    Text(
        text = text,
        style = DoDayType.body,
        color = colors.ink,
        modifier = Modifier
            .testTag(tag)
            .clip(DoDayShape.row)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

/**
 * The clock, with a keyboard behind it.
 *
 * The dial is what Olda chose and what a coarse time wants; the keyboard is for 17:05, which a
 * dial makes into a game of patience. It is also the only half a test can drive — a dial exposes
 * no value to read or set, while the keyboard's two fields are the only things in the dialog
 * that take text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    var typing by remember { mutableStateOf(false) }

    Dialog(
        tag = "time-picker-dialog",
        onDismiss = onDismiss,
        onConfirm = { onPick(LocalTime.of(state.hour, state.minute)) },
        action = {
            IconButton(onClick = { typing = !typing }, modifier = Modifier.testTag("time-keyboard")) {
                Icon(
                    imageVector = if (typing) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                    contentDescription = stringResource(
                        if (typing) R.string.picker_dial else R.string.picker_keyboard,
                    ),
                )
            }
        },
    ) {
        // The Option 2 roles collapse four of Material's container colours onto one soft violet,
        // so the dial and its selector are told apart by hand rather than by the theme.
        val colors = LocalDoDayColors.current
        if (typing) {
            // The keyboard form keeps Material's own colours: the violet-on-violet problem is the
            // dial's, where the selector sits on the face.
            TimeInput(state = state)
        } else {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = colors.card,
                    selectorColor = colors.accent,
                    timeSelectorSelectedContainerColor = colors.accentSoft,
                    timeSelectorContainerColor = colors.card,
                ),
            )
        }
    }
}

/** The calendar. Material's own, in Do-day's colours, with Do-day's own Czech buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    val colors = LocalDoDayColors.current

    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("date-picker-dialog"),
        confirmButton = {
            TextButton(
                onClick = {
                    // Material hands back UTC midnight, which is the day he tapped.
                    val picked = state.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    onPick(picked ?: initial)
                },
                modifier = Modifier.testTag("picker-ok"),
            ) { Text(stringResource(R.string.picker_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("picker-cancel")) {
                Text(stringResource(R.string.picker_cancel))
            }
        },
    ) {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                selectedDayContainerColor = colors.accent,
                selectedDayContentColor = colors.onAccent,
                todayDateBorderColor = colors.accent,
            ),
        )
    }
}

/**
 * The shape both pickers arrive in: Material's own dialog, so a 570 dp calendar is not clipped
 * by a width-capped `AlertDialog`, with buttons that are Do-day's and in Czech.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dialog(
    tag: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(tag),
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("picker-ok")) {
                Text(stringResource(R.string.picker_ok))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                action()
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("picker-cancel")) {
                    Text(stringResource(R.string.picker_cancel))
                }
            }
        },
        content = { Row(modifier = Modifier.padding(horizontal = 24.dp)) { content() } },
    )
}
