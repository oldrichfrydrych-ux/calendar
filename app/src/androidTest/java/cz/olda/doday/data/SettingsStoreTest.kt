package cz.olda.doday.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

/**
 * The free-time window as it is actually stored on Olda's phone.
 *
 * The unit tests prove the window repairs itself; this proves the stored pair survives the trip
 * and that the two cases a real phone will meet come back sensible: one set up before this
 * change, where the keys are simply absent, and one whose stored pair cannot be counted with.
 *
 * It writes the two keys by their published names rather than through `SettingsStore`, because
 * that is the only way to be a phone that has never heard of them.
 */
@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val startKey = intPreferencesKey("free_window_start")
    private val endKey = intPreferencesKey("free_window_end")

    private var his: Pair<Int?, Int?> = null to null

    /** Olda's own window is in this file; the test borrows it and puts it back. */
    @Before fun borrowIt() {
        runBlocking {
            val stored = context.store.data.first()
            his = stored[startKey] to stored[endKey]
        }
    }

    @After fun giveItBack() {
        runBlocking {
            context.store.edit { p ->
                his.first?.let { p[startKey] = it } ?: p.remove(startKey)
                his.second?.let { p[endKey] = it } ?: p.remove(endKey)
            }
        }
    }

    @Test fun aWindowSurvivesBeingStored() = runBlocking {
        SettingsStore(context).update { it.copy(freeWindow = freeWindowOf(5, 23)) }

        val read = SettingsStore(context).settings.first().freeWindow

        assertEquals(LocalTime.of(5, 0), read.start)
        assertEquals(LocalTime.of(23, 0), read.end)
    }

    /** A phone Do-day was installed on before the window existed. */
    @Test fun aPhoneWithNoWindowStoredGetsTheDefault() = runBlocking {
        context.store.edit { it.remove(startKey); it.remove(endKey) }

        assertEquals(FreeWindow.Default, SettingsStore(context).settings.first().freeWindow)
    }

    /** Minutes from midnight, 22:00 to 08:00 — a day that ends before it begins. */
    @Test fun anImpossibleStoredWindowIsRepaired() = runBlocking {
        context.store.edit { it[startKey] = 1320; it[endKey] = 480 }

        val read = SettingsStore(context).settings.first().freeWindow

        assertTrue("the day ended before it began: $read", read.end > read.start)
        assertTrue("a $read day", read.minutes >= 120)
    }
}
