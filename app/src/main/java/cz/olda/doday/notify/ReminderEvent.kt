package cz.olda.doday.notify

import android.content.Intent
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** The event a tapped reminder is about: enough to open its detail screen with nothing behind it. */
data class ReminderEvent(val eventId: Long, val beginMillis: Long, val day: java.time.LocalDate)

/**
 * The event this intent was sent to open, or null if it was not sent by a reminder.
 *
 * The day is worked out here rather than carried in the notification, because it is the one
 * thing that can be got wrong: the calendar provider keeps an all-day event's start as midnight
 * **UTC**, not midnight where the phone is. Reading it in the local zone would put an all-day
 * event on the day before in any zone behind UTC, and the detail screen would be asked for a
 * day the event does not fall on. This mirrors what `CalendarRepository` does when it reads the
 * same events.
 */
fun Intent.reminderEvent(zone: ZoneId = ZoneId.systemDefault()): ReminderEvent? {
    val eventId = getLongExtra(ReminderNotifications.EXTRA_EVENT_ID, -1)
    if (eventId <= 0) return null
    val begin = getLongExtra(ReminderNotifications.EXTRA_BEGIN, 0)
    val allDay = getBooleanExtra(ReminderNotifications.EXTRA_ALL_DAY, false)
    val read = if (allDay) ZoneOffset.UTC else zone
    val day = LocalDateTime.ofInstant(Instant.ofEpochMilli(begin), read).toLocalDate()
    return ReminderEvent(eventId = eventId, beginMillis = begin, day = day)
}
