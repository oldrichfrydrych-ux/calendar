package cz.olda.doday.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EditScope
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.EventWriter
import cz.olda.doday.data.InboxItem
import cz.olda.doday.data.Repeat
import cz.olda.doday.ui.common.Choice
import cz.olda.doday.ui.common.Picked
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.quickadd.quickAddStyles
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
    /** The event being changed, already moved onto the occurrence tapped; null when making one. */
    editing: EventDraft? = null,
    /** Which occurrence that was, for the two scopes that need to know. */
    occurrenceStart: Long? = null,
    /** Where a line with no calendar goes. */
    onCapture: suspend (InboxItem) -> Unit = {},
    /** Called when an event was actually written, which is how a captured line stops being one. */
    onSaved: () -> Unit = {},
    /** What a new event starts with; an edited one keeps the reminder it already has. */
    defaultReminderMinutes: Int = NO_REMINDER,
    /** Where to grow out of, in root coordinates: the + button, or where the ghost was dropped. */
    anchor: Offset? = null,
    /**
     * Put the keyboard straight on the quick-add line.
     *
     * True only when the Přidat widget opened this: its pill looks like a text field, so one
     * tap has to be one tap. Inside the app the sheet opens unfocused, because he may be
     * reaching for a picker rather than the words.
     */
    focusLine: Boolean = false,
    /**
     * Bumped by the shell every time a widget asks for the editor, so a sheet that is already
     * open comes up blank. `editorOpen` going false and true again inside one composition is a
     * change the sheet never observes.
     */
    freshFor: Int = 0,
) {
    val colors = LocalDoDayColors.current
    val scope = rememberCoroutineScope()
    // The clock and the prefill, frozen for the life of one opening.
    //
    // The shell keeps `now` current to the minute so the now line can move, and `prefill` is
    // derived from it, so it turns with the hour. Both were keys of the editor's state: the turn
    // of a minute built a fresh one and the sheet quietly forgot what Olda had typed into it.
    // The parser still reads "zítra" against the clock the sheet opened at, which is the clock
    // he was looking at when he typed.
    val opened = remember(visible, editing, freshFor) { prefill to now }
    val state = rememberEditorState(opened.first, opened.second, editing, defaultReminderMinutes, freshFor)
    val focus = LocalFocusManager.current
    val lineFocus = remember { FocusRequester() }

    // One request per opening: the sheet animates in, so the field has to exist before it can
    // take focus, and asking again while it is already open would snatch the cursor back from
    // whatever field he moved to.
    LaunchedEffect(visible, focusLine) {
        if (visible && focusLine) runCatching { lineFocus.requestFocus() }
    }
    var picking by remember { mutableStateOf<Picking?>(null) }
    // The sheet's own bounds, remembered across openings so the growth has a fraction to turn
    // about rather than a guess. See `growthOrigin`.
    var sheet by remember { mutableStateOf<Rect?>(null) }
    val origin = growthOrigin(anchor, sheet)
    var failed by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    // Only a series has anything to ask about; a one-off event has one occurrence and that is
    // the whole of it.
    val repeating = !editing?.rawRrule.isNullOrBlank()

    fun write(editScope: EditScope) {
        failed = false
        asking = false
        scope.launch {
            runCatching { writer.save(state.draft(editing), editScope, occurrenceStart) }
                .onSuccess {
                    onSaved()
                    onDismiss()
                }
                // A calendar can be removed in Android's settings while the sheet is open.
                .onFailure { failed = true }
        }
    }

    /**
     * No calendar chosen, so this is a capture rather than a commitment.
     *
     * Olda's decision: "always pick; if none is given, the event goes to the Inbox." The day
     * and time the line mentioned travel with it as a wish, which is what Phase 5's Plán will
     * turn into a real slot.
     */
    fun capture() {
        failed = false
        scope.launch {
            runCatching { onCapture(state.captured()) }
                .onSuccess { onDismiss() }
                .onFailure { failed = true }
        }
    }

    // A calendar he changed is not an answer one occurrence can give: the provider ignores a
    // calendar on an exception row and reports success, so the change would be thrown away
    // quietly. The question is asked without that answer, and says why.
    val calendarMoved = editing != null && state.calendarId != editing.calendarId
    ScopeDialog(
        visible = asking,
        onPick = { write(it) },
        onDismiss = { asking = false },
        scopes = if (calendarMoved) {
            listOf(EditScope.THIS_AND_FOLLOWING, EditScope.ALL)
        } else {
            EditScope.entries
        },
        note = if (calendarMoved) stringResource(R.string.scope_calendar_moved) else null,
    )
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
            // Out of the place it was asked for, when there is one: the + button under the
            // finger, or wherever the ghost was dropped. `docs/design.md` has promised this
            // since Phase 0. With nothing to grow from — the Inbox, the detail screen's
            // Upravit — it slides up from the bottom as it always has.
            enter = if (anchor != null) {
                scaleIn(Motion.move(), initialScale = 0.4f, transformOrigin = origin) +
                    fadeIn(Motion.quick())
            } else {
                slideInVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } +
                    fadeIn(Motion.quick())
            },
            exit = slideOutVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } +
                fadeOut(Motion.quick()),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("screen-editor")
                    // Measured so the next opening can grow from the right fraction of it; the
                    // very first one has nothing to measure and comes up from the bottom.
                    .onGloballyPositioned { sheet = it.boundsInRoot() }
                    .clip(DoDayShape.sheet)
                    .background(colors.card)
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
                    color = colors.ink,
                )

                // Only when making something new. On an edit the line would re-read the fields
                // from a sentence Olda never typed, which for a series is the careless writing
                // this phase exists to prevent.
                if (editing == null) {
                // What the line understood, coloured where it was typed. The chips below keep
                // the tap that gives a word back: inside an editable line a tap belongs to the
                // cursor, and taking that away to strip a recognition would cost more than it
                // gave. A `VisualTransformation` changes only what is painted, so the text the
                // field holds — and the offsets every keystroke is measured in — are untouched.
                var seen by remember { mutableStateOf(emptySet<IntRange>()) }
                var popped by remember { mutableStateOf(emptySet<IntRange>()) }
                val pop = remember { Animatable(0f) }
                LaunchedEffect(state.spans) {
                    val claimed = state.spans.map { it.range }.toSet()
                    val fresh = claimed - seen
                    seen = claimed
                    if (fresh.isNotEmpty()) {
                        // Only the words that have just arrived, and only to 106 %: a line
                        // being typed changes its mind often, and everything popping at once
                        // on every keystroke would be a line that will not sit still.
                        popped = fresh
                        pop.snapTo(0f)
                        pop.animateTo(1f, Motion.playful())
                        pop.animateTo(0f, Motion.quick())
                        popped = emptySet()
                    }
                }
                OutlinedTextField(
                    value = state.line,
                    onValueChange = { state.retype(it) },
                    placeholder = { Text(stringResource(R.string.editor_line_hint)) },
                    singleLine = true,
                    visualTransformation = { typed ->
                        TransformedText(
                            quickAddStyles(typed.text, state.spans, colors.accent, popped, pop.value),
                            OffsetMapping.Identity,
                        )
                    },
                    // Done puts the keyboard away, which is what the line is for: one sentence
                    // and then the fields. Without it the keyboard sits over half the sheet,
                    // including the pickers.
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(lineFocus).testTag("editor-line"),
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
                }

                OutlinedTextField(
                    value = state.title,
                    onValueChange = { state.title = it },
                    label = { Text(stringResource(R.string.editor_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor-title"),
                )

                WhenRow(
                    label = stringResource(R.string.editor_from),
                    at = state.start,
                    allDay = state.allDay,
                    tag = "editor-start",
                ) { picked ->
                    // Moving an event is not resizing it: the end follows and the length holds.
                    val (start, end) = movedStart(state.start, state.end, picked)
                    state.start = start
                    state.end = end
                }
                WhenRow(
                    label = stringResource(R.string.editor_to),
                    at = state.end,
                    allDay = state.allDay,
                    tag = "editor-end",
                ) { picked ->
                    state.end = movedEnd(state.start, state.end, picked)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.editor_all_day),
                        style = DoDayType.bodySoft,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.allDay,
                        onCheckedChange = { on ->
                            state.allDay = on
                            // A 22:00-01:00 event made all-day is one day off, not two.
                            if (on) state.end = allDayEnd(state.start, state.end)
                        },
                        modifier = Modifier.testTag("editor-allday"),
                    )
                }

                Picked(
                    label = stringResource(R.string.editor_repeat),
                    value = stringResource(state.repeat.labelRes),
                    tag = "editor-repeat",
                    open = picking == Picking.REPEAT,
                    onOpen = { picking = if (picking == Picking.REPEAT) null else Picking.REPEAT },
                ) {
                    Repeat.entries.forEach { repeat ->
                        Choice(
                            text = stringResource(repeat.labelRes),
                            tag = "repeat-choice-${repeat.name}",
                        ) {
                            state.repeat = repeat
                            picking = null
                        }
                    }
                }

                Picked(
                    label = stringResource(R.string.editor_reminder),
                    value = reminderWording(state.reminderMinutes).say(),
                    tag = "editor-reminder",
                    open = picking == Picking.REMINDER,
                    onOpen = { picking = if (picking == Picking.REMINDER) null else Picking.REMINDER },
                ) {
                    reminderOffsets().forEach { minutes ->
                        Choice(
                            text = reminderWording(minutes).say(),
                            tag = "reminder-choice-$minutes",
                        ) {
                            state.reminderMinutes = minutes
                            picking = null
                        }
                    }
                }

                Picked(
                    label = stringResource(R.string.editor_calendar),
                    value = writable.firstOrNull { it.id == state.calendarId }?.name
                        ?: stringResource(R.string.editor_calendar_none),
                    tag = "editor-calendar",
                    open = picking == Picking.CALENDAR,
                    onOpen = { picking = if (picking == Picking.CALENDAR) null else Picking.CALENDAR },
                ) {
                    writable.forEach { calendar ->
                        Choice(text = calendar.name, tag = "calendar-choice-${calendar.id}") {
                            state.calendarId = calendar.id
                            picking = null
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
                        color = colors.ink,
                    )
                }

                Button(
                    onClick = {
                        when {
                            // Nothing to put it in: it is something captured, not an event.
                            state.calendarId == null -> capture()
                            // A series asks first; everything else is one occurrence anyway.
                            repeating -> asking = true
                            else -> write(EditScope.ALL)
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

/** Which of the three pickers is open; one at a time, so the sheet never grows two lists. */
private enum class Picking { REPEAT, REMINDER, CALENDAR }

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

