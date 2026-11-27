package cz.olda.doday.ui.format

import org.junit.Test
import kotlin.test.assertEquals

/**
 * Which of the three Czech forms a count takes: one day, two to four days, five or more.
 *
 * Done here rather than with a `<plurals>` resource because Android picks the plural form from
 * the *device's* locale rules, and Olda's phone is set to en-CZ — English language, Czech
 * region. English has two forms, so a Czech plurals block on his phone would answer "2 volných
 * dnů" for two. The language is pinned in this app, so the rule has to be too.
 */
class CzechCountTest {

    @Test fun oneIsSingular() {
        assertEquals(CzechCount.ONE, czechCount(1))
    }

    @Test fun twoToFourAreFew() {
        assertEquals(CzechCount.FEW, czechCount(2))
        assertEquals(CzechCount.FEW, czechCount(3))
        assertEquals(CzechCount.FEW, czechCount(4))
    }

    /** Nothing and five upwards both take the genitive plural: "0 dnů", "5 dnů", "31 dnů". */
    @Test fun noneAndFiveUpwardsAreMany() {
        assertEquals(CzechCount.MANY, czechCount(0))
        assertEquals(CzechCount.MANY, czechCount(5))
        assertEquals(CzechCount.MANY, czechCount(21))
        assertEquals(CzechCount.MANY, czechCount(31))
    }
}
