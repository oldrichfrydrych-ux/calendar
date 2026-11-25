package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalDate

/**
 * An [EventSource] holding a fixed list, so the store and the screens can be tested against
 * known events rather than whatever happens to be in the phone's calendar today.
 *
 * It records the last range it was asked for, which is how the tests check that a screen
 * requests the days it means to.
 */
class FakeEventSource(
    private val events: List<EventInstance>,
    private val calendars: List<DeviceCalendar>,
) : EventSource {

    var lastRange: Pair<LocalDate, LocalDate>? = null
        private set

    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override suspend fun instances(from: LocalDate, toExclusive: LocalDate): List<EventInstance> {
        lastRange = from to toExclusive
        return events.filter { event ->
            !event.lastDay.isBefore(from) && event.firstDay.isBefore(toExclusive)
        }
    }

    override suspend fun calendars(): List<DeviceCalendar> = calendars

    override fun changes(): Flow<Unit> = changes

    /** Stands in for another app editing a calendar. */
    suspend fun emitChange() {
        changes.emit(Unit)
    }
}
