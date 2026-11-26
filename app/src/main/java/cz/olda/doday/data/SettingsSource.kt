package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow

/**
 * Where preferences are read and written.
 *
 * [SettingsStore] is the real one and keeps them in DataStore. The interface exists so the
 * screens that depend on preferences — which calendars show, above all — can be tested against
 * a known set rather than against whatever is stored on the phone the test happens to run on.
 */
interface SettingsSource {

    val settings: Flow<CalendarSettings>

    suspend fun save(s: CalendarSettings)

    /** Change the stored settings from whatever is stored now, as one atomic step. */
    suspend fun update(transform: (CalendarSettings) -> CalendarSettings)
}
