package cz.olda.doday.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarRepository
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.InboxContract
import cz.olda.doday.data.ProviderInbox
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Everything the widgets draw from, read once.
 *
 * One loader for all of them, so two widgets on one home screen cannot show two different
 * Tuesdays, and so the Android half of this lives in one file. Every number is worked out from
 * here by a pure content builder that takes no `Context` at all — which is what makes those
 * testable without a phone, and this one thin enough that reading it is most of the check.
 */
internal class WidgetData(
    val events: List<EventInstance>,
    val choices: CalendarChoices,
    val goals: List<Goal>,
    val window: FreeWindow,
    val dark: Boolean,
) {
    /** The colour this event draws in, resolved the way every screen resolves it. */
    fun colorOf(instance: EventInstance): CalendarColor =
        choices.colorFor(instance.calendarId) ?: CalendarColor.TASKS
}

/**
 * Read the day, or discover that we may not.
 *
 * Null means no calendar access: the caller draws the "allow access" card rather than an empty
 * one. Every other failure — a provider that misbehaves, a settings file that will not open — is
 * caught and also answers null, because a provider that throws is a widget that disappears off
 * the wallpaper and does not come back until the phone is rebooted.
 *
 * `from`/`to` are inclusive days. A backwards span is answered with no events rather than an
 * exception; a widget asking for one is a bug in the widget, not a reason to vanish.
 *
 * [granted] is a parameter so the no-access branch can be tested at all. On Olda's phone the
 * tests run inside the app's own process, which `installDebug` grants calendar access to, so
 * nothing could otherwise reach the branch that draws the "allow access" card. Callers leave it
 * alone.
 */
internal fun hasCalendarAccess(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
        PackageManager.PERMISSION_GRANTED

internal suspend fun loadWidgetData(
    context: Context,
    from: LocalDate,
    to: LocalDate,
    granted: Boolean = hasCalendarAccess(context),
    goalsAuthority: String = InboxContract.DEFAULT_AUTHORITY,
    /**
     * Whether to ask the task app for its goals at all.
     *
     * Only the Goals widget draws them, and a provider query starts the app that answers it — so
     * Today and Next were cold-starting the whole task app process on every refresh to fetch
     * rows nobody would draw.
     */
    withGoals: Boolean = true,
): WidgetData? {
    if (!granted) return null
    return runCatching {
        val settings = SettingsStore(context.applicationContext).settings.first()
        val store = CalendarStore(CalendarRepository(context))
        val choices = store
            .calendarsWithChoices(settings.calendarChoices, settings.calendarsConfigured)
            .second
        val events = if (to < from) {
            emptyList()
        } else {
            // `load` takes an exclusive end, and the widgets think in inclusive days.
            store.load(from, to.plusDays(1), choices).filter { choices.shows(it.calendarId) }
        }
        // The task app's, like every other screen since the Inbox was shared. `first()` on a
        // flow that now watches for changes takes the first read and unregisters again, which is
        // what a render wants: the watch job is what brings the cards back, not an observer
        // living in a process that is about to end.
        val goals = if (withGoals) {
            ProviderInbox(context.applicationContext, goalsAuthority).goals.first()
        } else {
            emptyList()
        }
        WidgetData(
            events = events,
            choices = choices,
            goals = goals,
            window = settings.freeWindow,
            dark = oldasDarkSetting(context),
        )
    }.getOrNull()
}
