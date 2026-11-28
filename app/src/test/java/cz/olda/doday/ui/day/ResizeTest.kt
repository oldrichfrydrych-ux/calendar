package cz.olda.doday.ui.day

import cz.olda.doday.data.EventInstance
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Where a dragged edge lands.
 *
 * Quarter hours because that is how Olda's calendar is actually written, and because a drag
 * that lands on 18:07 is a drag that has to be done again. The floor and the ceiling are the
 * two ends he can reach by accident: dragging up past the start, and dragging down off the
 * bottom of the day.
 */
class ResizeTest {

    private val day = LocalDate.of(2026, 12, 1)

    private fun event(fromHour: Int, toHour: Int, allDay: Boolean = false, days: Long = 0) =
        EventInstance(
            eventId = 1,
            calendarId = 2,
            title = "Gym",
            location = null,
            description = null,
            allDay = allDay,
            start = LocalDateTime.of(day, LocalTime.of(fromHour, 0)),
            end = LocalDateTime.of(day.plusDays(days), LocalTime.of(toHour, 0)),
            color = 0,
            recurring = false,
            beginMillis = 1,
        )

    /**
     * The rounding on its own, because two gestures now share it at two grains: the quarter hour
     * on Den's grid, where a pixel is a minute and a half, and the hour on a Týden band, where a
     * pixel is nineteen.
     */
    @Test fun snappedMinuteRoundsToTheNearestStep() {
        assertEquals(600, snappedMinute(607))
        assertEquals(600, snappedMinute(607, step = 60))
        assertEquals(660, snappedMinute(650, step = 60))
    }

    @Test fun itSnapsToQuarterHours() {
        val start = 18 * 60

        assertEquals(19 * 60, resizedEnd(start, draggedToMinute = 19 * 60 + 7))
        assertEquals(19 * 60 + 15, resizedEnd(start, draggedToMinute = 19 * 60 + 8))
        assertEquals(19 * 60 + 30, resizedEnd(start, draggedToMinute = 19 * 60 + 29))
    }

    /** Dragged up past its own start, an event stops at a quarter of an hour long. */
    @Test fun itNeverGoesShorterThanAQuarterHour() {
        val start = 18 * 60

        assertEquals(start + 15, resizedEnd(start, draggedToMinute = start))
        assertEquals(start + 15, resizedEnd(start, draggedToMinute = start - 240))
    }

    /** A multi-day event is not something to build by dragging. */
    @Test fun itStopsAtMidnight() {
        val start = 23 * 60

        assertEquals(24 * 60, resizedEnd(start, draggedToMinute = 24 * 60 + 90))
        assertEquals(24 * 60, resizedEnd(start, draggedToMinute = 30 * 60))
    }

    @Test fun anOrdinaryEventCanBeResized() {
        assertTrue(canResize(event(fromHour = 18, toHour = 19)))
    }

    @Test fun allDayAndMultiDayCannotBe() {
        assertFalse(canResize(event(fromHour = 0, toHour = 0, allDay = true)), "all-day")
        assertFalse(canResize(event(fromHour = 21, toHour = 1, days = 1)), "overnight")
    }
}
