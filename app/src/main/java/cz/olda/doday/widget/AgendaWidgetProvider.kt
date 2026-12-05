package cz.olda.doday.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import cz.olda.doday.MainActivity
import cz.olda.doday.R
import cz.olda.doday.ui.format.DayFormats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime

/** The list's own template. */
internal const val AGENDA_SLOT_TEMPLATE = 0

/** The header's add button. */
internal const val AGENDA_SLOT_PLUS = 1

/** The header itself. */
internal const val AGENDA_SLOT_HEADER = 2

/**
 * One request code per tap on one placed Agenda card.
 *
 * Three taps on one widget, so the kind and the id are not enough on their own: the slot sits
 * above both, as `TodayWidgetProvider` already does for its two capsules.
 */
internal fun agendaRequestCode(appWidgetId: Int, slot: Int): Int =
    widgetRequestCode(WidgetKind.AGENDA, appWidgetId) or ((slot + 1) shl 24)

/**
 * Agenda: today from now on and the next six days, as a list that scrolls.
 *
 * The one widget of the five that is not a card of fixed parts. Its rows come from
 * `AgendaRowsService`, which the launcher binds and asks for one `RemoteViews` at a time; this
 * file draws the header, points the list at that service, and hands out the three taps.
 */
class AgendaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    /** The first of these on the home screen: start watching the calendar for all of them. */
    override fun onEnabled(context: Context) = startWatching(context)

    /** The last widget anywhere has gone: `stopWatching` checks that before it stops. */
    override fun onDisabled(context: Context) = stopWatching(context)

    /**
     * Midnight, a corrected clock, a new timezone.
     *
     * `AppWidgetProvider` answers the `APPWIDGET_*` actions and drops everything else, so the
     * three the manifest asks for reach the card only through here. Měsíc does the same for two
     * of them; Agenda needs all three, because at midnight every header moves down a day.
     */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (!agendaRedrawOn(intent.action)) return
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, AgendaWidgetProvider::class.java))
        if (ids.isNotEmpty()) render(context, manager, ids)
    }

    /** A taller card scrolls less, but the header's free-hours line is the same: redraw anyway. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        render(context, manager, intArrayOf(appWidgetId))
    }

    private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val finished = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val today = LocalDate.now()
                val data = withTimeoutOrNull(8_000) {
                    loadWidgetData(context, agendaFrom(today), agendaTo(today))
                }
                val dark = data?.dark ?: withTimeoutOrNull(2_000) { oldasDarkSetting(context) }
                    ?: systemDarkOf(context)
                val access = hasCalendarAccess(context)
                val content = data?.let { agendaContentOrNull(it, LocalDateTime.now()) }
                // Held for the rows service, which the launcher asks a moment from now: the same
                // read draws the header and the list, so they cannot disagree and the task app
                // is not started twice for one refresh.
                AgendaSnapshot.put(data, LocalDateTime.now())
                withContext(Dispatchers.Main) {
                    for (id in ids) {
                        manager.updateAppWidget(
                            id,
                            agendaViews(context, id, content, dark, noAccess = !access),
                        )
                    }
                    // The card and its rows are drawn by two different processes, so telling the
                    // launcher the card changed says nothing about the list inside it.
                    manager.notifyAppWidgetViewDataChanged(ids, R.id.agenda_list)
                }
                scheduleWakeAt(context, nextWake(LocalDateTime.now(), data?.events.orEmpty()))
                ensureCalendarWatch(context)
            } finally {
                finished.finish()
            }
        }
    }
}

/**
 * What the launcher is handed.
 *
 * [content] is null when the day could not be read at all, and [noAccess] says whether the
 * permission is why — telling him to grant access he has already granted would send him to a
 * screen with nothing to do on it. With no content there is no list either: the adapter is left
 * unset, because a list pointed at a service that cannot answer is a spinner that never stops.
 */
