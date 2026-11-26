package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Preferences held in memory, so a test states what is stored instead of inheriting whatever is
 * on the phone it runs on — and so it never writes over the real ones.
 */
class FakeSettings(initial: CalendarSettings = CalendarSettings()) : SettingsSource {

    private val state = MutableStateFlow(initial)
    private val writing = Mutex()

    override val settings: Flow<CalendarSettings> = state

    override suspend fun save(s: CalendarSettings) {
        writing.withLock { state.value = s }
    }

    override suspend fun update(transform: (CalendarSettings) -> CalendarSettings) {
        writing.withLock { state.value = transform(state.value) }
    }

    /** What is stored now, for a test that checks a save happened. */
    val current: CalendarSettings get() = state.value
}
