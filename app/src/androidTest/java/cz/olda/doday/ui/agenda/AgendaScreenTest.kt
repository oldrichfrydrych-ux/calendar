package cz.olda.doday.ui.agenda

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Agenda with known events behind it, rather than whatever is in the phone's calendar today. */
@RunWith(AndroidJUnit4::class)
class AgendaScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.of(2026, 12, 1)
    private val calendarId = 2L

    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private fun event(id: Long, day: LocalDate, hour: Int, title: String) = EventInstance(
        eventId = id,
        calendarId = calendarId,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(day, LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun agenda(
        events: List<EventInstance>,
        shown: CalendarChoices = choices,
        onOpen: (EventInstance) -> Unit = {},
    ) = rule.setContent {
        DoDayTheme {
            AgendaScreen(
                store = CalendarStore(
                    FakeEventSource(
                        events = events,
                        calendars = listOf(
                            DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true),
                        ),
                    ),
                ),
                choices = shown,
                onOpenEvent = onOpen,
                today = today,
            )
        }
    }

    @Test fun todaysEventIsUnderTodaysHeading() {
        agenda(listOf(event(1, today, 9, "Porada")))

        rule.onNodeWithTag("day-$today").assertIsDisplayed()
        rule.onNodeWithTag("event-1-$today").assertIsDisplayed()
        rule.onNodeWithText("Porada").assertIsDisplayed()
    }

    @Test fun todaysHeadingSaysDnes() {
        agenda(emptyList())

        rule.onNodeWithText(context.getString(R.string.today)).assertIsDisplayed()
    }

    @Test fun aDayWithNothingOnItSaysSo() {
        agenda(emptyList())

        rule.onNodeWithTag("day-$today").assertIsDisplayed()
        rule.onAllNodesWithText(context.getString(R.string.no_events))[0].assertIsDisplayed()
    }

    /** No calendars ticked is a different thing from a quiet day, and has to read differently. */
    @Test fun noCalendarsTickedSaysSoRatherThanLookingEmpty() {
        agenda(listOf(event(1, today, 9, "Porada")), shown = CalendarChoices.none)

        rule.onNodeWithText(context.getString(R.string.no_calendars)).assertIsDisplayed()
        rule.onNodeWithTag("event-1-$today").assertDoesNotExist()
    }

    @Test fun anEventFromAnUntickedCalendarIsNotShown() {
        val other = event(1, today, 9, "Svátek").copy(calendarId = 99)

        agenda(listOf(other))

        rule.onNodeWithTag("event-1-$today").assertDoesNotExist()
    }

    @Test fun tappingAnEventOpensIt() {
        var opened: Long? = null
        agenda(listOf(event(1, today, 9, "Porada")), onOpen = { opened = it.eventId })

        rule.onNodeWithTag("event-1-$today").performClick()

        assertEquals(1L, opened)
    }

    /**
     * Agenda rebuilt after a trip to the event detail has its rows in the first frame.
     *
     * Navigation disposes the screen, so coming back composes it from scratch; if it starts
     * empty, the detail has nothing to shrink back into and the transition stutters before the
     * list pops in. The clock is held still here, so nothing that waits for a frame can run:
     * the only way a row can be on screen is that the store already had the window.
     */
    @Test fun aRebuiltAgendaHasItsRowsStraightAway() {
        val store = CalendarStore(
            FakeEventSource(
                events = listOf(event(1, today, 9, "Porada")),
                calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
            ),
        )
        // The window Agenda asks for, fetched before it is ever shown — as it would have been
        // on the way to the detail.
        runBlocking { store.load(today.minusDays(30), today.plusDays(180), choices) }

        rule.mainClock.autoAdvance = false
        rule.setContent {
            DoDayTheme {
                AgendaScreen(store = store, choices = choices, onOpenEvent = {}, today = today)
            }
        }

        rule.onNodeWithTag("event-1-$today").assertExists()
    }

    @After fun letTheClockRunAgain() {
        rule.mainClock.autoAdvance = true
    }
}