internal fun agendaViews(
    context: Context,
    appWidgetId: Int,
    content: AgendaContent?,
    dark: Boolean,
    noAccess: Boolean,
): RemoteViews {
    val palette = WidgetPalette.of(dark)
    val views = RemoteViews(context.packageName, R.layout.widget_agenda)

    views.setInt(R.id.agenda_card, "setColorFilter", palette.card)
    views.setTextViewText(R.id.agenda_title, context.getString(R.string.widget_today_label))
    views.setTextColor(R.id.agenda_title, palette.ink)
    views.setTextColor(R.id.agenda_date, palette.quietInk)
    views.setTextColor(R.id.agenda_empty, palette.quietInk)
    views.setInt(R.id.agenda_plus_circle, "setColorFilter", palette.accent)
    views.setInt(R.id.agenda_plus_icon, "setColorFilter", palette.onAccent)
    views.setContentDescription(R.id.agenda_plus, context.getString(R.string.widget_add_plus_label))

    views.setOnClickPendingIntent(
        R.id.agenda_plus,
        activity(context, appWidgetId, AGENDA_SLOT_PLUS, addIntent(context)),
    )
    views.setOnClickPendingIntent(
        R.id.agenda_header,
        activity(context, appWidgetId, AGENDA_SLOT_HEADER, agendaIntent(context)),
    )

    if (content == null) {
        views.setTextViewText(R.id.agenda_date, "")
        views.setViewVisibility(R.id.agenda_list, View.GONE)
        views.setViewVisibility(R.id.agenda_empty, View.VISIBLE)
        views.setTextViewText(
            R.id.agenda_empty,
            context.getString(if (noAccess) R.string.widget_no_access else R.string.widget_not_read),
        )
        return views
    }

    views.setTextViewText(R.id.agenda_date, dateLine(context, content))
    views.setTextViewText(R.id.agenda_empty, emptyLine(context, content.emptyLabel))
    views.setViewVisibility(R.id.agenda_list, View.VISIBLE)

    // One intent per placed card, told apart by its own data: two Agenda widgets on one home
    // screen would otherwise share a single adapter and so a single day.
    val rows = Intent(context, AgendaRowsService::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    rows.data = Uri.parse(rows.toUri(Intent.URI_INTENT_SCHEME))
    views.setRemoteAdapter(R.id.agenda_list, rows)
    views.setEmptyView(R.id.agenda_list, R.id.agenda_empty)

    // Mutable, and it has to be: the launcher fills each row's extras into this one intent, and
    // an immutable template would arrive at the activity with none of them. The component is
    // pinned to MainActivity, so what a row can change is the extras and nothing else.
    views.setPendingIntentTemplate(
        R.id.agenda_list,
        PendingIntent.getActivity(
            context,
            agendaRequestCode(appWidgetId, AGENDA_SLOT_TEMPLATE),
            agendaRowTemplateIntent(context),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )
    return views
}

/**
 * The intent every row's tap is merged into.
 *
 * The app and nothing more. A fill-in only adds to this one — `Intent.fillIn` never takes
 * anything out — so a template that asked for the Agenda tab asked for it on top of every row's
 * extras: the shell would open the tapped event's detail and the tab switch arriving behind it
 * would pop the detail straight off again. An event row opened the Agenda list instead of the
 * event. A row that wants a tab says so in its own fill-in, as the suggestion row does; a row
 * that wants an event says that, as Další's capsule does.
 */
internal fun agendaRowTemplateIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

private fun activity(context: Context, appWidgetId: Int, slot: Int, intent: Intent): PendingIntent =
    PendingIntent.getActivity(
        context,
        agendaRequestCode(appWidgetId, slot),
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

/** "čtvrtek 3. prosince · 8 h volna", in the words Dnes already uses for the figure. */
private fun dateLine(context: Context, content: AgendaContent): String {
    val free = if (content.freeHours > 0) {
        context.getString(R.string.widget_today_free, content.freeHours)
    } else {
        context.getString(R.string.widget_today_free_none)
    }
    return context.getString(R.string.widget_next_dot, DayFormats.dayHeader(content.date), free)
}

/**
 * "Do středy nic", or nothing to say.
 *
 * The weekday is taken from an array rather than from `getDisplayName`, because Czech puts the
 * day in the genitive after "do" and the platform only knows the nominative.
 */
private fun emptyLine(context: Context, label: String): String {
    if (!label.startsWith(NOTHING_AHEAD)) return ""
    val day = runCatching { LocalDate.parse(label.substringAfter(':')) }.getOrNull() ?: return ""
    val names = context.resources.getStringArray(R.array.widget_agenda_weekday_genitive)
    val name = names.getOrNull(day.dayOfWeek.value - 1) ?: return ""
    return context.getString(R.string.widget_agenda_empty, name)
}
