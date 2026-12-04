package cz.olda.doday.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import cz.olda.doday.MainActivity
import cz.olda.doday.R
import cz.olda.doday.notify.ReminderNotifications
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.shell.Destination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Další: the one next event, and how soon it is.
 *
 * Three sizes out of two layouts — the two one-row sizes differ only by a trailing pill, which
 * is hidden where there is no room for it. Which layout is used comes from the launcher's own
 * reported size, not from an API 31 size map, because the minimum here is 29 and a fallback
 * nobody exercises is a fallback nobody can trust.
 */
class NextWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    /** The first of these on the home screen: start watching the calendar for all of them. */
    override fun onEnabled(context: Context) = startWatching(context)

    /** The last widget anywhere has gone: `stopWatching` checks that before it stops. */
    override fun onDisabled(context: Context) = stopWatching(context)

    /** A resize is a new layout, so the launcher's own size change has to redraw. */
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
                    // No goals: this widget draws none, and asking would start the task app.
                    loadWidgetData(context, today, today.plusDays(8), withGoals = false)
                }
                val dark = data?.dark ?: withTimeoutOrNull(2_000) { oldasDarkSetting(context) }
                    ?: systemDarkOf(context)
                val content = data?.let { nextContent(it, LocalDateTime.now()) }
                val access = hasCalendarAccess(context)
                withContext(Dispatchers.Main) {
                    for (id in ids) {
                        val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
                        val h = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
                        val w = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
                        manager.updateAppWidget(
                            id,
                            nextViews(
                                context, id, content, dark,
                                tall = h >= TWO_ROW_HEIGHT_DP,
                                wide = w >= WIDE_WIDTH_DP,
                                noAccess = !access,
                            ),
                        )
                    }
                }
                // Rendering is where the events are already in hand, so this is where
                // the next wake is decided. It also heals the chain after a reboot or a
                // force-stop: the half-hourly tick renders, and rendering arms the alarm.
                scheduleWakeAt(context, nextWake(LocalDateTime.now(), data?.events.orEmpty()))
                ensureCalendarWatch(context)

            } finally {
                finished.finish()
            }
        }
    }
}

/** Below this many dp tall, Další is a single row. */
private const val TWO_ROW_HEIGHT_DP = 110

/** Below this many dp across, the one-row size has no room for the trailing "za 25 min" pill. */
private const val WIDE_WIDTH_DP = 250

private val hhmm: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm")

/**
 * What the launcher is handed.
 *
 * [content] is null when there is no calendar access: the card then carries the one line asking
 * for it, and a tap still opens the app, where the permission screen lives.
 */
