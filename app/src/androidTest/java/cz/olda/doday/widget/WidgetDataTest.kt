package cz.olda.doday.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarRepository
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.free.FreeWindow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The one place the widgets read the day from.
 *
 * Both branches are reachable here, which was a surprise: instrumentation tests run inside the
 * app's own process, and `installDebug` grants it calendar access, so the loader sees a real
 * calendar. The no-access branch — the one that must draw the "allow access" card rather than an
 * empty one — is reached by handing the answer in, which is why `granted` is a parameter.
 *
 * Every number the widgets *show* is decided in the pure content builders and unit-tested
 * against made-up events. This is about the seam: that the loader answers, that it answers with
 * Olda's own settings, and that nothing it does can throw — a provider that throws is a widget
 * that disappears off the wallpaper until the phone is rebooted.
 */
@RunWith(AndroidJUnit4::class)
class WidgetDataTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.now()

    @Test fun withoutCalendarAccessThereIsNoData() = runBlocking {
        assertNull(loadWidgetData(context, today, today.plusDays(7), granted = false))
    }

    @Test fun withAccessItReadsTheDay() = runBlocking {
        val data = loadWidgetData(context, today, today.plusDays(7))

        assertNotNull("the loader gave nothing on a phone that has access", data)
    }

    /** His own window, not the default — every fraction on Dnes's bar hangs off this. */
    @Test fun itCarriesHisOwnFreeWindow() = runBlocking {
        val stored = SettingsStore(context).settings.first().freeWindow
        val data = requireNotNull(loadWidgetData(context, today, today.plusDays(1)))

        assertEquals(stored, data.window)
    }

    @Test fun itCarriesTheThemeHeChose() = runBlocking {
        val data = requireNotNull(loadWidgetData(context, today, today.plusDays(1)))

        assertEquals(oldasDarkSetting(context), data.dark)
    }

    /** Only the ticked calendars, as every screen in the app shows. */
    @Test fun itOnlyCarriesEventsFromCalendarsHeShows() = runBlocking {
        val data = requireNotNull(loadWidgetData(context, today.minusDays(7), today.plusDays(7)))

        assertTrue(
            "an event from a calendar he does not show got through",
            data.events.all { data.choices.shows(it.calendarId) },
        )
    }

    /**
     * A widget placed before Do-day has ever been opened.
     *
     * Inherited from part one's Review Focus, where nothing could break on it: part one drew a
     * month grid from the calendar alone. Now three cards read a free window, a set of ticked
     * calendars and a list of goals, and on that phone none of the three has ever been written.
     * They must draw an empty day rather than nothing, because nothing is the "allow access"
     * card — which would be a lie about why the widget is empty.
     *
     * It builds that phone's `WidgetData` instead of clearing Olda's own, which an earlier
     * version of this test did behind a `try`/`finally`. `finally` does not run when the
     * process dies, and a device run that dies is the one thing this project's notes say
     * happens — so a flake would have cost him his window, his calendar ticks and his theme
     * with no way back. The never-configured values are what the loader itself would pass:
     * `CalendarChoices.none` with `configured = false`, straight into the real store, which
     * reads his actual calendars and changes nothing.
     */
    @Test fun aWidgetPlacedBeforeTheAppHasEverRunStillDraws() = runBlocking {
        val store = CalendarStore(CalendarRepository(context))
        val choices = store.calendarsWithChoices(CalendarChoices.none, configured = false).second
        val fresh = WidgetData(
            events = store.load(today, today.plusDays(2), choices).filter { choices.shows(it.calendarId) },
            choices = choices,
            goals = emptyList(),
            window = FreeWindow.Default,
            dark = false,
        )

        val now = today.atTime(10, 0)
        assertEquals(4, todayContent(fresh, now).hourLabels.size)
        assertNotNull(nextContent(fresh, now))
        assertEquals(NO_GOALS, goalsContent(fresh, today, rows = 3).emptyLabel)
    }

    /** A span nobody would ask for, because a widget may never throw. */
    @Test fun itNeverThrowsWhateverTheSpanIs() = runBlocking {
        assertNotNull(loadWidgetData(context, today, today.minusDays(3)))
        assertNotNull(loadWidgetData(context, today.minusYears(1), today.plusYears(1)))
        Unit
    }
}
