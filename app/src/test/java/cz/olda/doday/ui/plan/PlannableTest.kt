package cz.olda.doday.ui.plan

import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.InboxItem
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What is waiting for a time, in the order Plán should offer it.
 *
 * Both kinds in one strip, as the mockup draws them: a goal that is behind carries its count, a
 * *Někdy* item carries only its length. Olda's own words for the Inbox are "a store of things I
 * want to do but don't know when", and the store does not sort itself into two piles in his
 * head, so it does not here either.
 */
class PlannableTest {

    private val gym = Goal("g", "Gym", 90, 2, GoalPeriod.WEEK)
    private val beh = Goal("b", "Běh", 45, 4, GoalPeriod.WEEK)
    private val zubar = InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)

    @Test fun aGoalThatIsBehindIsWaiting() {
        val rows = plannables(listOf(gym), { 1 }, emptyList())

        assertEquals(1, rows.size)
        assertEquals("g", rows.single().id)
        assertEquals("Gym", rows.single().title)
        assertEquals(90, rows.single().lengthMinutes)
        assertEquals(1, rows.single().done)
        assertEquals(2, rows.single().target)
    }

    @Test fun aGoalAtItsTargetIsNotWaiting() {
        assertTrue(plannables(listOf(gym), { 2 }, emptyList()).isEmpty())
    }

    @Test fun anItemIsWaitingWithNoCount() {
        val row = plannables(emptyList(), { 0 }, listOf(zubar)).single()

        assertEquals("a", row.id)
        assertEquals(60, row.lengthMinutes)
        assertNull(row.target)
        assertNull(row.done)
    }

    /**
     * An item whose length nobody stated is placed as an hour.
     *
     * Plán has to give a row a height and a gap to fit, so this is where the hour that used to
     * be baked into the capture lives now — once, in the one place that needs a number, instead
     * of on the Inbox row where it read as a fact Olda had typed.
     */
    @Test fun anItemWithNoLengthStatedIsPlannedAsAnHour() {
        val kolo = InboxItem(id = "k", title = "Koupit kolo", lengthMinutes = 0)

        val row = plannables(emptyList(), { 0 }, listOf(kolo)).single()

        assertEquals(60, row.lengthMinutes)
    }

    @Test fun goalsComeBeforeItems() {
        val rows = plannables(listOf(gym), { 1 }, listOf(zubar))

        assertEquals(listOf("g", "a"), rows.map { it.id })
    }

    /** One slot saves a goal missing one; it does nothing for a goal missing three. */
    @Test fun theGoalWithLeastRoomToCatchUpComesFirst() {
        val rows = plannables(listOf(beh, gym), { 1 }, emptyList())

        assertEquals(listOf("g", "b"), rows.map { it.id })
    }

    @Test fun theLongerGoalComesFirstAmongEquals() {
        val short = Goal("s", "Protažení", 15, 2, GoalPeriod.WEEK)

        val rows = plannables(listOf(short, gym), { 1 }, emptyList())

        assertEquals(listOf("g", "s"), rows.map { it.id })
    }

    /** It would match every event in his calendar, so it is never counted and never planned. */
    @Test fun aGoalWithABlankTitleIsNotWaiting() {
        val nameless = Goal("n", "  ", 60, 2, GoalPeriod.WEEK)

        assertTrue(plannables(listOf(nameless), { 0 }, emptyList()).isEmpty())
    }
}
