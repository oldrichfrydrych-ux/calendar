package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * The Inbox as it is actually stored on Olda's phone.
 *
 * `FakeInboxTest` proves the screens are tested against something that behaves; this proves the
 * thing behind them keeps what it was given. A capture that reads back empty after the app is
 * closed would look exactly like an event that saved and then vanished.
 */
@RunWith(AndroidJUnit4::class)
class LocalInboxTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val captured = InboxItem(
        id = "test-item",
        title = "Zubař",
        lengthMinutes = 60,
        wishedFor = LocalDateTime.of(2026, 12, 3, 9, 0),
    )

    @After fun clearUp() = runBlocking {
        LocalInbox(context).remove(captured.id)
    }

    @Test fun whatIsAddedComesBack() = runBlocking {
        val inbox = LocalInbox(context)

        inbox.add(captured)

        assertTrue(inbox.items.first().any { it.id == captured.id })
    }

    /**
     * Read through a second instance, which is what the app does after it has been closed and
     * opened again: if this only worked in memory, a capture would be gone by the morning.
     */
    @Test fun itSurvivesBeingReadByAnotherInstance() = runBlocking {
        LocalInbox(context).add(captured)

        val read = LocalInbox(context).items.first().single { it.id == captured.id }

        assertEquals("Zubař", read.title)
        assertEquals(60, read.lengthMinutes)
        assertEquals(LocalDateTime.of(2026, 12, 3, 9, 0), read.wishedFor)
    }

    @Test fun removingOneTakesItAway() = runBlocking {
        val inbox = LocalInbox(context)
        inbox.add(captured)

        inbox.remove(captured.id)

        assertTrue(inbox.items.first().none { it.id == captured.id })
    }
}
