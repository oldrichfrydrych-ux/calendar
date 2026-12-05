package cz.olda.doday.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * The plumbing that keeps the home screen current.
 *
 * `NextWakeTest` decides *when* to look again; this is about whether the looking is actually
 * arranged with the system — a job that was never scheduled and an alarm that was never set
 * both look exactly like a widget that is simply slow.
 */
@RunWith(AndroidJUnit4::class)
class WidgetWatchTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * Put back what the test took away.
     *
     * These are Olda's own phone's: if he has a widget on his home screen, cancelling its watch
     * and walking away would leave it stale until he placed another one.
     */
    @After fun restore() {
        val manager = AppWidgetManager.getInstance(context)
        val placed = WIDGET_PROVIDERS.any {
            manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty()
        }
        if (placed) {
            scheduleCalendarWatch(context)
            scheduleWakeAt(context, LocalDateTime.now().plusMinutes(5))
        }
    }

    @Test fun theCalendarWatchIsScheduledAndCancelled() {
        scheduleCalendarWatch(context)
        assertTrue("the watch was not scheduled", calendarWatchScheduled(context))

        cancelCalendarWatch(context)
        assertFalse("the watch outlived the last widget", calendarWatchScheduled(context))
    }

    @Test fun aWakeIsArmedAndCancelled() {
        scheduleWakeAt(context, LocalDateTime.now().plusMinutes(5))
        assertTrue("no wake was armed", wakeArmed(context))

        cancelWake(context)
        assertFalse("the wake outlived the last widget", wakeArmed(context))
    }

    /** An alarm whose receiver the manifest does not declare never reaches anything. */
    @Test fun theWakeReceiverIsDeclared() {
        val found = context.packageManager.queryBroadcastReceivers(
            Intent(ACTION_WIDGET_WAKE).setPackage(context.packageName),
            0,
        )

        val names = found.map { it.activityInfo.name }
        assertTrue(
            "the wake receiver is not declared, found $names",
            names.contains(WidgetWakeReceiver::class.java.name),
        )
    }

    /** Likewise a job whose service is not declared: `schedule` throws and nothing watches. */
    @Test fun theWatchJobServiceIsDeclared() {
        assertNotNull(
            "CalendarWatchJob is not in the manifest",
            context.packageManager.resolveService(
                Intent().setComponent(ComponentName(context, CalendarWatchJob::class.java)),
                0,
            ),
        )
    }
    /**
     * The watch comes back by itself, which the ledger claimed and the code did not do.
     *
     * `JobScheduler` is not asked to persist the job — that is a permission — so a reboot or a
     * force-stop drops it, and `onEnabled` fires only when the *first* widget of a provider is
     * placed. Nothing in the render path armed it, so after every reboot an event added on the
     * laptop took up to half an hour to arrive instead of seconds, for good. Rendering now
     * arms it, and arming twice must be free.
     */
    @Test fun ensuringTheWatchBringsItBackAndIsFreeTwice() {
        cancelCalendarWatch(context)
        assertFalse("the watch was still there", calendarWatchScheduled(context))

        ensureCalendarWatch(context)
        assertTrue("rendering did not bring the watch back", calendarWatchScheduled(context))

        ensureCalendarWatch(context)
        assertTrue("a second render dropped the watch", calendarWatchScheduled(context))
    }

    /**
     * Only the ones that read the calendar hold the watch open.
     *
     * `stopWatching` used to count every widget in `WIDGET_PROVIDERS`, which includes Měsíc
     * (its own loader) and Přidat (reads nothing). With Přidat on the home screen, removing
     * Dnes left the job re-arming itself on every calendar change for ever, with no widget
     * that needed redrawing.
     *
     * Agenda joined them on 5 December: it draws seven days of the calendar, so an unwatched
     * one would keep this morning's list until the phone was rebooted. Přidat reads nothing
     * and is still deliberately absent.
     *
     * This is the one place the list is pinned. A second test asserting the same thing was
     * written for part three and taken out again the same day: two copies of one expectation
     * are how a list gets updated in one of them and not the other, which is exactly what
     * happened — the full device suite caught it.
     */
    @Test fun onlyTheCalendarReadersKeepTheWatchOpen() {
        assertEquals(
            listOf(
                NextWidgetProvider::class.java,
                TodayWidgetProvider::class.java,
                GoalsWidgetProvider::class.java,
                AgendaWidgetProvider::class.java,
            ),
            WATCHING_PROVIDERS,
        )
        assertTrue(
            "a watcher is not a widget the app refreshes",
            WIDGET_PROVIDERS.containsAll(WATCHING_PROVIDERS),
        )
    }

}
