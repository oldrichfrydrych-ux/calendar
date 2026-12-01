package cz.olda.doday.ui.calendar

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.theme.CalendarColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * How often the provider is actually asked.
 *
 * `docs/design.md`, carried out of Phase 2: "One calendar query per thing on screen. Měsíc's
 * header, its grid, its day list and Den's two each ask the provider for their own window, and
 * `CalendarStore`'s cache keys on the exact window, so none of them share. A day-keyed index —
 * left to the builder in this phase's design and not done — would collapse all five."
 *
 * This is that index. The store still answers in windows, because that is what the screens
 * ask in; what changed is that it remembers days, so a window it has the days for is answered
 * without a word to the provider.
 */
class CalendarStoreIndexTest {

    private val first = LocalDate.of(2026, 12, 1)
    private val mine = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(mine, CalendarColor.WORK)))
    private val otherChoices = CalendarChoices(listOf(CalendarChoice(mine, CalendarColor.HOME)))

    private fun event(id: Long, from: LocalDate, days: Long = 0, hour: Int = 9) = EventInstance(
        eventId = id,
        calendarId = mine,
        title = "Event $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(from, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(from.plusDays(days), LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun source(vararg events: EventInstance) = FakeEventSource(events.toList(), emptyList())

    /** Měsíc's four windows, in the order the screen asks them. */
    @Test fun aWindowInsideOneAlreadyReadAsksNothing() = runBlocking {
        val source = source(event(1, first.plusDays(9)))
        val store = CalendarStore(source)

        store.load(first, first.plusMonths(1), choices)
        store.load(first, first.plusMonths(1), choices)
        store.load(first.plusDays(9), first.plusDays(10), choices)
        store.load(first.plusDays(20), first.plusDays(21), choices)

        assertEquals(1, source.asked)
    }

    /**
     * A day with nothing on it has to be remembered as empty.
     *
     * Otherwise every quiet day is a day the store has no answer for, and a month of them is a
     * provider query per frame — the opposite of the point.
     */
    @Test fun aDayWithNothingOnItIsStillRemembered() = runBlocking {
        val source = source()
        val store = CalendarStore(source)

        store.load(first, first.plusDays(3), choices)
        val again = store.load(first.plusDays(1), first.plusDays(2), choices)

        assertEquals(1, source.asked)
        assertEquals(emptyList(), again)
    }

    /** What it has not seen, it asks for — and only that. */
    @Test fun onlyTheDaysItHasNotSeenAreAskedFor() = runBlocking {
        val source = source(event(1, first), event(2, first.plusDays(6)))
        val store = CalendarStore(source)

        store.load(first, first.plusDays(5), choices)
        store.load(first.plusDays(3), first.plusDays(8), choices)

        assertEquals(2, source.asked)
        assertEquals(first.plusDays(5) to first.plusDays(8), source.lastRange)
    }

    /** An event over three days belongs to three of them, and is still one event. */
    @Test fun anEventAcrossDaysComesBackOnce() = runBlocking {
        val source = source(event(1, first.plusDays(1), days = 2))
        val store = CalendarStore(source)

        val all = store.load(first, first.plusDays(8), choices)

        assertEquals(1, all.size)
        assertEquals(1L, all.single().eventId)
    }

    /** The days were read through one set of ticks; another set is a different question. */
    @Test fun changingWhichCalendarsShowForgetsThem() = runBlocking {
        val source = source(event(1, first))
        val store = CalendarStore(source)

        store.load(first, first.plusDays(3), choices)
        store.load(first, first.plusDays(3), otherChoices)

        assertEquals(2, source.asked)
    }

    /** Somebody else edited a calendar: what is held is no longer what is there. */
    @Test fun aChangeFromTheProviderForgetsThem() = runBlocking {
        val source = source(event(1, first))
        val store = CalendarStore(source)
        store.load(first, first.plusDays(3), choices)

        val watching = launch { store.changes().first() }
        // Emitted until it is heard rather than once: a shared flow with nothing listening yet
        // drops what it is given, and "the collector has started" is not something the test can
        // see from out here. The timeout is the failure, not a hang.
        withTimeout(2_000) {
            while (watching.isActive) {
                source.emitChange()
                yield()
            }
        }
        watching.join()
        store.load(first, first.plusDays(3), choices)

        assertEquals(2, source.asked)
    }

    /** `cached` is the same answer without the asking: it has the days or it has nothing. */
    @Test fun cachedAnswersFromTheDaysItHolds() = runBlocking {
        val source = source(event(1, first.plusDays(1)))
        val store = CalendarStore(source)

        assertNull(store.cached(first, first.plusDays(3), choices))
        store.load(first, first.plusDays(3), choices)

        assertNotNull(store.cached(first.plusDays(1), first.plusDays(2), choices))
        assertNull(store.cached(first, first.plusDays(9), choices))
        assertEquals(1, source.asked)
    }
}
