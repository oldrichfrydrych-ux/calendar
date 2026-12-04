package cz.olda.doday.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.data.FakeInboxProvider
import cz.olda.doday.data.InboxContract
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The home screen's half of the shared Inbox.
 *
 * The cards count goals off Olda's calendar, and after this the goals themselves come from the
 * task app — which means the loader now depends on another app being installed, and a widget
 * that depends on something missing must still draw.
 */
@RunWith(AndroidJUnit4::class)
class WidgetInboxTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.now()

    @Before fun clean() = FakeInboxProvider.reset()

    /** A widget may never throw: no task app is an empty card, not a card off the wallpaper. */
    @Test fun withNoTaskAppTheLoaderStillAnswers() = runBlocking {
        assertNotNull(
            loadWidgetData(
                context,
                today,
                today.plusDays(1),
                goalsAuthority = "cz.olda.nothing.provider",
            ),
        )
    }

    @Test fun itTakesItsGoalsFromTheSharedInbox() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf<Any?>(9L, "Běh", 45, 2, "WEEK", 1L))

        val data = requireNotNull(
            loadWidgetData(
                context,
                today,
                today.plusDays(1),
                goalsAuthority = FakeInboxProvider.AUTHORITY,
            ),
        )

        assertEquals(listOf("Běh"), data.goals.map { it.title })
    }

    /**
     * A widget that draws no goals does not wake the task app.
     *
     * Only the Goals widget shows them, and a provider query starts the app that answers it — so
     * every refresh of Today, the one that ticks most often, was cold-starting the whole task
     * app process to fetch rows nobody would draw. Olda's phone pays for that in battery, and
     * a process started this way also applies a restore he has staged, quietly.
     */
    @Test fun aWidgetThatDrawsNoGoalsDoesNotWakeTheTaskApp() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf<Any?>(9L, "Běh", 45, 2, "WEEK", 1L))

        val data = requireNotNull(
            loadWidgetData(
                context,
                today,
                today.plusDays(1),
                goalsAuthority = FakeInboxProvider.AUTHORITY,
                withGoals = false,
            ),
        )

        assertTrue("goals nobody draws", data.goals.isEmpty())
        assertEquals("the task app was never asked", 0, FakeInboxProvider.goalReads)
    }

    @Test fun theWatchJobWakesOnTheInboxToo() {
        scheduleCalendarWatch(context)

        val uris = scheduledTriggerUris(context)
        assertTrue(uris.contains(InboxContract.items(InboxContract.DEFAULT_AUTHORITY)))
        assertTrue(uris.contains(InboxContract.goals(InboxContract.DEFAULT_AUTHORITY)))
    }
}
