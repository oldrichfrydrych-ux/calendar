package cz.olda.doday.ui.free

import org.junit.Test
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The hours a day is worth counting, which until now were a number I chose.
 *
 * It is the most consequential setting in the app: the same pair decides the free hours in Den
 * and Týden, the free days in Měsíc, and where a block sits on a Týden band. So it is also the
 * one setting that can make every figure in the app nonsense, and the repairs below are what
 * stop it — a day cannot end before it starts, and an hour-long day is not a day.
 */
class FreeWindowTest {

    @Test fun theDefaultIsTheDayPhaseTwoChose() {
        assertEquals(LocalTime.of(6, 0), FreeWindow.Default.start)
        assertEquals(LocalTime.of(22, 0), FreeWindow.Default.end)
        assertEquals(960, FreeWindow.Default.minutes)
    }

    @Test fun itRefusesAWindowThatEndsBeforeItStarts() {
        val window = freeWindowOf(startHour = 20, endHour = 8)

        assertTrue(window.end > window.start, "the day ended before it began: $window")
    }

    /** An hour-long day would leave every free figure in the app saying nothing. */
    @Test fun itRefusesAWindowTooShortToMeanAnything() {
        val window = freeWindowOf(startHour = 9, endHour = 10)

        assertTrue(window.minutes >= 120, "a $window day")
    }

    @Test fun itHoldsInsideTheDay() {
        val window = freeWindowOf(startHour = -3, endHour = 48)

        assertTrue(window.start >= LocalTime.of(0, 0), "$window")
        assertTrue(window.end <= LocalTime.of(23, 0), "$window")
    }

    @Test fun aSensibleWindowIsLeftAlone() {
        assertEquals(
            FreeWindow(LocalTime.of(5, 0), LocalTime.of(23, 0)),
            freeWindowOf(startHour = 5, endHour = 23),
        )
    }

    /** Five labels under the bands, from one end of the window to the other. */
    @Test fun theAxisSpreadsAcrossTheWindow() {
        assertEquals(listOf(6, 10, 14, 18, 22), axisHours(FreeWindow.Default))

        val wide = axisHours(freeWindowOf(5, 23))
        assertEquals(5, wide.size)
        assertEquals(5, wide.first())
        assertEquals(23, wide.last())
        assertEquals(wide.sorted(), wide, "the hours are out of order: $wide")
    }

    /** Five labels across two hours would print one of them twice: "9 10 10 11 11". */
    @Test fun theAxisDoesNotRepeatItselfOnAShortWindow() {
        val short = axisHours(freeWindowOf(9, 11))

        assertEquals(short.distinct(), short, "the axis said an hour twice: $short")
        assertEquals(9, short.first())
        assertEquals(11, short.last())
    }

    /** The widest window Olda can set; the axis has to read sensibly there too. */
    @Test fun theAxisSpreadsAcrossTheWholeDay() {
        val all = axisHours(freeWindowOf(0, 23))

        assertEquals(5, all.size)
        assertEquals(0, all.first())
        assertEquals(23, all.last())
        assertEquals(all.distinct(), all, "the axis said an hour twice: $all")
        assertEquals(all.sorted(), all, "the hours are out of order: $all")
    }
}
