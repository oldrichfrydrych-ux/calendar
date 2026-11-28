package cz.olda.doday.ui.editor

import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * What happens to the other end when Olda moves one.
 *
 * Pure `java.time`, so every rule below is a sentence with one answer rather than something to
 * discover on a phone. The rules exist because a picker can say things a finger on a grid
 * cannot: a time before the start, a date before the start's, midnight in the middle.
 */
class EditorTimesTest {

    private val day = LocalDate.of(2026, 12, 1)
    private fun at(hour: Int, minute: Int = 0, on: LocalDate = day): LocalDateTime =
        LocalDateTime.of(on, LocalTime.of(hour, minute))

    @Test fun theEndFollowsTheStartAndKeepsTheLength() {
        val (start, end) = movedStart(at(15), at(16, 30), to = at(17))

        assertEquals(at(17), start)
        assertEquals(at(18, 30), end)
    }

    @Test fun aStartMovedPastMidnightTakesTheEndWithIt() {
        val (start, end) = movedStart(at(22), at(23), to = at(23, 30))

        assertEquals(at(23, 30), start)
        assertEquals(at(0, 30, day.plusDays(1)), end)
    }

    /**
     * An hour before its own start is a mistake, not a twenty-three-hour event — and refusing
     * it must leave the event he already had alone.
     *
     * The first version of this returned one snap after the start, which refused the pick and
     * destroyed the event in the same breath: a 09:00–17:00 block whose end was mis-picked
     * became 09:00–09:15, silently. Found by the branch review.
     */
    @Test fun aRefusedEndLeavesTheEventAsItWas() {
        assertEquals(at(16, 30), movedEnd(at(15), at(16, 30), to = at(14)))
        assertEquals(at(17), movedEnd(at(9), at(17), to = at(2)))
    }

    /** With nothing worth keeping, the shortest an event may be. */
    @Test fun aRefusedEndOnAnAlreadyBackwardsEventGetsOneSnap() {
        assertEquals(at(15, 15), movedEnd(at(15), at(15), to = at(14)))
    }

    /** One in the morning after a ten o'clock start is a night, and a night is three hours. */
    @Test fun anEndEarlierInTheDayThanTheStartMeansTomorrow() {
        assertEquals(at(1, on = day.plusDays(1)), movedEnd(at(22), at(23), to = at(1)))
    }

    @Test fun anEndTheSameAsTheStartGetsOneSnap() {
        assertEquals(at(15, 15), movedEnd(at(15), at(15), to = at(15)))
    }

    @Test fun anEndDateBeforeTheStartsIsPulledToIt() {
        assertEquals(at(16), movedEnd(at(15), at(16), to = at(16, on = day.minusDays(1))))
    }

    /** A 22:00–01:00 event made all-day is one day off, not two. */
    @Test fun anAllDayEventNeverSpansTwoDaysByAccident() {
        assertEquals(day, allDayEnd(at(22), at(1, on = day.plusDays(1))).toLocalDate())
    }

    /**
     * And its end never lands before its start.
     *
     * Pulling 2 December 01:00 back onto the first gave an end nine hours before the start: the
     * sheet then read "od 22:00 do 01:00" on one day, and turning all-day back off saved a
     * zero-length event over the real one. Found by the branch review.
     */
    @Test fun anAllDayEventsEndNeverLandsBeforeItsStart() {
        assertEquals(at(22), allDayEnd(at(22), at(1, on = day.plusDays(1))))
    }

    /** One that really does span days keeps them. */
    @Test fun anEventThatReallySpansDaysKeepsThem() {
        assertEquals(day.plusDays(3), allDayEnd(at(10), at(10, on = day.plusDays(3))).toLocalDate())
    }
}
