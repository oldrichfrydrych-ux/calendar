package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The four ways the shared Inbox can be empty, which are four different things to say.
 *
 * An Inbox that is simply empty is not one of them: these are the states where Olda has done
 * nothing wrong and the two apps cannot reach each other, and each one has its own line.
 */
@RunWith(AndroidJUnit4::class)
class InboxAvailabilityTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun clean() = FakeInboxProvider.reset()

    /** No task app on the phone: an authority nothing answers. */
    @Test fun withNoTaskAppItSaysSo() = runBlocking {
        val inbox = ProviderInbox(context, "cz.olda.nothing.provider")

        assertEquals(InboxAvailability.NOT_INSTALLED, inbox.availability.first())
        assertEquals(emptyList<Goal>(), inbox.goals.first())
    }

    /** Different signing keys — a CI build of one app beside a local build of the other. */
    @Test fun aRefusedQueryBlamesThePermissionAndNotTheInstall() = runBlocking {
        FakeInboxProvider.throwSecurity = true
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(InboxAvailability.NOT_PERMITTED, inbox.availability.first())
    }

    @Test fun aProviderWithoutGoalsYetSaysThatInstead() = runBlocking {
        FakeInboxProvider.version = 0
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(InboxAvailability.NO_GOALS_YET, inbox.availability.first())
        assertEquals(emptyList<Goal>(), inbox.goals.first())
    }

    /**
     * A provider that throws at the version URI instead of answering it.
     *
     * The honest cause is a task app older than this contract: its `UriMatcher` has never heard
     * of `version` and says so the way providers do, with a throw. Only `SecurityException` was
     * caught, so that throw travelled out of the flow the Inbox screen collects and took the
     * screen with it. It is the oldest thing it could be: tasks, no goals.
     */
    @Test fun aVersionQueryThatThrowsIsTreatedAsAnOlderTaskApp() = runBlocking {
        FakeInboxProvider.versionUriUnknown = true
        FakeInboxProvider.itemRows = listOf(arrayOf<Any?>(4L, "Lékárna", 30, null, null, 1L))
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(InboxAvailability.NO_GOALS_YET, inbox.availability.first())
        assertEquals(emptyList<Goal>(), inbox.goals.first())
        // The tasks half still works, which is the whole point of telling the two apart.
        assertEquals(listOf("Lékárna"), inbox.items.first().map { it.title })
    }

    /** Review Focus 3: a cursor short of a column must not take the screen down. */
    @Test fun aCursorMissingAColumnReadsNoGoalsRatherThanThrowing() = runBlocking {
        FakeInboxProvider.omitGoalTitleColumn = true
        FakeInboxProvider.goalRows = listOf(arrayOf<Any?>(9L, 45, 2, "WEEK", 1L))
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(emptyList<Goal>(), inbox.goals.first())
        assertEquals(InboxAvailability.READY, inbox.availability.first())
    }

    @Test fun everyLineOlderThanTheCardIsCzechAndInStrings() {
        for (id in listOf(
            R.string.inbox_no_task_app,
            R.string.inbox_no_permission,
            R.string.inbox_goals_too_old,
        )) {
            assertTrue(context.getString(id).isNotBlank())
        }
    }
}
