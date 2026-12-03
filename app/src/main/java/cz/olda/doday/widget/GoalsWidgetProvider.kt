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
import cz.olda.doday.data.GoalPeriod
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
 * Cíle: the standing goals and how far through the week or the month each one is.
 *
 * Every figure is the Inbox's own, counted by `goalsContent` from the Inbox's own functions.
 * This file turns them into Czech, draws the rings, and sends a tap to the Inbox tab.
 */
class GoalsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    /** The first of these on the home screen: start watching the calendar for all of them. */
    override fun onEnabled(context: Context) = startWatching(context)

    /** The last widget anywhere has gone: `stopWatching` checks that before it stops. */
    override fun onDisabled(context: Context) = stopWatching(context)

    /** Taller fits more rows, so the launcher's own size change has to redraw. */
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
                // A monthly goal is counted over the whole calendar month, so the loader has to
                // reach from its first day to its last whatever today is.
                val data = withTimeoutOrNull(8_000) {
                    loadWidgetData(
                        context,
                        today.withDayOfMonth(1).minusDays(7),
                        today.withDayOfMonth(today.lengthOfMonth()).plusDays(7),
                    )
                }
                val dark = data?.dark ?: withTimeoutOrNull(2_000) { oldasDarkSetting(context) }
                    ?: systemDarkOf(context)
                val access = hasCalendarAccess(context)
                withContext(Dispatchers.Main) {
                    for (id in ids) {
                        val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
                        val h = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
                        val content = data?.let { goalsContent(it, today, rowsThatFit(h)) }
                        manager.updateAppWidget(
                            id,
                            goalsViews(context, id, content, today, dark, noAccess = !access),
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

/** The five row slots `widget_goals.xml` holds. */
private val ROW_IDS = listOf(R.id.goals_row_0, R.id.goals_row_1, R.id.goals_row_2, R.id.goals_row_3, R.id.goals_row_4)
private val RING_IDS = listOf(R.id.goals_ring_0, R.id.goals_ring_1, R.id.goals_ring_2, R.id.goals_ring_3, R.id.goals_ring_4)
private val NAME_IDS = listOf(R.id.goals_name_0, R.id.goals_name_1, R.id.goals_name_2, R.id.goals_name_3, R.id.goals_name_4)
private val COUNT_IDS = listOf(R.id.goals_count_0, R.id.goals_count_1, R.id.goals_count_2, R.id.goals_count_3, R.id.goals_count_4)

/** The header and the card's own padding, in dp: what is left is rows. */
private const val HEADER_DP = 48

/** One row, in dp, as `widget_goals.xml` lays it out. */
private const val ROW_DP = 41

/** How many rows a 2×2 holds, and the floor for a card too short to measure. */
private const val ROWS_AT_2X2 = 3

/** The ring beside a goal, in dp, matching `widget_goals.xml`. */
private const val RING_DP = 30

/** How thick the ring is drawn, as a share of its own size. */
private const val RING_STROKE = .14f

/** How many rows a card this many dp tall has room for. */
internal fun rowsThatFit(heightDp: Int): Int =
    if (heightDp <= 0) ROWS_AT_2X2
    else ((heightDp - HEADER_DP) / ROW_DP).coerceIn(1, ROW_IDS.size)

/**
 * What the launcher is handed.
 *
 * [content] is null when the day could not be read — a goal's progress is counted from the
 * calendar, so without it there is nothing to count. Two reasons and two lines: [noAccess]
 * says whether the permission is the reason, because telling him to grant access he has
 * already granted would send him to a screen with nothing to do on it.
 *
 * [today] is passed in rather than read from the clock so the whole card can be inflated and
 * read in a test on a day that is not today.
 */
internal fun goalsViews(
    context: Context,
    appWidgetId: Int,
    content: GoalsContent?,
    today: LocalDate,
    dark: Boolean,
    noAccess: Boolean,
): RemoteViews {
    val palette = WidgetPalette.of(dark)
    val views = RemoteViews(context.packageName, R.layout.widget_goals)

    views.setInt(R.id.goals_card, "setColorFilter", palette.card)
    views.setTextViewText(R.id.goals_title, context.getString(R.string.widget_goals_title))
    views.setTextColor(R.id.goals_title, palette.ink)
    views.setTextColor(R.id.goals_period, palette.quietInk)
    views.setTextColor(R.id.goals_empty, palette.quietInk)
    views.setOnClickPendingIntent(
        R.id.goals_card,
        PendingIntent.getActivity(
            context,
            widgetRequestCode(WidgetKind.GOALS, appWidgetId),
            inboxIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )

    // Capped here and not only by `rowsThatFit`: a widget that throws vanishes off the
    // wallpaper until the phone is rebooted, and that must not depend on a caller.
    val rows = content?.rows.orEmpty().take(ROW_IDS.size)
    ROW_IDS.forEachIndexed { slot, id ->
        views.setViewVisibility(id, if (slot < rows.size) View.VISIBLE else View.GONE)
    }

    if (content == null) {
        views.setTextViewText(R.id.goals_period, "")
        return views.alsoOneLine(
            context.getString(if (noAccess) R.string.widget_no_access else R.string.widget_not_read),
        )
    }

    views.setTextViewText(R.id.goals_period, periodLine(context, content.header, today))
    if (content.emptyLabel != null) return views.alsoOneLine(context.getString(R.string.widget_goals_empty))
    views.setViewVisibility(R.id.goals_empty, View.GONE)

    rows.forEachIndexed { slot, row ->
        views.setImageViewBitmap(RING_IDS[slot], ringBitmap(context, row.fraction, palette))
        views.setContentDescription(
            RING_IDS[slot],
            context.getString(R.string.widget_goals_ring, row.title, row.done, row.target),
        )
        views.setTextViewText(NAME_IDS[slot], row.title)
        views.setTextColor(NAME_IDS[slot], palette.ink)
        views.setTextViewText(COUNT_IDS[slot], countLine(context, row))
        views.setTextColor(COUNT_IDS[slot], palette.quietInk)
    }
    return views
}

/** No rows to draw: one quiet line where they would have been. */
private fun RemoteViews.alsoOneLine(line: String): RemoteViews {
    setViewVisibility(R.id.goals_empty, View.VISIBLE)
    setTextViewText(R.id.goals_empty, line)
    return this
}

/** "týden 49", or the month's own name when every row on the card is a monthly one. */
internal fun periodLine(context: Context, header: String, today: LocalDate): String {
    val number = header.substringAfter(':').toIntOrNull() ?: return ""
    return if (header.startsWith(GOALS_MONTH)) {
        DayFormats.monthName(today.withDayOfMonth(1).withMonth(number))
    } else {
        context.getString(R.string.widget_goals_week, number)
    }
}

/**
 * "1 ze 2 tento týden", in the Inbox's own words.
 *
 * The same three strings `GoalRow` uses, so the two screens cannot word one count differently.
 */
internal fun countLine(context: Context, row: GoalRowContent): String = context.getString(
    when (czechCount(row.target)) {
        CzechCount.ONE -> R.string.inbox_goal_count_one
        CzechCount.FEW -> R.string.inbox_goal_count_few
        CzechCount.MANY -> R.string.inbox_goal_count_many
    },
    row.done,
    row.target,
    context.getString(
        when (row.period) {
            GoalPeriod.WEEK -> R.string.inbox_this_week
            GoalPeriod.MONTH -> R.string.inbox_this_month
        },
    ),
)

/** The Inbox, where goals are set and the suggestions for the ones behind live. */
internal fun inboxIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(EXTRA_OPEN_TAB, Destination.INBOX.name)

/** One goal's progress ring: accent on a `lines` track, as `GoalRow` draws it in the Inbox. */
private fun ringBitmap(context: Context, fraction: Float, palette: WidgetPalette): Bitmap {
    val size = dp(context, RING_DP).coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val stroke = size * RING_STROKE
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    val box = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
    paint.color = palette.lines
    canvas.drawOval(box, paint)
    if (fraction > 0f) {
        paint.color = palette.accent
        canvas.drawArc(box, -90f, 360f * fraction, false, paint)
    }
    return bmp
}

private fun dp(context: Context, v: Int): Int = TypedValue
    .applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics)
    .toInt()
