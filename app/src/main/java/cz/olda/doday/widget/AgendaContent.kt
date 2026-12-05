package cz.olda.doday.widget

import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.inbox.counted
import cz.olda.doday.ui.inbox.ghostsFor
import cz.olda.doday.ui.inbox.periodOf
import java.time.LocalDate
import java.time.LocalDateTime

/** A marker, not words: the provider turns it into "Do neděle nic" with the day it names. */
internal const val NOTHING_AHEAD = "NOTHING_AHEAD"

/** Today and the six days after it, which is what the card is about. */
internal const val AGENDA_DAYS = 7

/**
 * Where the list stops.
 *
 * The launcher holds every row it has been handed and asks for them one at a time, so a list of
 * hundreds is memory in the launcher's process and one call across processes each. Sixty is far
 * more than a 4×4 card scrolls through.
 *
 * This said "one Binder transaction, about a megabyte for all of them together" until the
 * review on 5 December. That limit is real, but it belongs to `RemoteCollectionItems`, where
 * the rows travel together — and part three deliberately does not use it. With a
 * `RemoteViewsService` each row crosses on its own, so the cap is about cost, not a crash.
 */
internal const val AGENDA_MAX_ROWS = 60

/** One line of the card. Three shapes, which is what `getViewTypeCount` counts. */
internal sealed interface AgendaRow

/**
 * The day a run of rows belongs to.
 *
 * Today never gets one — the card's own header already names it. [tomorrow] is carried rather
 * than worked out again by the provider, so "Zítra" and a weekday name are decided once.
 */
internal class AgendaDayRow(val date: LocalDate, val tomorrow: Boolean) : AgendaRow

/** An event, as the home screen needs it: when, what, where, and which calendar's colour. */
internal class AgendaEventRow(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val allDay: Boolean,
    /**
     * Whether the event had already begun before the day this row sits on, and whether it runs
     * on past the end of it.
     *
     * A multi-day event gets a row on each of its days, and [start] and [end] belong to the
     * first and the last of them. Without these two, a Friday-to-Monday trip read "18:00 · do
     * 09:00" on the Saturday between — two times that happen on neither of that row's hours.
     * Worked out where the day is known, because the row is drawn without one.
     */
    val startsBefore: Boolean,
    val endsAfter: Boolean,
    val place: String?,
    /** `CalendarColor.name`: the provider turns it into the strong colour. */
    val calendar: String,
    val eventId: Long,
    val beginMillis: Long,
) : AgendaRow

/** A goal suggestion sitting in the gap it would fill, as Agenda draws it as a ghost. */
internal class AgendaSuggestionRow(
    val goalId: String,
    val title: String,
    val at: LocalDateTime,
    val lengthMinutes: Int,
) : AgendaRow

/**
 * What Agenda says, as plain data.
 *
 * No Android and no words that are not already date names: every decision about which day a row
 * belongs to and what order rows come in is settled here, and so can be checked without a phone.
 */
internal class AgendaContent(
    val date: LocalDate,
    val freeHours: Int,
    val rows: List<AgendaRow>,
    /**
     * [NOTHING_AHEAD] and the last day as ISO-8601: what the card says in place of a list.
     *
     * Always set, whether or not these rows are empty. Whether the list is empty is not this
     * reader's to know — the launcher asks the rows service separately, and the day it finds
     * can be a day this read did not have. When those two disagreed the card showed a header
     * over a blank body with no line in it at all.
     */
    val emptyLabel: String,
)

/** Events sort before suggestions when they begin in the same minute. */
private const val RANK_EVENT = 0
private const val RANK_SUGGESTION = 1

/**
 * The card's rows, in the order they are drawn.
 *
 * [ghosts] defaults to the suggestions the Inbox itself would make, and the app's callers leave
 * it alone — the whole point of `ghostsFor` living in one place is that the home screen and the
 * Agenda screen cannot offer two different Tuesdays. It is a parameter because the ordering this
 * function owns cannot otherwise be tested: `slots` only ever places a ghost where nothing sits,
 * so a suggestion and an event beginning in the same minute is unreachable through it.
 */
