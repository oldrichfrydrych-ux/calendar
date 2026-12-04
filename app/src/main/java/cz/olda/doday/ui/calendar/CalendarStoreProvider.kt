package cz.olda.doday.ui.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarRepository
import cz.olda.doday.data.EventWriter
import cz.olda.doday.data.InboxSource
import cz.olda.doday.data.LocalInbox
import cz.olda.doday.data.ProviderInbox
import cz.olda.doday.data.SettingsSource
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.data.moveGoalsOnce

/**
 * Wiring the store to the real phone.
 *
 * Kept apart from [CalendarStore] itself so the store stays free of `Context` and testable on
 * the JVM. A screen takes its store and choices as parameters; these are only the defaults.
 */
@Composable
fun rememberCalendarStore(): CalendarStore {
    val context = LocalContext.current.applicationContext
    return remember(context) { CalendarStore(CalendarRepository(context)) }
}

/**
 * The real calendar, for writing to.
 *
 * The same `CalendarRepository` the store reads through, handed out as an [EventWriter] so the
 * screens that change things see only the three methods they need — and so a test can hand them
 * a fake instead.
 */
@Composable
fun rememberCalendarWriter(): EventWriter {
    val context = LocalContext.current.applicationContext
    return remember(context) { CalendarRepository(context) }
}

/** The real preferences, as the app's own default. */
@Composable
fun rememberSettings(): SettingsSource {
    val context = LocalContext.current.applicationContext
    return remember(context) { SettingsStore(context) }
}

/**
 * The calendars Do-day shows: what Olda has chosen, or a first guess at his own calendars on a
 * phone it has never seen.
 *
 * The guess is made here, on every read, rather than written down once. Nothing is stored until
 * he opens the Settings sheet and chooses for himself, so a calendar added before then is
 * picked up too, and a phone that renumbers its calendar ids recovers on its own.
 *
 * It needs [granted] because reading the list of calendars needs permission: before the gate
 * opens there is nothing to guess from, so the stored choices stand.
 */
@Composable
fun rememberCalendarChoices(
    store: CalendarStore,
    granted: Boolean,
    settings: SettingsSource = rememberSettings(),
): State<CalendarChoices?> {
    val stored by remember(settings) { settings.settings }.collectAsState(initial = null)
    // Null until both the stored choices and the phone's calendars have answered. An empty
    // allow-list means "he has ticked nothing", and the screens say so out loud; starting there
    // had every launch open by telling him his calendars were off.
    return produceState<CalendarChoices?>(null, stored, granted, store) {
        val current = stored ?: return@produceState
        value = when {
            !granted -> current.calendarChoices
            else -> store.calendarsWithChoices(
                current.calendarChoices,
                current.calendarsConfigured,
            ).second
        }
    }
}

/**
 * The Inbox, which is the task app's.
 *
 * This is where Phase 6 landed: the stand-in is gone and every screen now reads and writes the
 * task app's own rows through its provider, without a single screen changing — which is what
 * coding against `InboxSource` was for.
 *
 * The goals Olda typed before this move across on the first start that finds a task app able to
 * keep them, and only then, and only once. `LocalInbox` stays behind them as a safety copy; it
 * is no longer read by anything that draws.
 */
@Composable
fun rememberInbox(): InboxSource {
    val context = LocalContext.current.applicationContext
    val inbox = remember(context) { ProviderInbox(context) }
    LaunchedEffect(context) { moveGoalsOnce(context, LocalInbox(context), inbox) }
    return inbox
}
