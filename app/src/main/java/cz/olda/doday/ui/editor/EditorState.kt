package cz.olda.doday.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.InboxItem
import cz.olda.doday.data.Repeat
import cz.olda.doday.ui.quickadd.ASSUMED_MINUTES
import cz.olda.doday.ui.quickadd.QuickAddSpan
import cz.olda.doday.ui.quickadd.SpanKind
import cz.olda.doday.ui.quickadd.parseQuickAdd
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/**
 * What the editor sheet is holding at the moment.
 *
 * Kept out of the composable so the one rule worth protecting is in one place: the quick-add
 * line fills the fields, and the fields can then be corrected by hand. Typing in the line again
 * refills them, which is predictable in the direction that matters — the line is how Olda says
 * what he wants, and a field he edited afterwards is a correction to that, not a second source.
 */
class EditorState(
    private val prefill: LocalDateTime,
    private val now: LocalDateTime,
    /** The event being changed, if this is an edit rather than something new. */
    editing: EventDraft? = null,
    /** What a new event starts with, which Olda sets in Settings; an edited one keeps its own. */
    defaultReminder: Int = NO_REMINDER,
) {

    var line by mutableStateOf("")
        private set

    var title by mutableStateOf(editing?.title.orEmpty())

    var start by mutableStateOf(editing?.start ?: prefill)

    var end by mutableStateOf(editing?.end ?: prefill.plusHours(1))

    var allDay by mutableStateOf(editing?.allDay ?: false)

    var repeat by mutableStateOf(editing?.repeat ?: Repeat.NONE)

    /**
     * His default for something new; an event being edited keeps the reminder it has.
     *
     * Decided by the id, not by whether there is a draft at all. A draft with no id is something
     * prefilled — a captured Inbox line, an accepted suggestion — and it carries `EventDraft`'s
     * own ten minutes, which nobody chose. Reading that as "the reminder it has" sent his
     * Settings default straight past both of those paths.
     */
    var reminderMinutes by mutableStateOf(
        if (editing?.eventId == null) defaultReminder else editing.reminderMinutes,
    )

    /**
     * Null until Olda picks one, every time — an empty one is what sends a line to the Inbox.
     * An event that already exists keeps the calendar it is already in.
     */
    var calendarId by mutableStateOf(editing?.calendarId)

    var place by mutableStateOf(editing?.location.orEmpty())

    var notes by mutableStateOf(editing?.description.orEmpty())

    /** What the parser read, for the chips under the line. */
    var spans by mutableStateOf(emptyList<QuickAddSpan>())
        private set

    /** Pieces Olda has taken back, which are read as title from then on. */
    private var ignored by mutableStateOf(emptyList<IntRange>())

    fun retype(text: String) {
        line = text
        ignored = emptyList()
        reread()
    }

    /** Give a recognised word back to the title, as tapping its chip does. */
    fun unrecognise(span: QuickAddSpan) {
        ignored = ignored + listOf(span.range)
        reread()
    }

    /**
     * Whether there is anything worth keeping: a name.
     *
     * A calendar is not required — without one the line is captured into the Inbox instead,
     * which is Olda's own rule and makes this box a place to put a thought as well as an
     * appointment.
     */
    val savable: Boolean get() = title.isNotBlank()

    /**
     * What to capture when no calendar was chosen: the words, how long, and the day wished for.
     *
     * The length is zero where nothing said one. The parser gives every line an end because an
     * event must have one, and [ASSUMED_MINUTES] is its assumption rather than Olda's word —
     * carried into the Inbox it came back on the row as "1 h 0 min", which reads like a fact he
     * would then have to correct. Zero is already what the task app means by no duration, and
     * `plannables` assumes the hour back for the one place that needs a number.
     *
     * Stated means the line said so, or the sheet's own fields hold something other than that
     * hour. A length set by hand to exactly an hour is read as unstated, which costs nothing:
     * an hour is what everything downstream assumes anyway.
     */
    fun captured(): InboxItem {
        val minutes = Duration.between(start, end).toMinutes()
        val stated = minutes != ASSUMED_MINUTES ||
            spans.any { it.kind == SpanKind.LENGTH || it.kind == SpanKind.RANGE }
        return InboxItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            lengthMinutes = if (stated) minutes.toInt().coerceAtLeast(1) else 0,
            // Only when the line actually said a day; the prefill is the + button's guess, not his.
            wishedFor = start.takeIf { spans.any { span -> span.kind != SpanKind.LENGTH } },
        )
    }

    /**
     * What to write.
     *
     * [editing] is passed back in rather than kept, so the draft carries the parts of the event
     * the sheet never shows — its id and the raw repeat rule a split has to hand on verbatim.
     */
    fun draft(editing: EventDraft? = null): EventDraft = EventDraft(
        eventId = editing?.eventId,
        calendarId = calendarId,
        title = title.trim(),
        location = place.trim(),
        description = notes.trim(),
        allDay = allDay,
        start = start,
        end = end,
        repeat = repeat,
        rawRrule = editing?.rawRrule,
        reminderMinutes = reminderMinutes,
    )

    private fun reread() {
        val read = parseQuickAdd(line, now = now, prefill = prefill, ignore = ignored)
        title = read.title
        start = read.start
        end = read.end
        spans = read.spans
    }
}

@Composable
fun rememberEditorState(
    prefill: LocalDateTime,
    now: LocalDateTime,
    editing: EventDraft? = null,
    defaultReminder: Int = NO_REMINDER,
    // Keyed on the whole draft, not its id: a line captured into the Inbox has no id, so an
    // id-keyed state would hand the sheet back the one from the last time it was open —
    // empty, while the item it was asked to show sat in the list behind it.
    //
    // Not keyed on defaultReminder at all: it arrives from storage a moment after launch, and a
    // state rebuilt at that moment would take a typed line with it.
    /**
     * Bumped when the sheet must come up blank even though it is already open — the Přidat
     * widget asking for a fresh line. Without it, closing and reopening inside one composition
     * is a change the sheet never sees, and it hands back the state it had.
     */
    freshFor: Int = 0,
): EditorState = remember(prefill, now, editing, freshFor) {
    EditorState(prefill, now, editing, defaultReminder)
}

/**
 * This series' draft, moved onto the occurrence that was tapped, keeping its length.
 *
 * `loadDraft` answers with the series, whose start can be months earlier — Olda's gym began in
 * September. A sheet opened on the second of December must say December, and a save of "just
 * this one" must replace the Tuesday he was looking at rather than the series' own first.
 */
fun EventDraft.onOccurrence(occurrenceStart: LocalDateTime): EventDraft {
    val length = Duration.between(start, end)
    return copy(start = occurrenceStart, end = occurrenceStart.plus(length))
}

/**
 * The day and time the + button offers, from wherever Olda pressed it.
 *
 * On a calendar level it is the day on screen — pressing + while looking at 17 December means
 * something on the 17th, not something today — and in Agenda it is today. The time is the next
 * full hour, held at 23:00 rather than rolling into the small hours of a day he is not looking
 * at.
 */
fun prefillFor(day: LocalDate?, now: LocalDateTime): LocalDateTime {
    val nextHour = if (now.hour >= 23) LocalTime.of(23, 0) else LocalTime.of(now.hour + 1, 0)
    return LocalDateTime.of(day ?: now.toLocalDate(), nextHour)
}