internal fun agendaContent(
    data: WidgetData,
    now: LocalDateTime,
    days: Int = AGENDA_DAYS,
    maxRows: Int = AGENDA_MAX_ROWS,
    ghosts: List<Ghost> = ghostsOf(data, now),
): AgendaContent {
    val today = now.toLocalDate()
    val lastDay = today.plusDays((days - 1).coerceAtLeast(0).toLong())

    val rows = mutableListOf<AgendaRow>()
    for (i in 0 until days) {
        val day = today.plusDays(i.toLong())
        val onDay = dayRows(data, ghosts, day, today, now)
        if (onDay.isEmpty()) continue
        // Today is the one day with no header: the card's own header already names it.
        if (day != today) rows += AgendaDayRow(day, tomorrow = day == today.plusDays(1))
        rows += onDay
    }

    // What the card is handed, which is the cut list: a cut that drops a trailing header can
    // leave it with no rows at all, which is why the line that stands in for a list travels
    // with every read and not only with an empty one.
    val drawn = capped(rows, maxRows)
    return AgendaContent(
        date = today,
        freeHours = freeMinutesOn(today, data.events, data.choices, now, data.window) / 60,
        rows = drawn,
        emptyLabel = "$NOTHING_AHEAD:$lastDay",
    )
}

/**
 * The same, and null rather than a throw.
 *
 * Every caller is a widget, where a throw is not an exception anybody sees: it escapes a
 * coroutine with no handler, takes the process down, and leaves a card on the wallpaper that
 * will not come back until the phone is rebooted. [build] is a parameter so that the guard
 * itself can be tested — nothing else passes it.
 */
internal fun agendaContentOrNull(
    data: WidgetData,
    now: LocalDateTime,
    build: (WidgetData, LocalDateTime) -> AgendaContent = { d, n -> agendaContent(d, n) },
): AgendaContent? = runCatching { build(data, now) }.getOrNull()

/**
 * One day's rows: all-day things first, then everything else by the clock.
 *
 * Today keeps only what has not ended — an event in progress is still part of now, which is why
 * this asks about the end and not the start.
 */
private fun dayRows(
    data: WidgetData,
    ghosts: List<Ghost>,
    day: LocalDate,
    today: LocalDate,
    now: LocalDateTime,
): List<AgendaRow> {
    val onDay = data.events
        .filter { it.occursOn(day) }
        .filter { day != today || it.end.isAfter(now) }

    val allDay = onDay.filter { it.allDay }.map { row(it, data, day) }
    val timed = onDay.filterNot { it.allDay }
        .map { Triple(it.start, RANK_EVENT, row(it, data, day) as AgendaRow) }
    val suggested = ghosts
        .filter { it.at.toLocalDate() == day }
        .map {
            Triple(
                it.at,
                RANK_SUGGESTION,
                AgendaSuggestionRow(it.goalId, it.title, it.at, it.lengthMinutes) as AgendaRow,
            )
        }

    val rest = (timed + suggested)
        .sortedWith(compareBy({ it.first }, { it.second }))
        .map { it.third }
    return allDay + rest
}

private fun row(instance: EventInstance, data: WidgetData, day: LocalDate) = AgendaEventRow(
    title = instance.title,
    start = instance.start,
    end = instance.end,
    allDay = instance.allDay,
    // `firstDay` and `lastDay` rather than the raw dates: they are where the app decides that an
    // event ending as the day turns ends that day and does not touch the next one.
    startsBefore = day.isAfter(instance.firstDay),
    endsAfter = day.isBefore(instance.lastDay),
    place = instance.location?.takeIf { it.isNotBlank() },
    calendar = data.colorOf(instance).name,
    eventId = instance.eventId,
    beginMillis = instance.beginMillis,
)

/**
 * The list, cut to what one transaction can carry.
 *
 * A cut can leave a day header with nothing under it, which would read as a day that has
 * something on it and then does not, so a trailing header goes with the rows it lost.
 */
private fun capped(rows: List<AgendaRow>, maxRows: Int): List<AgendaRow> =
    rows.take(maxRows.coerceAtLeast(0)).dropLastWhile { it is AgendaDayRow }

/** The suggestions the Inbox itself would make for this day and the six after it. */
private fun ghostsOf(data: WidgetData, now: LocalDateTime): List<Ghost> {
    val today = now.toLocalDate()
    return ghostsFor(
        goals = data.goals,
        counted = { goal -> counted(goal, data.events, periodOf(goal, today)).size },
        instances = data.events,
        choices = data.choices,
        now = now,
        window = data.window,
    )
}
