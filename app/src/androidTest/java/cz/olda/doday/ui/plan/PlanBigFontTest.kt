package cz.olda.doday.ui.plan

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Plán with the phone's text size turned up.
 *
 * His own choice on 29 November, when the alternative was making Plán scroll: above 140 % the
 * text on this screen stops growing with the setting, because this screen's promise is that the
 * day he can see is the day he can plan into — and hours that have grown past each other are not
 * a day he can read. The screen is rendered on its own rather than through the shell, so the day
 * and the window are fixed and the clock cannot take part.
 */
@RunWith(AndroidJUnit4::class)
class PlanBigFontTest {

    @get:Rule
    val rule = createComposeRule()

    private val day: LocalDate = LocalDate.of(2026, 12, 1)
    private val window = FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0))

    /** One `setContent`, with the font size as state so a test can turn it up and look again. */
    private fun screen(fontScale: Float, height: Dp = Dp.Unspecified): (Float) -> Unit {
        var scale by mutableStateOf(fontScale)
        rule.setContent {
            DoDayTheme {
                val real = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(real.density, scale),
                ) {
                    PlanScreen(
                        modifier = if (height == Dp.Unspecified) Modifier else Modifier.height(height),
                        day = day,
                        instances = emptyList(),
                        choices = CalendarChoices.none,
                        goals = emptyList(),
                        items = listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)),
                        now = LocalDateTime.of(day.minusDays(1), LocalTime.NOON),
                        window = window,
                        onDayChange = {},
                    )
                }
            }
        }
        rule.waitForIdle()
        return { wanted ->
            scale = wanted
            rule.waitForIdle()
        }
    }

    @Test fun theLastHourIsStillOnScreenAtDoubleTheFontSize() {
        screen(fontScale = 2f)

        rule.onNodeWithTag("plan-hour-6", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("plan-hour-21", useUnmergedTree = true).assertIsDisplayed()
    }

    /** Drawn is not the same as reachable: the grid has to contain the hours it drew. */
    @Test fun theWholeWindowIsStillDroppableAtDoubleTheFontSize() {
        screen(fontScale = 2f)

        val grid = rule.onNodeWithTag("plan-timeline").getUnclippedBoundsInRoot()
        val gap = rule.onNodeWithTag("plan-gap-360").getUnclippedBoundsInRoot()
        assertTrue(
            "the free stretch ends at " + gap.bottom + " and the grid at " + grid.bottom,
            gap.bottom <= grid.bottom + 1.dp,
        )
    }

    /**
     * The one thing the font can really break here.
     *
     * An hour is as tall as the space divided by the window, which no font size changes. The
     * labels inside it do grow — and a 13 sp number at twice the size is taller than the hour it
     * names, so six o'clock and seven o'clock end up written over each other.
     */
    @Test fun theHoursDoNotGrowOverEachOtherAtDoubleTheFontSize() {
        screen(fontScale = 2f)

        val six = label(6)
        val hour = label(7).top - six.top
        assertTrue(
            "an hour is " + hour + " and its label " + (six.bottom - six.top),
            six.bottom - six.top <= hour,
        )
    }

    /**
     * And the case that really bites: the biggest font on the biggest display size.
     *
     * The largest display size leaves a phone this shape about 390 dp for the timeline, which is
     * 24 dp an hour across his sixteen — less than a 13 sp number is tall at twice the size. Both
     * settings live two taps apart in Android's display settings, and someone who turns one up
     * usually turns up the other.
     */
    @Test fun theHoursSurviveTheBiggestFontOnTheSmallestScreen() {
        screen(fontScale = 2f, height = 390.dp)

        val six = label(6)
        val hour = label(7).top - six.top
        assertTrue(
            "an hour is " + hour + " and its label " + (six.bottom - six.top),
            six.bottom - six.top <= hour,
        )
    }

    /**
     * A phone set to smaller text gets smaller words and the same hours.
     *
     * The hours are the space divided by the window, which no text size touches. The labels are
     * his setting, capped — and a cap that grew a small setting back up to 1 would make this the
     * one screen in Do-day that ignored it.
     */
    @Test fun aSmallerFontKeepsTheHoursAndShrinksTheWords() {
        val turnTo = screen(fontScale = 1f)
        val normal = hourHeight()
        val normalLabel = label(6).let { it.bottom - it.top }

        turnTo(0.85f)

        assertTrue(
            "normal font gave " + normal + " and a small one " + hourHeight(),
            (normal - hourHeight()).value.let { it > -1f && it < 1f },
        )
        val smallLabel = label(6).let { it.bottom - it.top }
        assertTrue(
            "the label was " + normalLabel + " and is " + smallLabel,
            smallLabel < normalLabel,
        )
    }

    private fun label(hour: Int) =
        rule.onNodeWithTag("plan-hour-$hour", useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun hourHeight(): Dp = label(7).top - label(6).top
}
