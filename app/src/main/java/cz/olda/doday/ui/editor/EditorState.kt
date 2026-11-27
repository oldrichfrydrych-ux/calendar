package cz.olda.doday.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.Repeat
import cz.olda.doday.ui.quickadd.QuickAddSpan
import cz.olda.doday.ui.quickadd.parseQuickAdd
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * What the editor sheet is holding at the moment.
 *
 * Kept out of the composable so the one rule worth protecting is in one place: the quick-add
 * line fills the fields, and the fields can then be corrected by hand. Typing in the line again
 * refills them, which is predictable in the direction that matters — the line is how Olda says
 * what he wants, and a field he edited afterwards is a correction to that, not a second source.
 */
class EditorState(private val prefill: LocalDateTime, private val now: LocalDateTime) {

    var line by mutableStateOf("")
        private set

    var title by mutableStateOf("")

    var start by mutableStateOf(prefill)

    var end by mutableStateOf(prefill.plusHours(1))

    var allDay by mutableStateOf(false)

    var repeat by mutableStateOf(Repeat.NONE)

    /** No reminder until Olda asks for one: Do-day is not his only calendar app. */
    var reminderMinutes by mutableStateOf(NO_REMINDER)

    /** Null until Olda picks one, every time. An empty one is what sends a line to the Inbox. */
    var calendarId by mutableStateOf<Long?>(null)

    var place by mutableStateOf("")

    var notes by mutableStateOf("")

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

    /** Whether there is anything worth writing: a name, and somewhere to put it. */
    val savable: Boolean get() = title.isNotBlank() && calendarId != null

    fun draft(): EventDraft = EventDraft(
        calendarId = calendarId,
        title = title.trim(),
        location = place.trim(),
        description = notes.trim(),
        allDay = allDay,
        start = start,
        end = end,
        repeat = repeat,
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
fun rememberEditorState(prefill: LocalDateTime, now: LocalDateTime): EditorState =
    remember(prefill, now) { EditorState(prefill, now) }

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
