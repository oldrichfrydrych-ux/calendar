package cz.olda.doday.ui.week

import cz.olda.doday.data.EventInstance
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * Placing a day's events along a band, as fractions of the 06:00–22:00 window.
 *
 * Fractions rather than minutes because a band is as wide as the screen gives it, and the same
 * arithmetic then works at any width without the layout knowing about hours.
 */
class WeekBandsTest {

    private val day = LocalDate.of(2026, 12, 1)

    private fun at(
        id: Long,
        from: LocalTime,
        to: LocalTime,
        endDay: LocalDate = day,
    ) = EventInstance(
        eventId = id,
        calendarId = 1,
        title = "Event $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(endDay, to),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun allDay(id: Long) = EventInstance(
        eventId = id,
        calendarId = 1,
        title = "Narozeniny",
        location = null,
        description = null,
        allDay = true,
        start = LocalDateTime.of(day, LocalTime.MIDNIGHT),
        end = LocalDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    @Test fun anEventFillsItsShareOfTheWindow() {
        val block = bandBlocks(day, listOf(at(1, LocalTime.of(16, 0), LocalTime.of(18, 0)))).single()

        assertEquals(0.625f, block.start)
        assertEquals(0.75f, block.end)
    }

    @Test fun anEventBeforeTheWindowIsClipped() {
        val block = bandBlocks(day, listOf(at(1, LocalTime.of(5, 0), LocalTime.of(7, 0)))).single()

        assertEquals(0f, block.start)
        assertEquals(0.0625f, block.end)
    }

    @Test fun anEventAfterTheWindowIsDropped() {
        assertEquals(
            emptyList(),
            bandBlocks(day, listOf(at(1, LocalTime.of(23, 0), LocalTime.of(23, 30)))),
        )
    }

    @Test fun anOvernightEventStopsAtTheWindowEnd() {
        val block = bandBlocks(
            day,
            listOf(at(1, LocalTime.of(21, 0), LocalTime.of(1, 0), endDay = day.plusDays(1))),
        ).single()

        assertEquals(1f, block.end)
    }

    /** Olda's Tuesday: Háňa koncert against Účetnictví. */
    @Test fun overlappingEventsTakeDifferentLanes() {
        val blocks = bandBlocks(
            day,
            listOf(
                at(1, LocalTime.of(16, 15), LocalTime.of(18, 0)),
                at(2, LocalTime.of(16, 30), LocalTime.of(18, 30)),
            ),
        )

        assertEquals(listOf(0, 1), blocks.map { it.lane }.sorted())
        assertEquals(listOf(2, 2), blocks.map { it.lanes })
    }

    @Test fun consecutiveEventsShareOneLane() {
        val blocks = bandBlocks(
            day,
            listOf(
                at(1, LocalTime.of(14, 0), LocalTime.of(15, 30)),
                at(2, LocalTime.of(15, 45), LocalTime.of(17, 15)),
            ),
        )

        assertEquals(listOf(0, 0), blocks.map { it.lane })
        assertEquals(listOf(1, 1), blocks.map { it.lanes })
    }

    @Test fun allDayEventsAreMarksNotBlocks() {
        val events = listOf(allDay(1))

        assertEquals(emptyList(), bandBlocks(day, events))
        assertEquals(listOf(1L), allDayMarks(day, events).map { it.eventId })
    }

    @Test fun weekOfStartsOnMonday() {
        val monday = LocalDate.of(2026, 11, 30)
        val expected = (0L..6L).map { monday.plusDays(it) }

        assertEquals(expected, weekOf(monday))
        assertEquals(expected, weekOf(monday.plusDays(3)))
        assertEquals(expected, weekOf(monday.plusDays(6)))
    }
}
