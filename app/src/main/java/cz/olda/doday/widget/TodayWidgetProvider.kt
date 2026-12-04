package cz.olda.doday.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import cz.olda.doday.MainActivity
import cz.olda.doday.R
import cz.olda.doday.notify.ReminderNotifications
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.shell.Destination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Dnes: the date, the shape of the day as one bar, and the next two things on it.
 *
 * The cookie and the bar are bitmaps because neither is a shape `RemoteViews` can describe, and
 * `setViewLayoutWidth` — which would let a plain `View` stand in for a segment — arrived in API
 * 31, two versions above this app's floor. Everything made of words stays a `TextView`, so his
 * font-size setting still moves it.
 */
class TodayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    /** The first of these on the home screen: start watching the calendar for all of them. */
    override fun onEnabled(context: Context) = startWatching(context)

    /** The last widget anywhere has gone: `stopWatching` checks that before it stops. */
    override fun onDisabled(context: Context) = stopWatching(context)

    /** A resize is a new bar to draw, so the launcher's own size change has to redraw. */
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
                // Tomorrow's first capsule stands in for a half today cannot fill, so the
                // loader has to reach past midnight.
                val data = withTimeoutOrNull(8_000) {
                    // No goals: this widget draws none, and asking would start the task app.
                    loadWidgetData(context, today, today.plusDays(2), withGoals = false)
                }
                val dark = data?.dark ?: withTimeoutOrNull(2_000) { oldasDarkSetting(context) }
                    ?: systemDarkOf(context)
                val content = data?.let { todayContent(it, LocalDateTime.now()) }
                val access = hasCalendarAccess(context)
                withContext(Dispatchers.Main) {
                    for (id in ids) {
                        val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
                        val w = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
                        manager.updateAppWidget(
                            id,
                            todayViews(
                                context, id, content, today, dark,
                                widthDp = w.coerceAtLeast(DEFAULT_WIDTH_DP),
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

/** What a 4×2 is on most phones, and the floor for a bar that has to look drawn to scale. */
private const val DEFAULT_WIDTH_DP = 250

/** The card's own padding, in dp, on each side — the bar is the width that is left. */
private const val CARD_PADDING_DP = 14

/** The bar's height in dp, matching `widget_today.xml`. */
private const val BAR_HEIGHT_DP = 30

/** The cookie behind the date number, in dp, matching `widget_today.xml`. */
private const val COOKIE_DP = 46

/** Material's cookie has nine scallops here, as Měsíc draws today's. */
private const val COOKIE_SCALLOPS = 9

/** The two halves of the capsule row, outermost first. */
private val CAPSULE_IDS = listOf(
    CapsuleIds(R.id.today_first_box, R.id.today_first_pill, R.id.today_first_content,
        R.id.today_first_circle, R.id.today_first_icon, R.id.today_first_title,
        R.id.today_first_time, R.id.today_first_empty),
    CapsuleIds(R.id.today_second_box, R.id.today_second_pill, R.id.today_second_content,
        R.id.today_second_circle, R.id.today_second_icon, R.id.today_second_title,
        R.id.today_second_time, R.id.today_second_empty),
)

/** One half of the capsule row, by id, so the two halves are filled by one piece of code. */
private class CapsuleIds(
    val box: Int,
    val pill: Int,
    val content: Int,
    val circle: Int,
    val icon: Int,
    val title: Int,
    val time: Int,
    val empty: Int,
)

/** The four hour labels under the bar, in the order they are drawn. */
private val HOUR_IDS = listOf(R.id.today_hour_0, R.id.today_hour_1, R.id.today_hour_2, R.id.today_hour_3)

/**
 * What the launcher is handed.
 *
 * [content] is null when there is no calendar access: the first capsule then carries the one
 * line asking for it, and a tap still opens the app, where the permission screen lives.
 *
 * [today] is passed in rather than read from the clock so the whole card can be inflated and
 * read in a test on a day that is not today.
 */
internal fun todayViews(
    context: Context,
    appWidgetId: Int,
    content: TodayContent?,
    today: LocalDate,
    dark: Boolean,
    widthDp: Int = DEFAULT_WIDTH_DP,
    noAccess: Boolean,
): RemoteViews {
    val palette = WidgetPalette.of(dark)
    val views = RemoteViews(context.packageName, R.layout.widget_today)

    views.setInt(R.id.today_card, "setColorFilter", palette.card)
    views.setImageViewBitmap(R.id.today_cookie, cookieBitmap(context, palette))
    views.setContentDescription(R.id.today_cookie, dayDescription(today))
    views.setTextViewText(R.id.today_day, today.dayOfMonth.toString())
    views.setTextColor(R.id.today_day, palette.onAccent)
    views.setTextViewText(R.id.today_weekday, DayFormats.dayTitle(today).substringBefore(' '))
    views.setTextColor(R.id.today_weekday, palette.ink)
    views.setTextColor(R.id.today_subtitle, palette.quietInk)
    views.setInt(R.id.today_free_pill, "setColorFilter", palette.accentSoft)
    views.setTextColor(R.id.today_free, palette.accentText)

    views.setOnClickPendingIntent(
        R.id.today_card,
        PendingIntent.getActivity(
            context,
            widgetRequestCode(WidgetKind.TODAY, appWidgetId),
            agendaIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )

    if (content == null) return views.alsoNothingToShow(context, palette, noAccess)

    views.setTextViewText(
        R.id.today_subtitle,
        context.getString(
            R.string.widget_next_dot,
            content.monthAndCount.first,
            eventCount(context, content.monthAndCount.second),
        ),
    )
    val free = freeLine(context, content.freeHours)
    views.setTextViewText(R.id.today_free, free)
    views.setViewVisibility(R.id.today_free_box, View.VISIBLE)

    views.setImageViewBitmap(R.id.today_bar, barBitmap(context, content, palette, widthDp))
    views.setContentDescription(
        R.id.today_bar,
        context.getString(
            R.string.widget_today_bar,
            content.hourLabels.first(),
            content.hourLabels.last(),
            free,
        ),
    )
    views.setViewVisibility(R.id.today_bar, View.VISIBLE)
    views.setViewVisibility(R.id.today_hours, View.VISIBLE)
    HOUR_IDS.forEachIndexed { i, id ->
        views.setTextViewText(id, content.hourLabels.getOrNull(i)?.toString().orEmpty())
        views.setTextColor(id, palette.quietInk)
    }

    CAPSULE_IDS.forEachIndexed { slot, ids ->
        val capsule = content.capsules.getOrNull(slot)
        when {
            capsule != null -> views.fill(context, ids, capsule, palette, appWidgetId, slot)
            // The first half with nothing in it carries the line; a second empty half beside it
            // would say the same thing twice.
            content.capsules.size == slot ->
                views.sayEmpty(ids, context.getString(R.string.widget_today_empty), palette)
            else -> views.setViewVisibility(ids.box, View.INVISIBLE)
        }
    }
    return views
}

/** One capsule's words, colours and tap. */
private fun RemoteViews.fill(
    context: Context,
    ids: CapsuleIds,
    capsule: TodayCapsule,
    palette: WidgetPalette,
    appWidgetId: Int,
    slot: Int,
) {
    val calendar = palette.calendar(capsule.calendar)
    setViewVisibility(ids.box, View.VISIBLE)
    setViewVisibility(ids.content, View.VISIBLE)
    setViewVisibility(ids.empty, View.GONE)
    setInt(ids.pill, "setColorFilter", calendar.capsule)
    setInt(ids.circle, "setColorFilter", palette.card)
    val icon = capsule.icon
    setImageViewResource(ids.icon, if (icon != null) widgetIcon(icon) else R.drawable.widget_icon_dot)
    setInt(ids.icon, "setColorFilter", calendar.strong)
    setTextViewText(ids.title, capsule.title)
    setTextColor(ids.title, calendar.onCapsule)
    setTextViewText(ids.time, timeLine(context, capsule))
    setTextColor(ids.time, calendar.onCapsule)
    setOnClickPendingIntent(
        ids.box,
        PendingIntent.getActivity(
            context,
            capsuleRequestCode(appWidgetId, slot),
            capsuleIntent(context, capsule),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )
}

/** A half with nothing to put in it: one quiet line on the soft pill. */
private fun RemoteViews.sayEmpty(ids: CapsuleIds, line: String, palette: WidgetPalette) {
    setViewVisibility(ids.box, View.VISIBLE)
    setViewVisibility(ids.content, View.GONE)
    setViewVisibility(ids.empty, View.VISIBLE)
    setTextViewText(ids.empty, line)
    setTextColor(ids.empty, palette.quietInk)
    setInt(ids.pill, "setColorFilter", palette.accentSoft)
}

/**
 * Nothing to show: the date still stands, and one line says why.
 *
 * Two different reasons and two different lines. The loader answers null for a denied
 * permission, for a provider that misbehaves and for an eight-second timeout alike, and
 * telling him to grant access he has already granted would send him to a screen with nothing
 * to do on it — so the provider asks the permission itself and [noAccess] carries the answer.
 *
 * The bar and the hour labels go rather than draw an empty day, which would read as a day with
 * nothing in it instead of a day nobody is allowed to look at.
 */
private fun RemoteViews.alsoNothingToShow(
    context: Context,
    palette: WidgetPalette,
    noAccess: Boolean,
): RemoteViews {
    setTextViewText(R.id.today_subtitle, "")
    setViewVisibility(R.id.today_free_box, View.GONE)
    setViewVisibility(R.id.today_bar, View.GONE)
    setViewVisibility(R.id.today_hours, View.GONE)
    sayEmpty(
        CAPSULE_IDS[0],
        context.getString(if (noAccess) R.string.widget_no_access else R.string.widget_not_read),
        palette,
    )
    setViewVisibility(CAPSULE_IDS[1].box, View.GONE)
    return this
}

/** "2 události", in the Czech form the count takes. */
internal fun eventCount(context: Context, count: Int): String = context.getString(
    when (czechCount(count)) {
        CzechCount.ONE -> R.string.widget_today_events_one
        CzechCount.FEW -> R.string.widget_today_events_few
        CzechCount.MANY -> R.string.widget_today_events_many
    },
    count,
)

/** "5 h volna", or the words for none. */
internal fun freeLine(context: Context, hours: Int): String =
    if (hours <= 0) context.getString(R.string.widget_today_free_none)
    else context.getString(R.string.widget_today_free, hours)

/** "zítra 8:00", "10:00 · za 25 minut", or "13:30 – 14:15". */
internal fun timeLine(context: Context, capsule: TodayCapsule): String {
    val start = DayFormats.time(capsule.start.toLocalTime())
    if (capsule.tomorrow) return context.getString(R.string.widget_today_tomorrow, start)
    val minutes = capsule.soonMinutes
        ?: return DayFormats.timeRange(capsule.start.toLocalTime(), capsule.end.toLocalTime())
    val soon = context.getString(
        when (czechCount(minutes)) {
            CzechCount.ONE -> R.string.widget_next_soon_one
            CzechCount.FEW -> R.string.widget_next_soon_few
            CzechCount.MANY -> R.string.widget_next_soon_many
        },
        minutes,
    )
    return context.getString(R.string.widget_next_dot, start, soon)
}

/** "Čtvrtek 3. prosince", for the cookie that has only a number on it. */
internal fun dayDescription(date: LocalDate): String =
    DayFormats.dayHeader(date).replaceFirstChar { it.titlecase(DayFormats.czech) }

/** The event's own detail screen, through the extras a tapped reminder already uses. */
internal fun capsuleIntent(context: Context, capsule: TodayCapsule): Intent =
    Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(ReminderNotifications.EXTRA_EVENT_ID, capsule.eventId)
        .putExtra(ReminderNotifications.EXTRA_BEGIN, capsule.beginMillis)
        .putExtra(ReminderNotifications.EXTRA_ALL_DAY, false)

/** Anywhere but a capsule: the day's own list. */
internal fun capsuleRequestCode(appWidgetId: Int, slot: Int): Int =
    widgetRequestCode(WidgetKind.TODAY, appWidgetId) or ((slot + 1) shl 24)

/** The tab Dnes is a window onto. */
internal fun agendaIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(EXTRA_OPEN_TAB, Destination.AGENDA.name)

/** The scalloped disc the date number sits on, at the size the layout gives it. */
private fun cookieBitmap(context: Context, palette: WidgetPalette): Bitmap {
    val size = dp(context, COOKIE_DP)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent }
    val half = size / 2f
    Canvas(bmp).drawPath(cookie(half, half, half, COOKIE_SCALLOPS), paint)
    return bmp
}

/**
 * The day as one bar: the window, what is already behind the clock, every event on it, and a
 * tick where now is.
 *
 * Positions arrive as fractions of Olda's own window, so this only multiplies them by the width
 * it was handed — the arithmetic that decided them is in `todayContent`, where it is tested.
 */
private fun barBitmap(
    context: Context,
    content: TodayContent,
    palette: WidgetPalette,
    widthDp: Int,
): Bitmap {
    val w = dp(context, widthDp - CARD_PADDING_DP * 2).coerceAtLeast(1)
    val h = dp(context, BAR_HEIGHT_DP).coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = h / 2f

    paint.color = palette.accentSoft
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)

    // What is already behind the clock, greyed before anything is drawn on top of it.
    if (content.goneFraction > 0f) {
        paint.color = palette.lines
        canvas.drawRoundRect(RectF(0f, 0f, w * content.goneFraction, h.toFloat()), r, r, paint)
    }

    val inset = h * .18f
    for (segment in content.segments) {
        paint.color = palette.calendar(segment.calendar).strong
        val from = w * segment.fromFraction
        val to = (w * segment.toFraction).coerceAtLeast(from + inset)
        canvas.drawRoundRect(RectF(from, inset, to, h - inset), inset, inset, paint)
    }

    content.nowFraction?.let { at ->
        paint.color = palette.nowLine
        val x = (w * at).coerceIn(1.5f, w - 1.5f)
        canvas.drawRoundRect(RectF(x - 1.5f, 0f, x + 1.5f, h.toFloat()), 1.5f, 1.5f, paint)
    }
    return bmp
}

private fun dp(context: Context, v: Int): Int = TypedValue
    .applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics)
    .toInt()
