package cz.olda.doday.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.RemoteViews
import cz.olda.doday.MainActivity
import cz.olda.doday.R
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.ui.theme.darkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Přidat: one tap into the editor with the quick-add line waiting.
 *
 * The simplest of the five, and the one that settles the pattern the others follow — a layout
 * whose colours are set in code, white shape drawables tinted through `setColorFilter`, and a
 * `PendingIntent` whose request code cannot collide with another widget's.
 *
 * It reads no calendar data at all, which is why it alone among the five has no "Povol Do-day
 * přístup ke kalendáři" state: there is nothing it could fail to show. Tapping it opens the app,
 * which has the permission screen if access is still missing.
 */
class AddWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Off the main thread and on a clock, as MonthWidgetProvider does. onUpdate runs on a
        // broadcast receiver's main thread under the ANR deadline, and reading the settings
        // file is disk I/O — at boot, when the launcher re-adds every widget at once and the
        // process is cold starting, that is exactly where a widget hangs the app.
        val finished = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val dark = withTimeoutOrNull(8_000) { oldasDarkSetting(context) }
                    ?: systemDarkOf(context)
                withContext(Dispatchers.Main) {
                    for (id in ids) manager.updateAppWidget(id, addWidgetViews(context, id, dark))
                }
            } finally {
                finished.finish()
            }
        }
    }
}

/** Whether the phone itself is in night mode. */
internal fun systemDarkOf(context: Context): Boolean =
    (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

/**
 * Light or dark as Olda set it, not as the phone has it.
 *
 * Suspending, because its caller is off the main thread: reading the settings file is disk I/O
 * and a broadcast receiver's main thread is not where that belongs. The same `darkTheme` the app
 * and the month widget resolve this with, and the same fallback as the app when there is nothing
 * to read — the phone's own night mode, not light.
 */
internal suspend fun oldasDarkSetting(context: Context): Boolean {
    val mode = runCatching {
        SettingsStore(context.applicationContext).settings.first().theme.darkMode
    }.getOrNull()
    return fallbackDark(mode, systemDarkOf(context))
}

/**
 * What the launcher is handed.
 *
 * Separate from the provider so a test can inflate exactly these views into a real tree — which
 * is as close to a home screen as a test can stand.
 */
internal fun addWidgetViews(context: Context, appWidgetId: Int, dark: Boolean): RemoteViews {
    val palette = WidgetPalette.of(dark)
    val views = RemoteViews(context.packageName, R.layout.widget_add)

    views.setInt(R.id.add_card, "setColorFilter", palette.card)
    views.setInt(R.id.add_pill, "setColorFilter", palette.accentSoft)
    views.setInt(R.id.add_circle, "setColorFilter", palette.accent)
    views.setInt(R.id.add_pencil, "setColorFilter", palette.quietInk)
    views.setInt(R.id.add_plus, "setColorFilter", palette.onAccent)
    views.setTextColor(R.id.add_placeholder, palette.quietInk)

    // Either part, as the spec says: the pill is the bigger target and the + is the one he will
    // aim at, and they do the same thing.
    val tap = PendingIntent.getActivity(
        context,
        widgetRequestCode(WidgetKind.ADD, appWidgetId),
        addIntent(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    views.setOnClickPendingIntent(R.id.add_pill_box, tap)
    views.setOnClickPendingIntent(R.id.add_circle_box, tap)

    return views
}

/**
 * The intent the tap carries, built apart from its `PendingIntent` so it can be read in a test —
 * a `PendingIntent` will not show what is inside it.
 */
internal fun addIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(EXTRA_OPEN_EDITOR, true)