internal fun nextViews(
    context: Context,
    appWidgetId: Int,
    content: NextContent?,
    dark: Boolean,
    tall: Boolean,
    wide: Boolean,
    noAccess: Boolean,
): RemoteViews {
    val layout = if (tall) R.layout.widget_next_2x2 else R.layout.widget_next_1row
    val palette = WidgetPalette.of(dark)
    val views = RemoteViews(context.packageName, layout)

    // The one-row sizes are the whole card in the calendar's colour; the 2×2 is a white card
    // with a coloured capsule inside it.
    val calendar = content?.calendar?.let { palette.calendar(it) }
    val cardColour = if (!tall && calendar != null) calendar.capsule else palette.card
    val onCard = if (!tall && calendar != null) calendar.onCapsule else palette.ink
    views.setInt(R.id.next_card, "setColorFilter", cardColour)

    if (content == null || content.empty) {
        return views.alsoEmpty(context, palette, tall, content == null && noAccess, content == null, appWidgetId)
    }

    views.setTextViewText(R.id.next_title, content.title)
    views.setTextColor(R.id.next_title, onCard)
    views.setTextViewText(R.id.next_detail, detailLine(context, content, tall, wide))
    views.setTextColor(R.id.next_detail, if (tall) palette.quietInk else onCard)
    views.setViewVisibility(R.id.next_title, View.VISIBLE)
    views.setViewVisibility(R.id.next_detail, View.VISIBLE)

    views.setInt(R.id.next_icon_circle, "setColorFilter", palette.card)
    val icon = content.icon
    views.setImageViewResource(
        R.id.next_icon,
        if (icon != null) widgetIcon(icon) else R.drawable.widget_icon_dot,
    )
    views.setInt(R.id.next_icon, "setColorFilter", calendar?.strong ?: palette.accent)

    val soon = soonLine(context, content)
    if (tall) {
        views.setTextViewText(R.id.next_time, content.start?.format(hhmm).orEmpty())
        views.setTextColor(R.id.next_time, palette.ink)
        views.setTextViewText(R.id.next_soon, soon.orEmpty())
        views.setTextColor(R.id.next_soon, palette.accentText)
        views.setInt(R.id.next_capsule, "setColorFilter", calendar?.capsule ?: palette.accentSoft)
        val after = content.after
        views.setTextViewText(
            R.id.next_after,
            if (after == null) {
                ""
            } else {
                context.getString(R.string.widget_next_after, after.first.format(hhmm), after.second)
            },
        )
        views.setTextColor(R.id.next_after, palette.quietInk)
    } else {
        views.setViewVisibility(R.id.next_soon_box, if (soon != null && wide) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.next_soon, soon.orEmpty())
        views.setTextColor(R.id.next_soon, calendar?.onCapsule ?: palette.ink)
        views.setInt(R.id.next_soon_pill, "setColorFilter", palette.card)
    }

    views.setOnClickPendingIntent(
        R.id.next_card,
        PendingIntent.getActivity(
            context,
            widgetRequestCode(WidgetKind.NEXT, appWidgetId),
            eventIntent(context, content),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )
    return views
}

/**
 * Nothing ahead, no access to look, or a read that failed: one line, and a tap into Agenda.
 *
 * Three states and three lines. The loader answers null for a denied permission, a provider
 * that misbehaves and an eight-second timeout alike, so telling him to grant access he has
 * already granted would send him to a screen with nothing to do on it.
 */
private fun RemoteViews.alsoEmpty(
    context: Context,
    palette: WidgetPalette,
    tall: Boolean,
    noAccess: Boolean,
    nothingRead: Boolean,
    appWidgetId: Int,
): RemoteViews {
    setTextViewText(
        R.id.next_title,
        context.getString(
            when {
                noAccess -> R.string.widget_no_access
                nothingRead -> R.string.widget_not_read
                else -> R.string.widget_next_empty
            },
        ),
    )
    setTextColor(R.id.next_title, palette.quietInk)
    setViewVisibility(R.id.next_detail, View.GONE)
    setImageViewResource(R.id.next_icon, R.drawable.widget_icon_dot)
    setInt(R.id.next_icon_circle, "setColorFilter", palette.accentSoft)
    setInt(R.id.next_icon, "setColorFilter", palette.quietInk)
    if (tall) {
        setTextViewText(R.id.next_time, "")
        setTextViewText(R.id.next_soon, "")
        setTextViewText(R.id.next_after, "")
        setInt(R.id.next_capsule, "setColorFilter", palette.accentSoft)
    } else {
        setViewVisibility(R.id.next_soon_box, View.GONE)
    }
    setOnClickPendingIntent(
        R.id.next_card,
        PendingIntent.getActivity(
            context,
            widgetRequestCode(WidgetKind.NEXT, appWidgetId),
            agendaIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )
    return this
}

/**
 * The line under the title, which is a different line at each size.
 *
 * At 2×2 the start time and the countdown have views of their own, so this is "do 11:30 ·
 * Zasedačka 3". The one-row sizes have neither, and this used to say "do 11:30" there too —
 * the *end* time, on the sizes whose whole job is saying when the next thing is. So 4×1, which
 * keeps its trailing countdown pill, says "10:25 – 11:30 · Zasedačka 3", and 2×1, which drops
 * the pill for want of room, says "10:25 · za 25 minut". Both are what the spec asks for.
 *
 * Whichever half there is: an event with no end and no place leaves this empty rather than
 * printing a separator with nothing either side of it.
 */
internal fun detailLine(
    context: Context,
    content: NextContent,
    tall: Boolean,
    wide: Boolean,
): String {
    val start = content.start?.format(hhmm)
    val end = content.end?.format(hhmm)
    val soon = soonLine(context, content)
    val lead = when {
        tall || start == null -> content.end?.let { context.getString(R.string.widget_next_until, end!!) }
        // Narrow: the countdown has nowhere else to go, so it comes first and the place waits.
        !wide -> return if (soon != null) context.getString(R.string.widget_next_dot, start, soon) else start
        end != null -> DayFormats.timeRange(content.start!!.toLocalTime(), content.end.toLocalTime())
        else -> start
    }
    val place = content.place
    return when {
        lead != null && place != null -> context.getString(R.string.widget_next_dot, lead, place)
        lead != null -> lead
        else -> place.orEmpty()
    }
}

/** "teď", "za 25 minut", or nothing once the start is more than an hour off. */
internal fun soonLine(context: Context, content: NextContent): String? {
    if (content.started) return context.getString(R.string.widget_next_now)
    val minutes = content.soonMinutes ?: return null
    return context.getString(
        when (czechCount(minutes)) {
            CzechCount.ONE -> R.string.widget_next_soon_one
            CzechCount.FEW -> R.string.widget_next_soon_few
            CzechCount.MANY -> R.string.widget_next_soon_many
        },
        minutes,
    )
}

/** The event's own detail screen, through the extras a tapped reminder already uses. */
internal fun eventIntent(context: Context, content: NextContent): Intent =
    Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(ReminderNotifications.EXTRA_EVENT_ID, content.eventId ?: -1L)
        .putExtra(ReminderNotifications.EXTRA_BEGIN, content.beginMillis ?: 0L)
        .putExtra(ReminderNotifications.EXTRA_ALL_DAY, false)
