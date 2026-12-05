package cz.olda.doday.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import cz.olda.doday.R
import cz.olda.doday.notify.ReminderNotifications
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.shell.Destination

/** Day header, event, suggestion: what `getViewTypeCount` counts. */
internal const val AGENDA_VIEW_TYPES = 3

/**
 * One row of Agenda's list, as the launcher will inflate it.
 *
 * The words live here and the placement lives in `agendaContent`, so this file is Czech and
 * colour and nothing else. No `today` parameter: an [AgendaDayRow] already knows its own date
 * and whether that date is tomorrow, and a second clock here could only disagree with the first.
 */
internal fun agendaRowViews(
    context: Context,
    row: AgendaRow,
    palette: WidgetPalette,
): RemoteViews = when (row) {
    is AgendaDayRow -> dayViews(context, row, palette)
    is AgendaEventRow -> eventViews(context, row, palette)
    is AgendaSuggestionRow -> suggestionViews(context, row, palette)
}

/**
 * What a tap on this row carries into the list's template.
 *
 * Extras only, and no component: a fill-in is merged into the template's own intent, which is
 * what names the activity. Null for a day header, which is not a thing to open.
 */
internal fun agendaRowFillIn(row: AgendaRow): Intent? = when (row) {
    is AgendaDayRow -> null

    is AgendaEventRow -> Intent()
        .putExtra(ReminderNotifications.EXTRA_EVENT_ID, row.eventId)
        .putExtra(ReminderNotifications.EXTRA_BEGIN, row.beginMillis)
        .putExtra(ReminderNotifications.EXTRA_ALL_DAY, row.allDay)

    // Agenda, where the ghost sits in its gap and can be accepted with the undo the app gives.
    // The widget cannot write the event itself: accepting one is a decision with an Undo behind
    // it, and a home screen has nowhere to put an Undo.
    is AgendaSuggestionRow -> Intent().putExtra(EXTRA_OPEN_TAB, Destination.AGENDA.name)
}

private fun dayViews(context: Context, row: AgendaDayRow, palette: WidgetPalette): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_agenda_day)
    // "Zítra" or "Sobota" on the left, and the date on the right says the weekday only when the
    // left-hand word is not already it — "Sobota · sobota 5. prosince" was one word twice, and
    // TalkBack read it twice.
    val word = if (row.tomorrow) {
        context.getString(R.string.tomorrow)
    } else {
        DayFormats.weekday(row.date)
    }
    val date = if (row.tomorrow) {
        DayFormats.dayHeader(row.date)
    } else {
        DayFormats.dayAndMonth(row.date)
    }
    views.setTextViewText(R.id.agenda_day_word, word)
    views.setTextColor(R.id.agenda_day_word, palette.ink)
    views.setTextViewText(R.id.agenda_day_date, date)
    views.setTextColor(R.id.agenda_day_date, palette.quietInk)
    views.setInt(R.id.agenda_day_line, "setColorFilter", palette.lines)
    return views
}

private fun eventViews(context: Context, row: AgendaEventRow, palette: WidgetPalette): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_agenda_event)

    // Four readings of one event, decided by which of its days this row is.
    //
    // A day it swallows whole is "celý den", which is what the app's own Den does with it — and
    // what a real all-day event says. The day it ends says when, because its start belongs to
    // another day. Otherwise the start, as always.
    val wholeDay = row.allDay || (row.startsBefore && row.endsAfter)
    val until = context.getString(R.string.widget_agenda_until, DayFormats.time(row.end.toLocalTime()))
    val time = when {
        wholeDay -> context.getString(R.string.widget_agenda_all_day)
        row.startsBefore -> until
        else -> DayFormats.time(row.start.toLocalTime())
    }
    views.setTextViewText(R.id.agenda_event_time, time)
    views.setTextColor(R.id.agenda_event_time, palette.quietInk)

    views.setTextViewText(R.id.agenda_event_title, row.title)
    views.setTextColor(R.id.agenda_event_title, palette.ink)

    // When it ends, unless that is already said or not worth saying: an all-day event ends at
    // midnight and said "do 00:00" until the review, and a day the event covers whole ends
    // nothing at all. On the day it begins, that it goes on.
    val ending = when {
        wholeDay || row.startsBefore -> null
        row.endsAfter -> context.getString(R.string.widget_agenda_goes_on)
        else -> until
    }
    val place = row.place?.takeIf { it.isNotBlank() }
    views.setTextViewText(
        R.id.agenda_event_meta,
        when {
            ending == null -> place.orEmpty()
            place == null -> ending
            else -> context.getString(R.string.widget_next_dot, ending, place)
        },
    )
    views.setTextColor(R.id.agenda_event_meta, palette.quietInk)

    views.setInt(R.id.agenda_event_dot, "setColorFilter", palette.calendar(row.calendar).strong)
    agendaRowFillIn(row)?.let { views.setOnClickFillInIntent(R.id.agenda_event_root, it) }
    return views
}

private fun suggestionViews(
    context: Context,
    row: AgendaSuggestionRow,
    palette: WidgetPalette,
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_agenda_suggestion)

    views.setInt(R.id.agenda_suggestion_fill, "setColorFilter", palette.accentSoft)
    views.setInt(R.id.agenda_suggestion_border, "setColorFilter", palette.accent)

    val end = row.at.plusMinutes(row.lengthMinutes.toLong())
    views.setTextViewText(
        R.id.agenda_suggestion_slot,
        context.getString(
            R.string.widget_agenda_slot,
            DayFormats.timeRange(row.at.toLocalTime(), end.toLocalTime()),
        ),
    )
    views.setTextColor(R.id.agenda_suggestion_slot, palette.accentText)

    views.setTextViewText(
        R.id.agenda_suggestion_goal,
        context.getString(R.string.widget_agenda_goal, row.title, row.lengthMinutes),
    )
    views.setTextColor(R.id.agenda_suggestion_goal, palette.ink)

    views.setInt(R.id.agenda_suggestion_plus_circle, "setColorFilter", palette.accent)
    views.setInt(R.id.agenda_suggestion_plus_icon, "setColorFilter", palette.onAccent)
    views.setContentDescription(
        R.id.agenda_suggestion_plus,
        context.getString(R.string.widget_agenda_plan, row.title),
    )
    // The + is what plans it, as in the app: the body of a ghost opens nothing, because there is
    // no event there yet to open.
    agendaRowFillIn(row)?.let { views.setOnClickFillInIntent(R.id.agenda_suggestion_plus, it) }
    return views
}
