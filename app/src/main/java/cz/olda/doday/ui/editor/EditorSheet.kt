package cz.olda.doday.ui.editor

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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EditScope
import cz.olda.doday.data.EventWriter
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * The editor: a line to type what you want, what the app understood, and the fields.
 *
 * The line is the point of the whole phase — "zítra v 15 porada" and done — and the fields under
 * it are there so a wrong reading is visible and correctable *before* anything is written, which
 * is the design's own anti-goal about guessing. The chips between the two are what it understood;
 * tapping one gives that word back to the title.
 *
 * The calendar starts empty every time, by Olda's decision: nothing is remembered, and choosing
 * one is the deliberate act that turns a captured line into a commitment.
 */
@Composable
fun EditorSheet(
    visible: Boolean,
    writer: EventWriter,
    calendars: List<DeviceCalendar>,
    prefill: LocalDateTime,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    now: LocalDateTime = LocalDateTime.now(),
) {
    val colors = LocalDoDayColors.current
    val scope = rememberCoroutineScope()
    val state = rememberEditorState(prefill, now)
    var pickingCalendar by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    // Only calendars that can be written to: a read-only one would fail at the provider, and
    // Settings already marks those "jen pro čtení".
    val writable = remember(calendars) { calendars.filter { it.writable } }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("editor-scrim")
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
                    .testTag("screen-editor")
                    .clip(DoDayShape.sheet)
                    .background(colors.surface)
                    // The keyboard and the sheet move together, as the Motion table asks.
                    .imePadding()
                    .navigationBarsPadding()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.editor_title_new),
                    style = DoDayType.title,
                    color = colors.text,
                )

                OutlinedTextField(
                    value = state.line,
                    onValueChange = { state.retype(it) },
                    placeholder = { Text(stringResource(R.string.editor_line_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor-line"),
                )

                if (state.spans.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.spans.forEach { span ->
                            UnderstoodChip(
                                text = state.line.substring(span.range),
                                kind = span.kind.name,
                                onTakeBack = { state.unrecognise(span) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.title,
                    onValueChange = { state.title = it },
                    label = { Text(stringResource(R.string.editor_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor-title"),
                )

                When(label = stringResource(R.string.editor_from), at = state.start, tag = "editor-start")
                When(label = stringResource(R.string.editor_to), at = state.end, tag = "editor-end")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.editor_all_day),
                        style = DoDayType.bodySoft,
                        color = colors.text,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.allDay,
                        onCheckedChange = { state.allDay = it },
                        modifier = Modifier.testTag("editor-allday"),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor-calendar")
                        .clip(DoDayShape.row)
                        .clickable(role = Role.Button) { pickingCalendar = !pickingCalendar }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.editor_calendar),
                        style = DoDayType.bodySoft,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = writable.firstOrNull { it.id == state.calendarId }?.name
                            ?: stringResource(R.string.editor_calendar_none),
                        style = DoDayType.body,
                        color = colors.text,
                    )
                }
                if (pickingCalendar) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        writable.forEach { calendar ->
                            Text(
                                text = calendar.name,
                                style = DoDayType.bodySoft,
                                color = colors.text,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calendar-choice-${calendar.id}")
                                    .clip(DoDayShape.row)
                                    .clickable(role = Role.Button) {
                                        state.calendarId = calendar.id
                                        pickingCalendar = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.place,
                    onValueChange = { state.place = it },
                    label = { Text(stringResource(R.string.editor_place)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor-place"),
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = { state.notes = it },
                    label = { Text(stringResource(R.string.editor_notes)) },
                    modifier = Modifier.fillMaxWidth().testTag("editor-notes"),
                )

                if (failed) {
                    Text(
                        text = stringResource(R.string.editor_failed),
                        style = DoDayType.small,
                        color = colors.text,
                    )
                }

                Button(
                    onClick = {
                        failed = false
                        scope.launch {
                            runCatching { writer.save(state.draft(), EditScope.ALL, null) }
                                .onSuccess { onDismiss() }
                                // A calendar can be removed in Android's settings while the
                                // sheet is open. Say so and keep what was typed.
                                .onFailure { failed = true }
                        }
                    },
                    enabled = state.savable,
                    modifier = Modifier.fillMaxWidth().testTag("editor-save"),
                ) {
                    Text(stringResource(R.string.editor_save))
                }
            }
        }
    }
}

/** One thing the line gave up: the words, and a tap to take them back. */
@Composable
private fun UnderstoodChip(text: String, kind: String, onTakeBack: () -> Unit) {
    val colors = LocalDoDayColors.current
    Text(
        text = text,
        style = DoDayType.small,
        color = colors.accentText,
        modifier = Modifier
            .testTag("chip-$kind")
            .clip(DoDayShape.chip)
            .background(colors.accentSoft)
            .clickable(role = Role.Button, onClick = onTakeBack)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** A date and time as a line of Czech, which is all this phase needs it to be. */
@Composable
private fun When(label: String, at: LocalDateTime, tag: String) {
    val colors = LocalDoDayColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = DoDayType.bodySoft, color = colors.textSecondary, modifier = Modifier.weight(1f))
        Text(
            text = DayFormats.dayHeader(at.toLocalDate()) + " " + DayFormats.time(at.toLocalTime()),
            style = DoDayType.body,
            color = colors.text,
            // The tag goes on the words rather than the row: a row does not merge what its
            // children say, so a test asking the row what it reads would get nothing.
            modifier = Modifier.testTag(tag),
        )
    }
}
