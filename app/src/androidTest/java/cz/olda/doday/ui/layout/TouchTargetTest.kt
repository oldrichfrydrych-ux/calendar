package cz.olda.doday.ui.layout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density

import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.agenda.GhostRow
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.day.GhostCapsule
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.plan.PlanScreen
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Nothing a finger is meant to hit is smaller than a finger.
 *
 * Forty-eight dp is Android's own minimum and it is not a style question: Plán's arrows were 40,
 * the ghosts' accept and dismiss 24, and those are the taps that miss when the phone is in one
 * hand. The rule is that only the *reserved* box grows — what is drawn stays the size it was
 * drawn, because the spec's anti-goal is a target that changes the look to buy its room.
 */
@RunWith(AndroidJUnit4::class)
class TouchTargetTest {

    @get:Rule
    val rule = createComposeRule()

    private val day: LocalDate = LocalDate.of(2026, 12, 1)
    private val ghost = Ghost("g1", "Gym", LocalDateTime.of(day, LocalTime.of(18, 0)), 90)

    private fun boundsOf(tag: String) =
        rule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /** Half a dp of slack: 48 dp of layout comes back as 47.999985 once it has been pixels. */
    private fun assertThumbWide(tag: String) {
        val b = boundsOf(tag)
        val least = 48.dp - 0.5.dp
        assertTrue(
            "$tag is " + (b.right - b.left) + " by " + (b.bottom - b.top),
            b.right - b.left >= least && b.bottom - b.top >= least,
        )
    }

    /** The helper itself: a 24 dp circle that answers a finger across 48. */
    @Test fun aSmallControlKeepsItsPaintAndGainsItsRoom() {
        rule.setContent {
            DoDayTheme {
                Box(
                    modifier = Modifier
                        .testTag("reserved")
                        .touchTarget()
                        .clickable {},
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    Box(modifier = Modifier.testTag("drawn").size(24.dp))
                }
            }
        }

        assertThumbWide("reserved")
        val drawn = boundsOf("drawn")
        assertTrue(
            "the paint grew to " + (drawn.right - drawn.left),
            (drawn.right - drawn.left - 24.dp).value.let { it > -1f && it < 1f },
        )
    }

    /** And a phone set to smaller text does not shrink it. Review Focus 5. */
    @Test fun aSmallerFontDoesNotShrinkIt() {
        rule.setContent {
            DoDayTheme {
                val real = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(real.density, 0.85f)) {
                    Box(modifier = Modifier.testTag("reserved").touchTarget().clickable {})
                }
            }
        }

        assertThumbWide("reserved")
    }

    @Test fun plansArrowsAreThumbWide() {
        rule.setContent {
            DoDayTheme {
                PlanScreen(
                    day = day,
                    instances = emptyList(),
                    choices = CalendarChoices.none,
                    goals = emptyList(),
                    items = listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)),
                    now = LocalDateTime.of(day.minusDays(1), LocalTime.NOON),
                    window = FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0)),
                    onDayChange = {},
                )
            }
        }

        assertThumbWide("plan-back")
        assertThumbWide("plan-forward")
    }

    @Test fun aGhostsAnswersAreThumbWideInAgenda() {
        rule.setContent { DoDayTheme { GhostRow(ghost = ghost, onAccept = {}, onDismiss = {}) } }

        assertThumbWide("agenda-ghost-accept-g1")
        assertThumbWide("agenda-ghost-dismiss-g1")
    }

    /**
     * And in Den, where they sit inside a capsule as tall as the thing is long.
     *
     * Ninety minutes on Den's grid is 96 dp, which has the room. A ghost shorter than that is
     * held to its own capsule rather than growing out of it — the capsule is the thing that says
     * when, and a button hanging past it would point at the wrong hour.
     */
    @Test fun aGhostsAnswersAreThumbWideInDen() {
        rule.setContent {
            DoDayTheme {
                Box(modifier = Modifier.size(300.dp, 96.dp)) {
                    GhostCapsule(ghost = ghost, onAccept = {}, onDismiss = {})
                }
            }
        }

        assertThumbWide("ghost-accept-g1")
        assertThumbWide("ghost-dismiss-g1")
    }

}
