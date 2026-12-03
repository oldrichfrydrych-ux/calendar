package cz.olda.doday.widget

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.icon.EventIcon
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * What Další says, decided without a phone.
 *
 * This is the whole of that widget: which event is next, how soon it is, and what comes after.
 * The provider only paints what this returns, which is why every boundary the spec names has a
 * test here rather than a look at the home screen.
 */
class NextContentTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 3)
    private val now: LocalDateTime = LocalDateTime.of(today, LocalTime.of(10, 0))

    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(
        from: LocalDateTime,
        to: LocalDateTime,
        title: String = "Porada",
        allDay: Boolean = false,
        place: String? = null,
    ) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = title,
        location = place,
        description = null,
        allDay = allDay,
        start = from,
        end = to,
        color = 0,
        recurring = false,
        beginMillis = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun content(vararg events: EventInstance, at: LocalDateTime = now) = nextContent(
        WidgetData(
            events = events.toList(),
            choices = choices,
            goals = emptyList(),
            window = FreeWindow.Default,
            dark = false,
        ),
        now = at,
    )

    /** Not "starts after now": an event under way is still the next thing he has. */
    @Test fun theNextEventIsTheOneThatHasNotEndedYet() {
        val ended = event(now.minusHours(2), now.minusMinutes(5), "Skončila")
        val running = event(now.minusMinutes(10), now.plusMinutes(20), "Běží")
        val later = event(now.plusHours(3), now.plusHours(4), "Později")

        assertEquals("Běží", content(ended, running, later).title)
    }

    @Test fun anAllDayEventIsNotTheNextEvent() {
        val holiday = event(today.atStartOfDay(), today.plusDays(1).atStartOfDay(), "Svátek", allDay = true)
        val timed = event(now.plusHours(1), now.plusHours(2), "Porada")

        assertEquals("Porada", content(holiday, timed).title)
    }

    @Test fun soonIsShownInsideTheHour() {
        val soon = event(now.plusMinutes(59), now.plusMinutes(90))

        assertEquals(59, content(soon).soonMinutes)
    }

    @Test fun soonIsNotShownOutsideIt() {
        val later = event(now.plusMinutes(60), now.plusMinutes(90))

        assertNull(content(later).soonMinutes)
    }

    @Test fun oneMinuteIsStillSoon() {
        assertEquals(1, content(event(now.plusMinutes(1), now.plusHours(1))).soonMinutes)
    }

    @Test fun anEventUnderWayReadsAsStarted() {
        assertTrue(content(event(now, now.plusHours(1))).started)
        assertTrue(content(event(now.minusMinutes(5), now.plusHours(1))).started)
        assertNull("a started event has no countdown", content(event(now, now.plusHours(1))).soonMinutes)
    }

    @Test fun anEventStillAheadHasNotStarted() {
        assertFalse(content(event(now.plusMinutes(5), now.plusHours(1))).started)
    }

    @Test fun withNothingInSevenDaysThereIsAnEmptyMarker() {
        val content = content()

        assertTrue(content.empty)
        assertNull(content.title)
        assertNull(content.start)
    }

    /** The horizon is a horizon: an event next week is not "the next event". */
    @Test fun anEventOnTheEighthDayIsStillNothing() {
        val far = event(now.plusDays(8), now.plusDays(8).plusHours(1))

        assertTrue(content(far).empty)
    }

    @Test fun anEventOnTheSeventhDayCounts() {
        val inside = event(now.plusDays(6), now.plusDays(6).plusHours(1))

        assertFalse(content(inside).empty)
    }

    @Test fun theEventAfterItIsNamed() {
        val first = event(now.plusHours(1), now.plusHours(2), "První")
        val second = event(now.plusHours(3), now.plusHours(4), "Druhá")

        val after = content(first, second).after

        assertEquals("Druhá", after?.second)
        assertEquals(now.plusHours(3), after?.first)
    }

    @Test fun withOnlyOneEventThereIsNothingAfter() {
        assertNull(content(event(now.plusHours(1), now.plusHours(2))).after)
    }

    @Test fun itCarriesWhatTheTapNeeds() {
        val one = event(now.plusHours(1), now.plusHours(2))
        val content = content(one)

        assertEquals(one.eventId, content.eventId)
        assertEquals(one.beginMillis, content.beginMillis)
    }

    @Test fun itCarriesThePlaceAndTheCalendarsColour() {
        val one = event(now.plusHours(1), now.plusHours(2), place = "Zasedačka 3")
        val content = content(one)

        assertEquals("Zasedačka 3", content.place)
        assertEquals(CalendarColor.WORK.name, content.calendar)
    }

    /** The same icon the screens give it, from the same function. */
    @Test fun itCarriesTheIconTheTitleEarns() {
        val gym = event(now.plusHours(1), now.plusHours(2), "Posilovna")

        assertEquals(EventIcon.SPORT, content(gym).icon)
    }

    @Test fun aTitleThatEarnsNoIconHasNone() {
        assertNull(content(event(now.plusHours(1), now.plusHours(2), "Qwertz Xylofon")).icon)
    }
}
