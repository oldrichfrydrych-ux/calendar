package cz.olda.doday.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import cz.olda.doday.R

/**
 * THROWAWAY. Deleted as soon as Olda has answered one question.
 *
 * Whether a launcher renders a bundled font in a widget's `TextView` is not something the app
 * decides — the launcher inflates these views in its own process — and it is not something a
 * screenshot settles either, because Manrope at 15 sp looks like any other grotesk unless there
 * is something beside it to compare against. So the only honest way to find out is to put the
 * four lines on his home screen and ask him.
 *
 * The answer decides how all five new widgets carry text: ordinary `TextView`s, or text drawn
 * into a bitmap as `MonthWidgetProvider` does
 * (`docs/superpowers/specs/2026-12-03-widgets-design.md` → Approaches).
 */
class GateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_gate)
        manager.updateAppWidget(ids, views)
    }
}
