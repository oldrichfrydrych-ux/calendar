package cz.olda.doday.notify

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Reading a tapped reminder's extras into the event it is about.
 *
 * On the device rather than on the JVM only because `Intent` is Android's, and without a
 * Compose rule because nothing here draws: a rule that never composes still leaves an activity
 * for the next test to race.
 */
@RunWith(AndroidJUnit4::class)
class ReminderEventTest {

    private val prague: ZoneId = ZoneId.of("Europe/Prague")

    private fun intentWith(eventId: Long, begin: Long, allDay: Boolean) = Intent()
        .putExtra(ReminderNotifications.EXTRA_EVENT_ID, eventId)
        .putExtra(ReminderNotifications.EXTRA_BEGIN, begin)
        .putExtra(ReminderNotifications.EXTRA_ALL_DAY, allDay)

    @Test fun anOrdinaryReminderNamesTheDayItStartsOn() {
        // 1 December 2026, 09:00 in Prague.
        val begin = LocalDateTime.of(2026, 12, 1, 9, 0).atZone(prague).toInstant().toEpochMilli()

        val open = intentWith(7, begin, allDay = false).reminderEvent(prague)

        assertEquals(7L, open?.eventId)
        assertEquals(begin, open?.beginMillis)
        assertEquals(LocalDate.of(2026, 12, 1), open?.day)
    }

    /**
     * The trap: an all-day event's start is midnight UTC, not midnight here.
     *
     * The provider stores all-day events in UTC, so reading one in the local zone would put it
     * on the day before in any zone behind UTC, and the detail screen would be asked for a day
     * the event does not fall on.
     */
    @Test fun anAllDayReminderNamesItsOwnDayNotTheLocalOne() {
        val begin = LocalDateTime.of(2026, 12, 1, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        val here = intentWith(8, begin, allDay = true).reminderEvent(prague)
        val behind = intentWith(8, begin, allDay = true).reminderEvent(ZoneId.of("America/Chicago"))

        assertEquals(LocalDate.of(2026, 12, 1), here?.day)
        assertEquals(LocalDate.of(2026, 12, 1), behind?.day)
    }

    @Test fun anIntentWithoutTheExtrasIsNotAReminder() {
        assertNull(Intent().reminderEvent(prague))
    }
}
