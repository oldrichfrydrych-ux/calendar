package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Inbox keeping up with the task app, without being asked.
 *
 * Olda ticks something off in the task app and comes back: the goal counts here must already be
 * right. That is a `ContentObserver` per kind, and the half that matters as much is letting it
 * go again when the screen that was collecting is gone.
 */
@RunWith(AndroidJUnit4::class)
class ProviderInboxWatchTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun clean() = FakeInboxProvider.reset()

    @Test fun aChangeInTheTaskAppReachesTheFlow() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf<Any?>(9L, "Běh", 45, 2, "WEEK", 1L))
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        val seen = mutableListOf<List<Goal>>()
        val job = launch { inbox.goals.collect { seen += it } }
        withTimeout(2_000) { while (seen.isEmpty()) delay(10) }

        FakeInboxProvider.goalRows = listOf(
            arrayOf<Any?>(9L, "Běh", 45, 2, "WEEK", 1L),
            arrayOf<Any?>(10L, "Kino", 90, 1, "MONTH", 1L),
        )
        context.contentResolver.notifyChange(InboxContract.goals(FakeInboxProvider.AUTHORITY), null)

        withTimeout(2_000) { while (seen.last().size < 2) delay(10) }
        job.cancel()
    }

    /** An observer left registered on a screen he has left is a leak that keeps the flow alive. */
    @Test fun theObserverGoesWhenNobodyIsListening() = runBlocking {
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)
        val seen = mutableListOf<List<Goal>>()
        val job = launch { inbox.goals.collect { seen += it } }
        withTimeout(2_000) { while (seen.isEmpty()) delay(10) }

        job.cancelAndJoin()
        val afterCancel = seen.size
        context.contentResolver.notifyChange(InboxContract.goals(FakeInboxProvider.AUTHORITY), null)
        delay(300)

        assertEquals(afterCancel, seen.size)
    }
}
