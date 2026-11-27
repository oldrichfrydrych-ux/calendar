package cz.olda.doday.ui.calendar

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.theme.CalendarColor
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The store between the calendar provider and the screens: it fetches a range, drops whatever
 * Olda has not ticked, and decides each event's colour.
 */
class CalendarStoreTest {

    private val day = LocalDate.of(2026, 12, 1)

    private val shownCalendar = 2L
    private val hiddenCalendar = 9L

    private val choices = CalendarChoices(listOf(CalendarChoice(shownCalendar, CalendarColor.WORK)))

    private fun event(id: Long, calendarId: Long, hour: Int, color: Int = 0xFF888888.toInt()) =
        EventInstance(
            eventId = id,
            calendarId = calendarId,
            title = "Event $id",
            location = null,
            description = null,
            allDay = false,
            start = LocalDateTime.of(day, java.time.LocalTime.of(hour, 0)),
            end = LocalDateTime.of(day, java.time.LocalTime.of(hour + 1, 0)),
            color = color,
            recurring = false,
            beginMillis = id,
        )

    private fun calendar(id: Long) = DeviceCalendar(
        id = id,
        name = "Calendar $id",
        account = "a",
        accountType = "com.google",
        color = 0xFF888888.toInt(),
        writable = true,
        visible = true,
    )

    @Test fun loadKeepsOnlyTheCalendarsOldaTicked() = runBlocking {
        val source = FakeEventSource(
            events = listOf(event(1, shownCalendar, 9), event(2, hiddenCalendar, 10)),
            calendars = listOf(calendar(shownCalendar), calendar(hiddenCalendar)),
        )
        val store = CalendarStore(source)

        val loaded = store.load(day, day.plusDays(1), choices)

        assertEquals(listOf(1L), loaded.map { it.eventId })
    }

    @Test fun loadAsksTheSourceForExactlyTheRangeItWasGiven() = runBlocking {
        val source = FakeEventSource(events = emptyList(), calendars = emptyList())
        val store = CalendarStore(source)

        store.load(day, day.plusDays(7), choices)

        assertEquals(day to day.plusDays(7), source.lastRange)
    }

    @Test fun anEventWearsItsCalendarsChosenColour() {
        val store = CalendarStore(FakeEventSource(emptyList(), emptyList()))

        assertEquals(
            CalendarColor.WORK,
            store.colorFor(event(1, shownCalendar, 9), choices),
        )
    }

    /** A calendar with no choice still has to draw as something sensible, not crash or go grey. */
    @Test fun anEventFromAnUnchosenCalendarFallsBackToTheNearestOfTheSeven() {
        val store = CalendarStore(FakeEventSource(emptyList(), emptyList()))
        val greenish = 0xFF1E7A47.toInt()

        assertEquals(
            CalendarColor.PERSONAL,
            store.colorFor(event(1, hiddenCalendar, 9, color = greenish), choices),
        )
    }

    /** Unticking everything is a choice, and it has to survive a restart. */
    @Test fun anEmptyButConfiguredListIsLeftEmpty() = runBlocking {
        val source = FakeEventSource(
            events = emptyList(),
            calendars = listOf(
                DeviceCalendar(5, "oldrich.frydrych@gmail.com", "a", "com.google", 0, true, true),
            ),
        )
        val store = CalendarStore(source)

        val (_, kept) = store.calendarsWithChoices(CalendarChoices.none, configured = true)

        assertEquals(CalendarChoices.none, kept)
    }

    @Test fun calendarsWithChoicesSeedsOnAPhoneItHasNotSeen() = runBlocking {
        val source = FakeEventSource(
            events = emptyList(),
            calendars = listOf(
                DeviceCalendar(5, "oldrich.frydrych@gmail.com", "a", "com.google", 0, true, true),
                DeviceCalendar(9, "Holidays in Czechia", "a", "com.google", 0, true, true),
            ),
        )
        val store = CalendarStore(source)

        val (calendars, seeded) = store.calendarsWithChoices(CalendarChoices.none, configured = false)

        assertEquals(2, calendars.size)
        assertEquals(CalendarColor.PERSONAL, seeded.colorFor(5))
        assertEquals(null, seeded.colorFor(9))
    }

