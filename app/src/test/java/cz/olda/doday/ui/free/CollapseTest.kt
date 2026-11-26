package cz.olda.doday.ui.free

import cz.olda.doday.data.EventInstance
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * Google Contacts writes every birthday onto both of Olda's Gmail accounts, and he shows both,
 * so each one arrives twice — two rows in Agenda, two dots in Měsíc, two cakes in Týden.
 */
class CollapseTest {

    private val day = LocalDate.of(2026, 11, 29)

    private fun allDay(id: Long, calendarId: Long, title: String, on: LocalDate = day) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(on, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(on.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun timed(id: Long, calendarId: Long, title: String) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(9, 0)),
        end = LocalDateTime.of(day, LocalTime.of(10, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    @Test fun theSameBirthdayOnTwoCalendarsBecomesOne() {
        val both = listOf(
            allDay(1, 6, "Viktor Lukšík – narozeniny"),
            allDay(2, 15, "Viktor Lukšík – narozeniny"),
        )

        val kept = collapsed(both)

        assertEquals(listOf(1L), kept.map { it.eventId }, "the first one in the list is the one kept")
    }

    @Test fun twoDifferentBirthdaysOnOneDayBothStay() {
        val two = listOf(
            allDay(1, 6, "Viktor Lukšík – narozeniny"),
            allDay(2, 6, "Saša Dočkalová – narozeniny"),
        )

        assertEquals(2, collapsed(two).size)
    }

    @Test fun sameTitleOnDifferentDaysBothStay() {
        val two = listOf(
            allDay(1, 6, "Dovolená"),
            allDay(2, 15, "Dovolená", on = day.plusDays(1)),
        )

        assertEquals(2, collapsed(two).size)
    }

    /** An event he really keeps on two calendars is his business; only all-day doubles are Google's. */
    @Test fun timedEventsAreNeverCollapsed() {
        val two = listOf(timed(1, 6, "Porada"), timed(2, 15, "Porada"))

        assertEquals(2, collapsed(two).size)
    }

    /** Viki's calendar carries untitled events; blank titles must not all fold into one. */
    @Test fun untitledAllDayEventsAreNotFoldedTogether() {
        val two = listOf(allDay(1, 24, ""), allDay(2, 27, ""))

        assertEquals(2, collapsed(two).size)
    }

    @Test fun anEmptyListIsEmpty() {
        assertEquals(emptyList(), collapsed(emptyList()))
    }
}
