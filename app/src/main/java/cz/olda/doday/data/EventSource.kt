package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Where events come from.
 *
 * `CalendarRepository` is the real one and talks to Android's calendar provider. The interface
 * exists so everything above it — the store, and through it Agenda, Day and the detail screen —
 * can be built and tested against a list of events in memory, and so the Android-only half
 * stays behind a seam when the core moves to Windows.
 */
interface EventSource {

    /** Every occurrence between the two dates; a recurring event yields one per occurrence. */
    suspend fun instances(from: LocalDate, toExclusive: LocalDate): List<EventInstance>

    /** Every calendar on the device, shown or not. */
    suspend fun calendars(): List<DeviceCalendar>

    /** Emits whenever anything edits a calendar, so screens can reload rather than poll. */
    fun changes(): Flow<Unit>
}
