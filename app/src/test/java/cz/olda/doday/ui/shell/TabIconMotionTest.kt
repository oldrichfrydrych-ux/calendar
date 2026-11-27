package cz.olda.doday.ui.shell

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What each tab's icon does on the way back to rest.
 *
 * Here rather than in the composable for the reason `BarGeometry` is: this is arithmetic that
 * can be wrong without looking wrong. An icon that settles a degree off true, or one that never
 * quite returns to its own size, reads as a rendering quirk on a 22 dp glyph rather than as a
 * bug — and it is on screen dozens of times a day.
 *
 * Progress runs 0 at the start of the movement to 1 at rest, and a Playful spring carries it
 * past 1 before it settles, which is where the character of each one comes from.
 */
class TabIconMotionTest {

    /** Whatever the movement was, it has to end as the icon the designer drew. */
    @Test fun atRestEveryFlourishIsTheIdentity() {
        for (kind in TabFlourish.entries) {
            assertEquals(IconTransform(), flourishAt(kind, 1f), "$kind does not come back to rest")
        }
    }

    /**
     * The anti-goal, as a test: four icons doing the same shrug would be no reason to prefer
     * this to a plain scale pop.
     */
    @Test fun eachIconMovesDifferently() {
        val starts = TabFlourish.entries.map { flourishAt(it, 0f) }

        for (i in starts.indices) {
            for (j in i + 1 until starts.size) {
                assertTrue(
                    starts[i] != starts[j],
                    "${TabFlourish.entries[i]} and ${TabFlourish.entries[j]} start alike",
                )
            }
        }
    }

    @Test fun thePageTurnStartsTiltedAndSquashed() {
        val start = flourishAt(TabFlourish.PAGE_TURN, 0f)

        assertEquals(-14f, start.rotationX)
        assertEquals(0.88f, start.scaleY)
    }

    @Test fun theGridStartsSmallAndCrooked() {
        val start = flourishAt(TabFlourish.SETTLE, 0f)

        assertEquals(-8f, start.rotationZ)
        assertEquals(0.9f, start.scaleX)
        assertEquals(0.9f, start.scaleY)
    }

    @Test fun theClockSweepsAFullTurn() {
        assertEquals(-360f, flourishAt(TabFlourish.SWEEP, 0f).rotationZ)
    }

    @Test fun theTrayStartsLifted() {
        assertEquals(-8f, flourishAt(TabFlourish.LIFT, 0f).liftDp)
    }

    /**
     * The chosen icon swells once on the way in and comes back to its own size.
     *
     * The first spelling of this was `1 - abs(1 - progress)`, which is 1 at rest: the chosen
     * icon ended up permanently 12 % bigger than the other three. It reads as emphasis rather
     * than as a fault, which is exactly why it needs pinning here.
     */
    @Test fun thePopSwellsAndComesBack() {
        assertEquals(1f, popAt(progress = 0f, fill = 1f), "it started already swollen")
        assertEquals(1.12f, popAt(progress = 0.5f, fill = 1f))
        assertEquals(1f, popAt(progress = 1f, fill = 1f), "it stayed swollen at rest")
    }

    @Test fun anUnchosenIconNeverPops() {
        assertEquals(1f, popAt(progress = 0.5f, fill = 0f))
    }

    /** Past rest the spring is settling, not arriving: nothing swells a second time. */
    @Test fun theOvershootDoesNotPopAgain() {
        assertEquals(1f, popAt(progress = 1.1f, fill = 1f))
    }

    /**
     * Playful goes past its target once before settling, and that is the point: the tray drops
     * below where it rests, the clock's hand carries on round, the page flicks past flat.
     */
    @Test fun theOvershootCarriesPastRest() {
        val past = 1.1f

        assertTrue(flourishAt(TabFlourish.LIFT, past).liftDp > 0f, "the tray stopped dead")
        assertTrue(flourishAt(TabFlourish.SWEEP, past).rotationZ > 0f, "the hand stopped dead")
        assertTrue(flourishAt(TabFlourish.PAGE_TURN, past).rotationX > 0f, "the page stopped dead")
    }
}
