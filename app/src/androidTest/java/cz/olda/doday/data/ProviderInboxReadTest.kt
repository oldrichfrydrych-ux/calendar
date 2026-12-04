package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * What Do-day makes of the rows the task app's provider hands it.
 *
 * Every read goes through a real `ContentResolver` into [FakeInboxProvider], which ships in the
 * test APK and plays the task app's side of the contract — so what is tested here is the whole
 * crossing, cursor and all, not a mapping function called directly.
 */
@RunWith(AndroidJUnit4::class)
class ProviderInboxReadTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

    @Before fun clean() = FakeInboxProvider.reset()

    @Test fun itReadsAnItemWithTheWishHisLineMentioned() = runBlocking {
        FakeInboxProvider.itemRows = listOf(arrayOf(4L, "Lékárna", 30, 20_000L, 9 * 60, 1L))

        val item = inbox.items.first().single()

        assertEquals("4", item.id)
        assertEquals("Lékárna", item.title)
        assertEquals(30, item.lengthMinutes)
        assertEquals(LocalDate.ofEpochDay(20_000).atTime(9, 0), item.wishedFor)
    }

    /** Review Focus 5: a null length arrives as 0, never as a null the drag divides by. */
    @Test fun anItemWithNoLengthReadsZeroAndNoWish() = runBlocking {
        FakeInboxProvider.itemRows = listOf(arrayOf(4L, "Zubař", null, null, null, 1L))

        val item = inbox.items.first().single()

        assertEquals(0, item.lengthMinutes)
        assertNull(item.wishedFor)
    }

    @Test fun itReadsAGoalWithItsPeriod() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf(9L, "Běh", 45, 2, "WEEK", 1L))

        val goal = inbox.goals.first().single()

        assertEquals("9", goal.id)
        assertEquals("Běh", goal.title)
        assertEquals(45, goal.lengthMinutes)
        assertEquals(2, goal.timesPerPeriod)
        assertEquals(GoalPeriod.WEEK, goal.period)
    }

    /** Review Focus 1: a period from a newer task app costs that row, not the Inbox. */
    @Test fun aPeriodItDoesNotKnowSkipsThatGoalAndKeepsTheRest() = runBlocking {
        FakeInboxProvider.goalRows = listOf(
            arrayOf(9L, "Běh", 45, 2, "QUARTER", 1L),
            arrayOf(10L, "Kino", 90, 1, "MONTH", 1L),
        )

        assertEquals(listOf("Kino"), inbox.goals.first().map { it.title })
    }

    /** Review Focus 2: everything contains the empty string, so a blank title counts every event. */
    @Test fun aGoalWithABlankTitleIsNotRead() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf(9L, "   ", 45, 2, "WEEK", 1L))

        assertEquals(emptyList<Goal>(), inbox.goals.first())
    }
}
