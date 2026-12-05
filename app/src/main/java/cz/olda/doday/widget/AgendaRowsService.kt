package cz.olda.doday.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime

/** How long the factory waits for the calendar before answering with nothing. */
private const val LOAD_TIMEOUT_MILLIS = 8_000L

/**
 * Where Agenda's rows come from.
 *
 * A collection in a widget is fed by a service, not by the provider: the launcher binds this,
 * asks it how many rows there are and then for one `RemoteViews` at a time. It is the platform's
 * own mechanism, in Android since API 11, so nothing here needs a library the build does not
 * already have.
 */
class AgendaRowsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = AgendaRowsFactory(
        applicationContext,
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID),
    )
}

/**
 * The rows themselves, reloaded whenever the provider says the day has changed.
 *
 * [load] is a parameter so two hundred events and a calendar that will not answer can both be
 * put in front of it, neither of which can be arranged in the phone's real provider from a test.
 * The same device `loadWidgetData(granted = …)` uses; callers on the home screen leave it alone.
 *
 * Nothing in here may throw: a collection service that dies takes the card's rows with it and
 * leaves the launcher drawing an empty list until the phone is rebooted.
 */
internal class AgendaRowsFactory(
    private val context: Context,
    /**
     * Which card this factory belongs to. Nothing reads it: what keeps two placed cards from
     * sharing one adapter is the distinct data URI on the service intent, not this. It is kept
     * because the launcher sends it and a factory that cannot say which card it is for is a
     * factory nobody can follow in a log.
     */
    private val appWidgetId: Int,
    private val load: () -> WidgetData? = {
        val today = LocalDate.now()
        // The provider has almost always just read this for the header; reading it again here
        // would be a second calendar query and a second start of the task app for one refresh.
        AgendaSnapshot.take(LocalDateTime.now()) ?: runBlocking {
            withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) {
                loadWidgetData(context, agendaFrom(today), agendaTo(today))
            }
        }
    },
) : RemoteViewsService.RemoteViewsFactory {

    private var rows: List<AgendaRow> = emptyList()
    private var palette: WidgetPalette = WidgetPalette.of(dark = false)

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val data = runCatching { load() }.getOrNull()
        palette = WidgetPalette.of(data?.dark ?: false)
        rows = data?.let { agendaContentOrNull(it, LocalDateTime.now())?.rows }.orEmpty()
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    /**
     * Capped here as well as in `agendaContent`, which is where the cut actually happens.
     * Unreachable as the code stands — the plan asked for the painting code to hold its own
     * limit, and a second line costs nothing against a caller that one day forgets.
     */
    override fun getCount(): Int = rows.size.coerceAtMost(AGENDA_MAX_ROWS)

    override fun getViewAt(position: Int): RemoteViews {
        val row = rows.getOrNull(position) ?: return loadingRow()
        return runCatching { agendaRowViews(context, row, palette) }.getOrElse { loadingRow() }
    }

    /**
     * A blank day header: a row the list can draw whatever went wrong.
     *
     * With its hairline hidden. Nothing sets the colours on this one, and the line's drawable is
     * white: invisible on the light card and a bright rule across the dark one.
     */
    private fun loadingRow(): RemoteViews =
        RemoteViews(context.packageName, cz.olda.doday.R.layout.widget_agenda_day).apply {
            setViewVisibility(cz.olda.doday.R.id.agenda_day_line, View.INVISIBLE)
        }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = AGENDA_VIEW_TYPES

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false
}
