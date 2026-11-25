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
}
