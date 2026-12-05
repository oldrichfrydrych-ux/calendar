package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The week's free time as bars, and what each bar says it is.
 *
 * The bars alone could not be read: a day with an hour left and a day already behind him drew
 * the same short stub, and the mockup's own answer — the hours written over each bar — was not
 * built. A day that is over says nothing at all instead of "0 h", because "how much is left"
 * is not a question about yesterday; it is dimmed, the way a spent cell in Měsíc is.
 */
@RunWith(AndroidJUnit4::class)
class FreeBarsTest {

    @get:Rule
    val rule = createComposeRule()

    private val monday = LocalDate.of(2026, 11, 30)
    private val week = (0L until 7L).map { monday.plusDays(it) }
    private val wednesday = monday.plusDays(2)

    private fun bars(today: LocalDate, minutesOf: (LocalDate) -> Int) = rule.setContent {
        DoDayTheme {
            FreeBars(days = week, minutesOf = minutesOf, today = today)
        }
    }

    @Test fun eachBarSaysHowManyHoursAreFree() {
        bars(today = wednesday) { day ->
            when (day) {
                wednesday -> 90
                wednesday.plusDays(1) -> 240
                else -> 120
            }
        }

        rule.onNodeWithTag("bar-label-$wednesday", useUnmergedTree = true)
            .assertTextContains("1,5 h")
        rule.onNodeWithTag("bar-label-${wednesday.plusDays(1)}", useUnmergedTree = true)
            .assertTextContains("4 h")
    }

    /** Under an hour it counts minutes: "0,8 h" is not something anyone reads off a screen. */
    @Test fun lessThanAnHourIsCountedInMinutes() {
        bars(today = wednesday) { day -> if (day == wednesday) 45 else 120 }

        rule.onNodeWithTag("bar-label-$wednesday", useUnmergedTree = true)
            .assertTextContains("45 min")
    }

    /** A day ahead with nothing left says so. It is not the same as a day that is over. */
    @Test fun aFullyBookedDayAheadSaysNoHours() {
        bars(today = wednesday) { day -> if (day == wednesday.plusDays(1)) 0 else 120 }

        rule.onNodeWithTag("bar-label-${wednesday.plusDays(1)}", useUnmergedTree = true)
            .assertTextContains("0 h")
    }

    @Test fun aDayThatIsOverSaysNothingAndIsDimmed() {
        bars(today = wednesday) { 120 }

        rule.onNodeWithTag("bar-label-$monday", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("spent-bar-$monday", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("spent-bar-$wednesday", useUnmergedTree = true).assertDoesNotExist()
        // The bar itself stays, so the week still reads as seven days.
        rule.onNodeWithTag("bar-$monday").assertExists()
    }
}
