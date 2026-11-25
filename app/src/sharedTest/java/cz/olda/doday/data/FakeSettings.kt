package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Preferences held in memory, so a test states what is stored instead of inheriting whatever is
 * on the phone it runs on — and so it never writes over the real ones.
 */
class FakeSettings(initial: CalendarSettings = CalendarSettings()) : SettingsSource {

    private val state = MutableStateFlow(initial)

    override val settings: Flow<CalendarSettings> = state

    override suspend fun save(s: CalendarSettings) {
        state.value = s
    }

    /** What is stored now, for a test that checks a save happened. */
    val current: CalendarSettings get() = state.value
}
