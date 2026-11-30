package cz.olda.doday.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which way one tab gives way to the next.
 *
 * Tabs sit in a row, so a tab change is a sideways move: the bar's pill slides and the content
 * goes the same way. Anything that is not a tab change — opening an event, coming back from it —
 * is not sideways and says so by answering null.
 */
class TabStepTest {

    @Test fun aTabFurtherRightComesInFromTheRight() {
        assertEquals(1, tabStep(Destination.AGENDA.route, Destination.CALENDAR.route))
        assertEquals(1, tabStep(Destination.AGENDA.route, Destination.INBOX.route))
    }

    @Test fun aTabFurtherLeftComesInFromTheLeft() {
        assertEquals(-1, tabStep(Destination.INBOX.route, Destination.AGENDA.route))
        assertEquals(-1, tabStep(Destination.PLAN.route, Destination.CALENDAR.route))
    }

    @Test fun openingAnEventIsNotASidewaysMove() {
        assertNull(tabStep(Destination.AGENDA.route, "event/1/2/3"))
        assertNull(tabStep("event/1/2/3", Destination.AGENDA.route))
    }

    /** A re-tap of the tab you are on changes nothing, so nothing should slide. */
    @Test fun theTabYouAreOnDoesNotMove() {
        assertNull(tabStep(Destination.PLAN.route, Destination.PLAN.route))
    }

    @Test fun anUnknownRouteIsNotATab() {
        assertNull(tabStep(null, Destination.AGENDA.route))
        assertNull(tabStep(Destination.AGENDA.route, null))
    }
}
