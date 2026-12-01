package cz.olda.doday.data

import kotlinx.coroutines.awaitCancellation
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
    /** Mutable, so a test can let another app change a calendar and then emit the change. */
    var events: List<EventInstance>,
    private val calendars: List<DeviceCalendar>,
    /**
     * How many times it will answer [instances] before it stops answering at all.
     *
     * A test that needs to know what a screen can draw *before* the provider replies sets this
     * to the number of calls it has already made: the next call never returns, so anything on
     * screen got there some other way.
     */
    private val answersAtMost: Int = Int.MAX_VALUE,
) : EventSource {

    var lastRange: Pair<LocalDate, LocalDate>? = null
        private set

    /** How many times the provider has actually been asked, which is the thing being saved. */
    var asked = 0
        private set

    private var calls = 0

    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override suspend fun instances(from: LocalDate, toExclusive: LocalDate): List<EventInstance> {
        calls++
        if (calls > answersAtMost) awaitCancellation()
        asked++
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
