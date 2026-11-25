package cz.olda.doday.ui.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarRepository
import cz.olda.doday.data.SettingsStore
import kotlinx.coroutines.flow.map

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

/** The calendars Olda has ticked, kept current as he changes them in the Settings sheet. */
@Composable
fun rememberCalendarChoices(): State<CalendarChoices> {
    val context = LocalContext.current.applicationContext
    val settings = remember(context) { SettingsStore(context) }
    val flow = remember(settings) { settings.settings.map { it.calendarChoices } }
    return flow.collectAsState(initial = CalendarChoices.none)
}
