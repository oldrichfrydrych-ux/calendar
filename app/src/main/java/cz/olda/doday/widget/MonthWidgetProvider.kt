package cz.olda.doday.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import cz.olda.doday.MainActivity
import cz.olda.doday.R
import cz.olda.doday.data.CalendarRepository
import cz.olda.doday.data.DarkMode
import cz.olda.doday.data.HolidayKind
import cz.olda.doday.data.HolidayRepository
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.theme.darkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * A month-at-a-glance widget. Drawn to a bitmap rather than built from 42 RemoteViews cells, the
 * same approach Expressive Clock takes for its dial: it is the only way to get the cookie-shaped
 * "today" marker and the app's own font on a home screen.
 */
class MonthWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        render(context, intArrayOf(id))

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_DATE_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) refresh(context)
    }

    private fun render(context: Context, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(8_000) {
                    val manager = AppWidgetManager.getInstance(context)
                    val data = load(context)
                    ids.forEach { id ->
                        val opts = manager.getAppWidgetOptions(id)
                        val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceAtLeast(180)
                        val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 250).coerceAtLeast(180)
                        val bmp = draw(context, data, dp(context, wDp), dp(context, hDp))
                        val views = RemoteViews(context.packageName, R.layout.widget_month).apply {
                            setImageViewBitmap(R.id.month_image, bmp)
                            setOnClickPendingIntent(
                                R.id.month_image,
                                PendingIntent.getActivity(
                                    context, 0, Intent(context, MainActivity::class.java),
                                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                                ),
                            )
                        }
                        manager.updateAppWidget(id, views)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private data class Data(
        val month: YearMonth,
        val firstDay: DayOfWeek,
        val eventDays: Set<LocalDate>,
        val publicHolidays: Set<LocalDate>,
        val observances: Set<LocalDate>,
        /**
         * Olda's own light-or-dark choice, not the phone's.
         *
         * Read here because this is where the settings are already read. Set LIGHT on a dark
         * phone and the widget used to stay dark beside a light app, which is the home screen
         * disagreeing with the thing it is a window onto.
         */
        val darkMode: DarkMode,
    )

    private suspend fun load(context: Context): Data {
        val settings = SettingsStore(context).settings.first()
        val month = YearMonth.now()
        val from = month.atDay(1).minusDays(7)
        val to = month.plusMonths(1).atDay(1).plusDays(14)
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        val eventDays = if (!granted) emptySet() else runCatching {
            // The same resolution the app itself uses, so a phone Do-day has not been set up on
            // yet marks his own calendars here too rather than nothing at all.
            val store = CalendarStore(CalendarRepository(context))
            val choices = store.calendarsWithChoices(settings.calendarChoices, settings.calendarsConfigured).second
            CalendarRepository(context).instances(from, to)
                .filter { choices.shows(it.calendarId) }
                .flatMap { e -> generateSequence(maxOf(e.firstDay, from)) { it.plusDays(1) }.takeWhile { !it.isAfter(minOf(e.lastDay, to)) }.toList() }
                .toSet()
        }.getOrDefault(emptySet())
        // Holidays always, and the week starting where every screen in the app starts it: the
        // widget is a window onto Do-day, so it cannot disagree with it about which day a week
        // begins on or whether a red day is red.
        val holidays = run {
            val repo = HolidayRepository(context)
            settings.effectiveCountries.flatMap { cc -> (from.year..to.year).flatMap { repo.cachedHolidays(cc, it) } }
        }
        return Data(
            month, DayFormats.weekStart(), eventDays,
            holidays.filter { it.kind == HolidayKind.PUBLIC }.map { it.date }.toSet(),
            holidays.filter { it.kind == HolidayKind.OBSERVANCE }.map { it.date }.toSet(),
            settings.theme.darkMode,
        )
    }

    private fun draw(context: Context, d: Data, w: Int, h: Int): Bitmap {
        // His setting first, the phone's night mode only where his setting says to follow it —
        // the same one function the app resolves this with, so the two cannot disagree.
        val dark = darkTheme(
            mode = d.darkMode,
            systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES,
        )
        val c = WidgetPalette.of(dark)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val font = runCatching { ResourcesCompat.getFont(context, R.font.manrope_family) }.getOrNull() ?: Typeface.DEFAULT
        val bold = if (Build.VERSION.SDK_INT >= 28) Typeface.create(font, 600, false) else Typeface.create(font, Typeface.BOLD)
        val regular = if (Build.VERSION.SDK_INT >= 28) Typeface.create(font, 500, false) else font
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // The card. 22 dp, the same largest corner the app and the task app draw: this was the
        // last 28 left anywhere in either app after the shape scale changed.
        val radius = dp(context, 22).toFloat()
        paint.color = c.card
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)

        val pad = dp(context, 14).toFloat()
        val titleSize = min(w, h) * .10f
        paint.typeface = bold; paint.textSize = titleSize; paint.color = c.ink
        canvas.drawText(d.month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()), pad + 4, pad + titleSize, paint)
        paint.color = c.accent; paint.typeface = regular; paint.textSize = titleSize * .62f
        val yearText = d.month.year.toString()
        canvas.drawText(yearText, w - pad - paint.measureText(yearText) - 4, pad + titleSize, paint)

        val top = pad + titleSize * 1.55f
        val cellW = (w - pad * 2) / 7f
        val order = (0..6).map { d.firstDay.plus(it.toLong()) }
        paint.textSize = cellW * .28f; paint.typeface = bold
        order.forEachIndexed { i, dow ->
            // Every letter the same: Mesic marks no weekend, and the widget says what Mesic says.
            paint.color = c.quietInk
            val s = dow.getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault())
            canvas.drawText(s, pad + cellW * i + (cellW - paint.measureText(s)) / 2, top + paint.textSize, paint)
        }

        val gridTop = top + paint.textSize * 1.8f
        val cellH = (h - gridTop - pad) / 6f
        val first = d.month.atDay(1)
        val lead = (first.dayOfWeek.value - d.firstDay.value + 7) % 7
        val start = first.minusDays(lead.toLong())
        val today = LocalDate.now()
        val numSize = min(cellW, cellH) * .40f
        for (i in 0 until 42) {
            val day = start.plusDays(i.toLong())
            val cx = pad + cellW * (i % 7) + cellW / 2
            val cy = gridTop + cellH * (i / 7) + cellH / 2
            val inMonth = day.month == d.month.month
            val r = min(cellW, cellH) * .44f
            if (day == today) {
                paint.color = c.accent
                canvas.drawPath(cookie(cx, cy, r, 9), paint)
            }
            paint.typeface = if (day == today) bold else regular
            paint.textSize = numSize
            paint.color = when {
                day == today -> c.onAccent
                // A red number, the way Mesic marks one, instead of a pill of its own.
                day in d.publicHolidays -> c.holiday
                else -> c.ink
            }
            paint.alpha = if (inMonth) 255 else 90
            val s = day.dayOfMonth.toString()
            canvas.drawText(s, cx - paint.measureText(s) / 2, cy + numSize * .35f, paint)
            val dots = listOfNotNull(
                if (day in d.eventDays) (if (day == today) c.onAccent else c.accent) else null,
                if (day in d.observances && day !in d.publicHolidays) c.quietInk else null,
            )
            dots.forEachIndexed { k, col ->
                paint.color = col; paint.alpha = if (inMonth) 255 else 90
                val dx = (k - (dots.size - 1) / 2f) * numSize * .4f
                canvas.drawCircle(cx + dx, cy + numSize * .78f, numSize * .1f, paint)
            }
            paint.alpha = 255
        }
        return bmp
    }

    /** Material's "cookie": a circle with n gentle scallops. */
    private fun cookie(cx: Float, cy: Float, r: Float, n: Int): Path {
        val p = Path()
        val steps = n * 24
        for (i in 0..steps) {
            val a = 2 * PI * i / steps
            val rad = r * (0.92f + 0.08f * cos(n * a).toFloat())
            val x = cx + rad * cos(a - PI / 2).toFloat()
            val y = cy + rad * sin(a - PI / 2).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        private fun dp(ctx: Context, v: Int): Int =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MonthWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, MonthWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
