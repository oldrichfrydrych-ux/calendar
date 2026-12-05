package cz.olda.doday.widget

import cz.olda.doday.data.CalendarSettings

/**
 * Whether a settings change is one the home screen can see.
 *
 * The widgets draw from five of them and nothing else: which light-or-dark Olda chose, the
 * hours of the day he counts, which calendars are ticked, whether they have been set up at all,
 * and whose holidays count as red. Everything else in Nastavení — his reminder default, where
 * Plán writes — shows nowhere on the home screen, and redrawing for those would send the widgets
 * to the calendar provider every time he touched a switch.
 *
 * The free window joined the list with Dnes, which draws its whole bar across it: on a month
 * grid it was invisible, so until part two there was nothing to redraw for.
 *
 * Pure on purpose: it is the one part of this that can be tested without a phone.
 */
fun widgetNeedsRefresh(before: CalendarSettings, after: CalendarSettings): Boolean =
    before.theme.darkMode != after.theme.darkMode ||
        before.freeWindow != after.freeWindow ||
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
    AgendaWidgetProvider::class.java,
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
