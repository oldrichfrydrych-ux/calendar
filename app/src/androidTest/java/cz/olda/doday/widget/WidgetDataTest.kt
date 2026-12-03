package cz.olda.doday.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.data.store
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
     * month grid from the calendar alone. Now the loader reads a free window, a set of ticked
     * calendars and a list of goals out of DataStore, and on that phone none of the three has
     * ever been written. It must answer with the defaults rather than nothing, because nothing
     * draws the "allow access" card — which would be a lie about why the widget is empty.
     *
     * Olda's own settings are in that file, so they are read out whole, cleared, and written
     * back. His goals are left alone: an empty goal list is what a fresh install has anyway,
     * and clearing them to prove it would risk losing them.
     */
    @Test fun aWidgetPlacedBeforeTheAppHasEverRunStillDraws() = runBlocking {
        val his = context.store.data.first().asMap()
        try {
            context.store.edit { it.clear() }

            val data = loadWidgetData(context, today, today.plusDays(1))

            assertNotNull("a fresh phone gave the no-access card instead of an empty day", data)
            val fresh = requireNotNull(data)
            assertEquals(FreeWindow.Default, fresh.window)
            // The whole chain, not just the loader: every one of these reads the window, the
            // choices and the goals, and on this phone all three are absent.
            val now = today.atTime(10, 0)
            assertEquals(4, todayContent(fresh, now).hourLabels.size)
            assertNotNull(nextContent(fresh, now))
            // His goals were not cleared, so how many rows there are is his business: what
            // matters is that the card is built at all and does not ask for more than it has.
            assertTrue("Cile asked for rows it was not given", goalsContent(fresh, today, rows = 3).rows.size <= 3)
        } finally {
            context.store.edit { p ->
                @Suppress("UNCHECKED_CAST")
                for ((key, value) in his) p[key as Preferences.Key<Any>] = value
            }
        }
        Unit
    }

    /** A span nobody would ask for, because a widget may never throw. */
    @Test fun itNeverThrowsWhateverTheSpanIs() = runBlocking {
        assertNotNull(loadWidgetData(context, today, today.minusDays(3)))
        assertNotNull(loadWidgetData(context, today.minusYears(1), today.plusYears(1)))
        Unit
    }
}
