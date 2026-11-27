package cz.olda.doday.notify

import android.provider.CalendarContract.CalendarAlerts
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarRepository
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.createTestCalendar
import cz.olda.doday.data.grantCalendarAccess
import cz.olda.doday.data.removeTestCalendar
import cz.olda.doday.ui.theme.CalendarColor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * An unticked calendar may not buzz.
 *
 * Carried out of Phase 1 and assigned here: `postDue` filtered on the provider's own VISIBLE
 * flag, so the one place that is meant to decide which calendars Do-day shows — Olda's ticks in
 * the Settings sheet — was not consulted by the thing most likely to interrupt him.
 *
 * Against the real provider, into a calendar the test makes and removes, like the recurring
 * writes. It asserts what `postDue` decided to post rather than what Android drew: whether a
 * notification is visible depends on channels and Do Not Disturb, which are not what is being
 * tested here.
 */
@RunWith(AndroidJUnit4::class)
class ReminderChoicesTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = CalendarRepository(context)

    private var calendarId = 0L

    @Before fun makeACalendarOfOurOwn() {
        assumeTrue(
            "the debug build has no calendar access: open Do-day (debug) once and allow it",
            grantCalendarAccess(),
        )
        calendarId = context.createTestCalendar()
    }

    @After fun takeItAway() {
        if (calendarId != 0L) context.removeTestCalendar(calendarId)
    }

    /** An event starting in an hour, with an alert that is due right now. */
    private fun eventWithAlertDueNow(): Long {
        val start = LocalDateTime.now().plusHours(1)
        val eventId = runBlocking {
            repository.save(
                EventDraft(
                    calendarId = calendarId,
                    title = "Porada",
                    start = start,
                    end = start.plusHours(1),
                    reminderMinutes = 60,
                ),
            )
        }
        val begin = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        // Written by hand rather than waiting for the provider to schedule one: the alert is
        // the input to what is being tested, and an hour is too long to wait for it.
        context.contentResolver.insert(
            CalendarAlerts.CONTENT_URI,
            android.content.ContentValues().apply {
                put(CalendarAlerts.EVENT_ID, eventId)
                put(CalendarAlerts.BEGIN, begin)
                put(CalendarAlerts.END, begin + 3_600_000)
                put(CalendarAlerts.ALARM_TIME, now)
                put(CalendarAlerts.CREATION_TIME, now)
                put(CalendarAlerts.RECEIVED_TIME, now)
                put(CalendarAlerts.NOTIFY_TIME, now)
                put(CalendarAlerts.STATE, CalendarAlerts.STATE_SCHEDULED)
                put(CalendarAlerts.MINUTES, 60)
            },
        )
        return eventId
    }

    private fun showing(vararg calendars: Long) = CalendarChoices(
        calendars.map { CalendarChoice(it, CalendarColor.WORK) },
    )

    @Test fun aTickedCalendarStillNotifies() {
        val eventId = eventWithAlertDueNow()

        val posted = ReminderNotifications.postDue(context, showing(calendarId))

        assertEquals(listOf(eventId), posted)
    }

    @Test fun anUntickedCalendarDoesNot() {
        eventWithAlertDueNow()

        // Everything ticked except this one.
        val posted = ReminderNotifications.postDue(context, showing(calendarId + 1000))

        assertEquals(emptyList<Long>(), posted)
    }
}
