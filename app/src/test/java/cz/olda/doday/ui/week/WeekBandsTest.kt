package cz.olda.doday.ui.week

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.free.freeWindowOf
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt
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

    /** The same event sits in a different place along a different day. */
    @Test fun aBlockIsPlacedAgainstTheWindowItIsGiven() {
        val event = at(1, LocalTime.of(18, 0), LocalTime.of(19, 30))

        val byDefault = bandBlocks(day, listOf(event)).single()
        val wide = bandBlocks(day, listOf(event), freeWindowOf(5, 23)).single()

        assertEquals(0.75f, byDefault.start)
        assertEquals(0.7222222f, wide.start, 0.0001f)
        assertEquals(true, wide.end < byDefault.end)
    }

    /**
     * The band and the free-hours figure describe the same event the same way.
     *
     * They are two files with the same clipping rules written twice, which is exactly the shape
     * of a disagreement: the block says one thing about an event across the window's edge and
     * the number under the week says another.
     */
    @Test fun theBandAndTheFreeMinutesAgreeAboutAnEventAcrossTheEdge() {
        val event = at(1, LocalTime.of(5, 0), LocalTime.of(7, 0))
        val now = LocalDateTime.of(day.minusDays(2), LocalTime.of(9, 0))

        for (window in listOf(freeWindowOf(6, 22), freeWindowOf(5, 23), freeWindowOf(0, 23))) {
            val block = bandBlocks(day, listOf(event), window).single()
            val drawn = ((block.end - block.start) * window.minutes).roundToInt()
            val taken = window.minutes - freeMinutesOn(day, listOf(event), CalendarChoices.none, now, window)

            assertEquals(taken, drawn, "at $window the band drew $drawn and the figure took $taken")
        }
    }

    @Test fun anEventBeforeAWiderWindowIsStillClipped() {
        val event = at(1, LocalTime.of(4, 0), LocalTime.of(6, 0))

        val block = bandBlocks(day, listOf(event), freeWindowOf(5, 23)).single()

        assertEquals(0f, block.start)
        assertEquals(0.0555556f, block.end, 0.0001f)
    }

    @Test fun weekOfStartsOnMonday() {
        val monday = LocalDate.of(2026, 11, 30)
        val expected = (0L..6L).map { monday.plusDays(it) }

        assertEquals(expected, weekOf(monday))
        assertEquals(expected, weekOf(monday.plusDays(3)))
        assertEquals(expected, weekOf(monday.plusDays(6)))
    }

    // --- the suggestions, dashed on the band ---

    private fun ghost(at: LocalTime, minutes: Int, on: LocalDate = day) =
        Ghost(goalId = "g", title = "Gym", at = LocalDateTime.of(on, at), lengthMinutes = minutes)

    /**
     * The same fractions a real event gets, from the same window: a mark that did not line up
     * with the blocks around it would be pointing at the wrong evening.
     */
    @Test fun aGhostIsPlacedByItsTimeLikeAnyBlock() {
        val mark = bandGhosts(day, listOf(ghost(LocalTime.of(17, 0), 60))).single()

        assertEquals(0.6875f, mark.start, 0.0001f)
        assertEquals(0.75f, mark.end, 0.0001f)
        assertEquals("g", mark.goalId)
    }

    @Test fun aGhostOnAnotherDayIsNotOnThisBand() {
        val elsewhere = ghost(LocalTime.of(17, 0), 60, on = day.plusDays(1))

        assertEquals(emptyList(), bandGhosts(day, listOf(elsewhere)))
    }

    /** A suggestion running past the window stops at its edge rather than off the band. */
    @Test fun aGhostIsClippedToTheWindow() {
        val mark = bandGhosts(day, listOf(ghost(LocalTime.of(21, 30), 60))).single()

        assertEquals(0.96875f, mark.start, 0.0001f)
        assertEquals(1f, mark.end, 0.0001f)
    }

    /** Nothing suggested is nothing drawn, which is most days. */
    @Test fun noGhostsIsNoMarks() {
        assertEquals(emptyList(), bandGhosts(day, emptyList()))
    }
}
