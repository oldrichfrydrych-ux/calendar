package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * What Do-day sends the task app when Olda captures, deletes or changes something.
 *
 * Every write crosses a real `ContentResolver` into [FakeInboxProvider], which keeps what it was
 * asked to do: the URI, the values and which call it was.
 */
@RunWith(AndroidJUnit4::class)
class ProviderInboxWriteTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

    @Before fun clean() = FakeInboxProvider.reset()

    @Test fun capturingAnItemInsertsItsTitleLengthAndWish() = runBlocking {
        inbox.add(InboxItem("ignored", "Lékárna", 30, LocalDate.ofEpochDay(20_000).atTime(9, 0)))

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.items(FakeInboxProvider.AUTHORITY), write.uri)
        assertEquals("Lékárna", write.values?.getAsString("title"))
        assertEquals(30, write.values?.getAsInteger("duration_minutes"))
        assertEquals(20_000L, write.values?.getAsLong("wished_for_date"))
        assertEquals(9 * 60, write.values?.getAsInteger("wished_for_minute"))
    }

    /** The id is the provider's to give: Do-day never sends one on insert. */
    @Test fun anInsertSendsNoId() = runBlocking {
        inbox.add(InboxItem("7", "Zubař", 0))

        assertFalse(FakeInboxProvider.writes.single().values!!.containsKey("_id"))
    }

    @Test fun deletingAnItemAddressesItById() = runBlocking {
        inbox.remove("4")

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.item(FakeInboxProvider.AUTHORITY, 4), write.uri)
        assertEquals("delete", write.method)
    }

    /** Review Focus 4: his delete and the task app's sync race, and nobody is told off. */
    @Test fun deletingARowThatIsAlreadyGoneIsQuiet() = runBlocking {
        FakeInboxProvider.deletedRows = 0

        inbox.remove("4")
    }

    @Test fun aNewGoalCarriesItsPeriodByName() = runBlocking {
        inbox.addGoal(Goal("ignored", "Běh", 45, 2, GoalPeriod.WEEK))

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.goals(FakeInboxProvider.AUTHORITY), write.uri)
        assertEquals("WEEK", write.values?.getAsString("period"))
        assertEquals(45, write.values?.getAsInteger("length_minutes"))
        assertEquals(2, write.values?.getAsInteger("times_per_period"))
    }

    @Test fun changingAGoalUpdatesTheRowWithItsId() = runBlocking {
        inbox.updateGoal(Goal("9", "Běh", 60, 3, GoalPeriod.MONTH))

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.goal(FakeInboxProvider.AUTHORITY, 9), write.uri)
        assertEquals("update", write.method)
        assertEquals(60, write.values?.getAsInteger("length_minutes"))
    }

    @Test fun removingAGoalDeletesTheRowWithItsId() = runBlocking {
        inbox.removeGoal("9")

        assertEquals(
            InboxContract.goal(FakeInboxProvider.AUTHORITY, 9),
            FakeInboxProvider.writes.single().uri,
        )
    }

    /** A goal the task app never had: its id is not a number, so there is nothing to address. */
    @Test fun anIdThatIsNotANumberWritesNothing() = runBlocking {
        inbox.removeGoal("local-3")

        assertEquals(emptyList<FakeInboxProvider.Write>(), FakeInboxProvider.writes)
    }

    /**
     * No task app on the phone — which is this phone, until the other half ships.
     *
     * `insert` and `delete` do not answer null the way `query` does: with nothing behind the
     * authority they throw, and a throw out of here reaches the coroutine a screen launched and
     * takes the whole app down. Typing a goal must not be able to do that.
     */
    @Test fun withNoTaskAppEveryWriteIsAQuietNoOp() = runBlocking {
        val absent = ProviderInbox(context, "cz.olda.nothing.provider")

        absent.add(InboxItem("x", "Lékárna", 30))
        absent.remove("4")
        absent.addGoal(Goal("x", "Běh", 45, 2, GoalPeriod.WEEK))
        absent.updateGoal(Goal("9", "Běh", 60, 3, GoalPeriod.MONTH))
        absent.removeGoal("9")

        assertEquals(emptyList<FakeInboxProvider.Write>(), FakeInboxProvider.writes)
    }

    /** Both apps there, signed with different keys: refused, and still not a crash. */
    @Test fun aRefusedWriteIsAQuietNoOpToo() = runBlocking {
        FakeInboxProvider.throwSecurity = true

        inbox.add(InboxItem("x", "Lékárna", 30))
        inbox.addGoal(Goal("x", "Běh", 45, 2, GoalPeriod.WEEK))
        inbox.updateGoal(Goal("9", "Běh", 60, 3, GoalPeriod.MONTH))
        inbox.removeGoal("9")

        assertEquals(emptyList<FakeInboxProvider.Write>(), FakeInboxProvider.writes)
    }

    /**
     * Cíle counts goals, so every goal written has to reach the home screen.
     *
     * `LocalInbox` poked the widgets after each of these three and the switch to the provider
     * dropped it, which left the card counting a goal he had already deleted until the next
     * half-hourly tick.
     */
    @Test fun writingAGoalPokesTheWidgets() = runBlocking {
        var pokes = 0
        val poking = ProviderInbox(context, FakeInboxProvider.AUTHORITY) { pokes++ }

        poking.addGoal(Goal("x", "Běh", 45, 2, GoalPeriod.WEEK))
        poking.updateGoal(Goal("9", "Běh", 60, 3, GoalPeriod.MONTH))
        poking.removeGoal("9")

        assertEquals(3, pokes)
    }

    /** A captured line is not a goal: Cíle does not count it, so nothing has to redraw. */
    @Test fun capturingALineDoesNot() = runBlocking {
        var pokes = 0
        val poking = ProviderInbox(context, FakeInboxProvider.AUTHORITY) { pokes++ }

        poking.add(InboxItem("x", "Lékárna", 30))

        assertEquals(0, pokes)
    }
}
