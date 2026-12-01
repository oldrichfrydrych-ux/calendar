package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.coroutines.CoroutineContext

/**
 * Where the holiday cache is read and parsed.
 *
 * `rememberHolidaysIn` calls this from `produceState`, whose block runs in the composition's
 * own context — the main thread. The repository put only the *network* leg on IO, so the cache
 * file's read and its JSON parse were on the frame budget: a few milliseconds at launch and
 * again on the first swipe into a new year. `docs/design.md` has recorded it since Phase 2.
 *
 * Counted rather than timed. A dispatcher that counts what is handed to it says plainly whether
 * the work left the caller's thread; a stopwatch would only say that this phone was quick today.
 */
@RunWith(AndroidJUnit4::class)
class HolidayThreadTest {

    private class Counting(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatches = 0
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatches++
            delegate.dispatch(context, block)
        }
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** A year in the past is never refreshed, so a cache file is the whole answer: no network. */
    private val year = 1999
    private val country = "ZZ"

    @Before fun putAHolidayInTheCache() {
        val dir = File(context.filesDir, "holidays").apply { mkdirs() }
        File(dir, "${country}_$year.json").writeText(
            """[{"date":"1999-07-05","name":"Saints Cyril and Methodius Day",""" +
                """"localName":"Den slovanských věrozvěstů","kind":"PUBLIC","cc":"ZZ"}]""",
        )
    }

    @Test fun theCacheIsReadAwayFromTheCallersThread() {
        val io = Counting(Dispatchers.IO)
        val repository = HolidayRepository(context, io)

        val holidays = runBlocking(Dispatchers.Main) { repository.holidays(country, year) }

        assertEquals(1, holidays.size)
        assertEquals("Den slovanských věrozvěstů", holidays.single().localName)
        assertTrue(
            "the cache was read on the thread that asked for it",
            io.dispatches > 0,
        )
    }
}
