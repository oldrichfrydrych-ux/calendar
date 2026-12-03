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

    private val gym = Goal(
        id = "test-goal",
        title = "Gym",
        lengthMinutes = 90,
        timesPerPeriod = 2,
        period = GoalPeriod.WEEK,
    )

    @After fun clearUp() = runBlocking {
        LocalInbox(context).remove(captured.id)
        LocalInbox(context).removeGoal(gym.id)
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

    /**
     * A goal is the one thing in Do-day Olda types once and expects to still be there in a
     * month: read through a second instance, the way the app reads it after being closed.
     */
    @Test fun aGoalSurvivesBeingStored() = runBlocking {
        LocalInbox(context).addGoal(gym)

        val read = LocalInbox(context).goals.first().single { it.id == gym.id }

        assertEquals("Gym", read.title)
        assertEquals(90, read.lengthMinutes)
        assertEquals(2, read.timesPerPeriod)
        assertEquals(GoalPeriod.WEEK, read.period)
    }

    @Test fun aGoalCanBeChanged() = runBlocking {
        val inbox = LocalInbox(context)
        inbox.addGoal(gym)

        inbox.updateGoal(gym.copy(timesPerPeriod = 3))

        val mine = inbox.goals.first().filter { it.id == gym.id }
        assertEquals(1, mine.size)
        assertEquals(3, mine.single().timesPerPeriod)
    }

    @Test fun aGoalCanBeRemoved() = runBlocking {
        val inbox = LocalInbox(context)
        inbox.addGoal(gym)

        inbox.removeGoal(gym.id)

        assertTrue(inbox.goals.first().none { it.id == gym.id })
    }

    /**
     * Cíle counts goals, so every goal written has to reach the home screen.
     *
     * In the store rather than in the screens, because there are three ways to change a goal
     * and a fourth will arrive with the task app; one of them forgetting to poke would leave
     * the widget counting a goal Olda had already deleted.
     */
    @Test fun writingAGoalPokesTheWidgets() = runBlocking {
        var pokes = 0
        val inbox = LocalInbox(context) { pokes++ }

        inbox.addGoal(gym)
        inbox.updateGoal(gym.copy(timesPerPeriod = 3))
        inbox.removeGoal(gym.id)

        assertEquals(3, pokes)
    }

    /** A captured line is not a goal: Cíle does not count it, so nothing has to redraw. */
    @Test fun capturingALineDoesNot() = runBlocking {
        var pokes = 0
        val inbox = LocalInbox(context) { pokes++ }

        inbox.add(captured)

        assertEquals(0, pokes)
    }

    /** One store, two lists: writing either must not wipe the other. */
    @Test fun goalsAndItemsDoNotDisturbEachOther() = runBlocking {
        val inbox = LocalInbox(context)

        inbox.add(captured)
        inbox.addGoal(gym)

        assertTrue(inbox.items.first().any { it.id == captured.id })
        assertTrue(inbox.goals.first().any { it.id == gym.id })
    }
}
