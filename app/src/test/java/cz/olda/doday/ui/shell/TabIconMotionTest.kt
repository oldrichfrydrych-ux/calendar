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