    /**
     * What a screen can draw before it has asked for anything.
     *
     * Navigation throws a screen's own state away: opening an event and coming back builds
     * Agenda again from nothing, and until the provider answers there is no row for the detail
     * to shrink back into — which is what makes the back transition stutter. So the store keeps
     * the windows it has already fetched, and the list is there in the first frame.
     */
    @Test fun itRemembersAWindowItHasAlreadyFetched() = runBlocking {
        val store = CalendarStore(FakeEventSource(listOf(event(1, shownCalendar, 9)), emptyList()))

        assertNull(store.cached(day, day.plusDays(1), choices))
        val loaded = store.load(day, day.plusDays(1), choices)

        assertEquals(loaded, store.cached(day, day.plusDays(1), choices))
    }

    @Test fun aDifferentWindowOrADifferentTickIsNotRemembered() = runBlocking {
        val store = CalendarStore(FakeEventSource(listOf(event(1, shownCalendar, 9)), emptyList()))
        store.load(day, day.plusDays(1), choices)

        assertNull(store.cached(day, day.plusDays(2), choices))
        assertNull(store.cached(day, day.plusDays(1), CalendarChoices.none))
    }

    /**
     * A delete waits five seconds so Undo has something to undo, and the event has to be gone
     * from the screen in the meantime — tapping Smazat and watching it sit there is worse than
     * no undo at all. Hiding it here means every screen stops showing it, since they all read
     * through this one place.
     */
    @Test fun aHeldDeleteHidesWhatItIsAbout() = runBlocking {
        val events = listOf(event(1, shownCalendar, 9), event(2, shownCalendar, 11))
        val store = CalendarStore(FakeEventSource(events, emptyList()))

        store.hide(eventId = 1, from = null)

        assertEquals(listOf(2L), store.load(day, day.plusDays(1), choices).map { it.eventId })
        assertEquals(listOf(2L), store.cached(day, day.plusDays(1), choices)?.map { it.eventId })
    }

    @Test fun takingTheDeleteBackShowsItAgain() = runBlocking {
        val store = CalendarStore(FakeEventSource(listOf(event(1, shownCalendar, 9)), emptyList()))
        store.hide(eventId = 1, from = null)
        store.load(day, day.plusDays(1), choices)

        store.unhide()

        assertEquals(listOf(1L), store.load(day, day.plusDays(1), choices).map { it.eventId })
    }

    /** One occurrence of a series goes; the others stay. `beginMillis` is which one. */
    @Test fun oneOccurrenceCanBeHiddenOnItsOwn() = runBlocking {
        // Same event id, three occurrences, told apart by when they begin.
        val series = listOf(1, 2, 3).map { event(1, shownCalendar, 9).copy(beginMillis = it.toLong()) }
        val store = CalendarStore(FakeEventSource(series, emptyList()))

        store.hide(eventId = 1, from = 2)

        assertEquals(
            listOf(1L, 3L),
            store.load(day, day.plusDays(1), choices).map { it.beginMillis },
        )
    }

    @Test fun anOccurrenceAndEverythingAfterItCanGoTogether() = runBlocking {
        val series = listOf(1, 2, 3).map { event(1, shownCalendar, 9).copy(beginMillis = it.toLong()) }
        val store = CalendarStore(FakeEventSource(series, emptyList()))

        store.hide(eventId = 1, from = 2, andLater = true)

        assertEquals(listOf(1L), store.load(day, day.plusDays(1), choices).map { it.beginMillis })
    }

    @Test fun severalDaysStayRememberedAtOnce() = runBlocking {
        // Day keeps three pages alive at a time, and a swipe back revisits the one before. A
        // memory of a single window would be thrown away by whichever page loaded next.
        val store = CalendarStore(FakeEventSource(listOf(event(1, shownCalendar, 9)), emptyList()))
        val windows = (0L..4L).map { day.plusDays(it) to day.plusDays(it + 1) }

        windows.forEach { (from, to) -> store.load(from, to, choices) }

        windows.forEach { (from, to) -> assertNotNull(store.cached(from, to, choices), "$from") }
    }
}
