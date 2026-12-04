package cz.olda.doday.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * The goals Olda has already typed, moved into the task app the first time it is there.
 *
 * Once, and never again — a second run would double every goal, and a goal counted twice is a
 * week that looks fuller than it is. The local copy stays where it is: a safety copy, not a
 * second record, and nothing here deletes it.
 */
@RunWith(AndroidJUnit4::class)
class InboxMoveTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * A flag file of this test's own.
     *
     * Never Do-day's `inbox` store: a device run that dies part way through would leave Olda's
     * own "already moved" set, and his goals would never make the trip. One file per test
     * method, because two `DataStore`s on one file in one process is an error by design.
     */
    private val flagFile = File(context.filesDir, "test-goals-moved-${next.incrementAndGet()}.preferences_pb")

    private val testStore = PreferenceDataStoreFactory.create { flagFile }

    @Before fun clean() = FakeInboxProvider.reset()

    @After fun removeTheFlag() {
        flagFile.delete()
    }

    @Test fun itMovesEveryLocalGoalThroughTheProviderOnce() = runBlocking {
        val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
        val provider = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(1, moveGoalsOnce(context, local, provider, flag = testStore))
        assertEquals("Běh", FakeInboxProvider.writes.single().values?.getAsString("title"))
    }

    @Test fun itNeverRunsTwice() = runBlocking {
        val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
        val provider = ProviderInbox(context, FakeInboxProvider.AUTHORITY)
        moveGoalsOnce(context, local, provider, flag = testStore)

        assertEquals(0, moveGoalsOnce(context, local, provider, flag = testStore))
    }

    /** No provider, no move, and no flag — so it tries again next time he starts the app. */
    @Test fun withNoTaskAppItMovesNothingAndStaysUnflagged() = runBlocking {
        val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
        val absent = ProviderInbox(context, "cz.olda.nothing.provider")

        assertEquals(0, moveGoalsOnce(context, local, absent, flag = testStore))
        assertEquals(
            1,
            moveGoalsOnce(
                context,
                local,
                ProviderInbox(context, FakeInboxProvider.AUTHORITY),
                flag = testStore,
            ),
        )
    }

    /** The kept copy is a safety copy. Nothing here deletes it. */
    @Test fun itLeavesTheLocalGoalsWhereTheyAre() = runBlocking {
        val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
        moveGoalsOnce(
            context,
            local,
            ProviderInbox(context, FakeInboxProvider.AUTHORITY),
            flag = testStore,
        )

        assertEquals(1, local.goals.first().size)
    }

    /** A provider that has not shipped goals yet is not the moment to move them. */
    @Test fun itWaitsForAProviderThatKnowsGoals() = runBlocking {
        FakeInboxProvider.version = 0
        val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))

        assertEquals(
            0,
            moveGoalsOnce(
                context,
                local,
                ProviderInbox(context, FakeInboxProvider.AUTHORITY),
                flag = testStore,
            ),
        )
    }

    private companion object {
        val next = AtomicInteger()
    }
}
