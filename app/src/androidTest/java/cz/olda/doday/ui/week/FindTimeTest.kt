package cz.olda.doday.ui.week

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.inbox.Offer
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * "Najdi čas tento týden" — the bottom half of Týden, which the mockup has had all along.
 *
 * The screen above it says where the week is busy; this says what to do about it. Each row is
 * one goal that is behind, with the time Do-day would give it and, when the week has one, a
 * second day to fall back on — because a lone offer is a yes-or-no and a week is not.
 */
@RunWith(AndroidJUnit4::class)
class FindTimeTest {

    @get:Rule
    val rule = createComposeRule()

    private val gym = Goal("g", "Gym", 90, 2, GoalPeriod.WEEK)
    private val run = Goal("r", "Běh", 45, 3, GoalPeriod.WEEK)

    /** Thursday 3 December 2026, and Sunday the 6th. */
    private val thursday = LocalDateTime.of(LocalDate.of(2026, 12, 3), LocalTime.of(17, 0))
    private val sunday = LocalDateTime.of(LocalDate.of(2026, 12, 6), LocalTime.of(10, 0))

    private var offered: Pair<String, LocalDateTime>? = null

    private fun section(offers: List<Offer>) = rule.setContent {
        DoDayTheme {
            FindTime(
                offers = offers,
                onAccept = { offer, at -> offered = offer.goal.id to at },
            )
        }
    }

    @Test fun aGoalBehindGetsARowWithItsFirstTime() {
        section(listOf(Offer(gym, done = 1, at = thursday, orElse = null)))

        rule.onNodeWithTag("find-time").assertIsDisplayed()
        rule.onNodeWithTag("find-time-g").assertIsDisplayed()
        rule.onNodeWithTag("find-time-at-g")
            .assertTextContains("čt 3. 17:00")
    }

    /** The ring, the word and the count say the same thing the Inbox's row says. */
    @Test fun aRowSaysHowTheGoalIsGoing() {
        section(listOf(Offer(gym, done = 1, at = thursday, orElse = null)))

        rule.onNodeWithTag("find-time-count-g", useUnmergedTree = true)
            .assertTextContains("1 ze 2 tento týden")
    }

    @Test fun aSecondTimeDrawsASecondChip() {
        section(listOf(Offer(gym, done = 1, at = thursday, orElse = sunday)))

        rule.onNodeWithTag("find-time-else-g")
            .assertTextContains("ne 6. 10:00")
    }

    /** Nowhere else to go draws no chip at all, not an empty one. */
    @Test fun noSecondTimeDrawsNoSecondChip() {
        section(listOf(Offer(gym, done = 1, at = thursday, orElse = null)))

        rule.onNodeWithTag("find-time-else-g").assertDoesNotExist()
    }

    /**
     * Nothing behind is nothing to find, and a heading over an empty space says less than the
     * space does. The whole section goes.
     */
    @Test fun nothingBehindDrawsNoHeading() {
        section(emptyList())

        rule.onNodeWithTag("find-time").assertDoesNotExist()
    }

    @Test fun tappingATimeOffersIt() {
        section(listOf(Offer(gym, done = 1, at = thursday, orElse = sunday)))

        rule.onNodeWithTag("find-time-at-g").performClick()

        assertEquals("g" to thursday, offered)
    }

    @Test fun tappingTheSecondTimeOffersThatOne() {
        section(listOf(Offer(gym, done = 1, at = thursday, orElse = sunday)))

        rule.onNodeWithTag("find-time-else-g").performClick()

        assertEquals("g" to sunday, offered)
    }

    @Test fun everyGoalBehindGetsItsOwnRow() {
        section(
            listOf(
                Offer(gym, done = 1, at = thursday, orElse = null),
                Offer(run, done = 0, at = sunday, orElse = null),
            ),
        )

        rule.onNodeWithTag("find-time-g").assertIsDisplayed()
        rule.onNodeWithTag("find-time-r").assertIsDisplayed()
    }
}
