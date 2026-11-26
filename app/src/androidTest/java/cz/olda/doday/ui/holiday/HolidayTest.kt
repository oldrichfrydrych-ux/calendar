package cz.olda.doday.ui.holiday

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.agenda.AgendaScreen
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * A Czech holiday says its name in the day header.
 *
 * Phase 1 hid Google's four holiday calendars and put nothing in their place, so the days went
 * unmarked. The names come from Do-day's own source, which is what Olda asked for.
 */
@RunWith(AndroidJUnit4::class)
class HolidayTest {

    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.now()
    private val holiday = today.plusDays(2)
    private val name = "Den boje za svobodu a demokracii"

    @Test fun aHolidayNamesItselfInTheDayHeader() {
        rule.setContent {
            DoDayTheme {
                AgendaScreen(
                    store = CalendarStore(FakeEventSource(emptyList(), emptyList())),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    onOpenEvent = { _, _ -> },
                    today = today,
                    holidays = mapOf(holiday to name),
                )
            }
        }

        rule.onNodeWithText(name, substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test fun anOrdinaryDayNamesNothing() {
        rule.setContent {
            DoDayTheme {
                AgendaScreen(
                    store = CalendarStore(FakeEventSource(emptyList(), emptyList())),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    onOpenEvent = { _, _ -> },
                    today = today,
                    holidays = emptyMap(),
                )
            }
        }

        rule.onNodeWithText(name, substring = true).assertDoesNotExist()
    }
}
