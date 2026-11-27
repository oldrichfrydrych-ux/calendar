package cz.olda.doday.ui.editor

import cz.olda.doday.R
import org.junit.Test
import kotlin.test.assertEquals

/**
 * How a reminder offset reads in Czech.
 *
 * The sheet offers six, but an event made in Google Calendar can arrive with any number of
 * minutes, so every one of them has to read as something — including the ones Czech counts
 * differently, where "2 dny" and "5 dní" are not the same word.
 */
class RemindersTest {

    @Test fun theOffsetsAreTheOnesWeAgreed() {
        assertEquals(listOf(-1, 0, 10, 30, 60, 1440), reminderOffsets())
    }

    @Test fun noneAndAtTheTimeHaveWordsOfTheirOwn() {
        assertEquals(Wording(R.string.reminder_none), reminderWording(-1))
        assertEquals(Wording(R.string.reminder_at_time), reminderWording(0))
    }

    @Test fun minutesHoursAndDaysEachReadRight() {
        assertEquals(Wording(R.string.reminder_minutes, 10), reminderWording(10))
        assertEquals(Wording(R.string.reminder_minutes, 30), reminderWording(30))
        assertEquals(Wording(R.string.reminder_hour), reminderWording(60))
        assertEquals(Wording(R.string.reminder_hours, 2), reminderWording(120))
        assertEquals(Wording(R.string.reminder_day), reminderWording(1440))
    }

    /** Czech counts in three, so two days and five days take different words. */
    @Test fun daysAreCounted() {
        assertEquals(Wording(R.string.reminder_days_few, 2), reminderWording(2880))
        assertEquals(Wording(R.string.reminder_days_many, 7), reminderWording(10080))
    }
}
