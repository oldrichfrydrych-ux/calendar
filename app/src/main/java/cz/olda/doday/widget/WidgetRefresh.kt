package cz.olda.doday.widget

import cz.olda.doday.data.CalendarSettings

/**
 * Whether a settings change is one the home screen can see.
 *
 * The widget draws from four of them and nothing else: which light-or-dark Olda chose, which
 * calendars are ticked, whether they have been set up at all, and whose holidays count as red.
 * Everything else in Nastavení — his reminder default, the free window, where Plán writes — is
 * invisible on a month grid, and redrawing for those would send the widget to the calendar
 * provider every time he touched a switch.
 *
 * Pure on purpose: it is the one part of this that can be tested without a phone.
 */
fun widgetNeedsRefresh(before: CalendarSettings, after: CalendarSettings): Boolean =
    before.theme.darkMode != after.theme.darkMode ||
        before.calendarChoices != after.calendarChoices ||
        before.calendarsConfigured != after.calendarsConfigured ||
        before.holidayCountries != after.holidayCountries

/**
 * Every widget the app draws.
 *
 * A list rather than call sites, because this is where part two's four have to be added and a
 * forgotten one is invisible: a widget that is never poked simply keeps yesterday's colours
 * until the phone reboots. `WidgetRefreshTargetsTest` holds it.
 */
internal val WIDGET_PROVIDERS: List<Class<out android.appwidget.AppWidgetProvider>> = listOf(
    MonthWidgetProvider::class.java,
    AddWidgetProvider::class.java,
    NextWidgetProvider::class.java,
    TodayWidgetProvider::class.java,
    GoalsWidgetProvider::class.java,
)

/**
 * Tell every placed widget to draw itself again.
 *
 * Each provider is sent only the ids actually on the home screen, so a widget nobody has placed
 * costs nothing.
 */
fun refreshWidgets(context: android.content.Context) {
    val manager = android.appwidget.AppWidgetManager.getInstance(context)
    for (provider in WIDGET_PROVIDERS) {
        val ids = manager.getAppWidgetIds(android.content.ComponentName(context, provider))
        if (ids.isEmpty()) continue
        context.sendBroadcast(
            android.content.Intent(context, provider)
                .setAction(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
        )
    }
}
