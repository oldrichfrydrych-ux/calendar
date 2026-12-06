package cz.olda.doday.ui.agenda

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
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
import org.junit.Assert.assertTrue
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

    /** For the tests that are about what the screen says, not about events. */
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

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
        onOpen: (EventInstance, LocalDate) -> Unit = { _, _ -> },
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

    /**
     * The card the mockup has always had, over today and over no other day.
     *
     * A list that reaches a month back would otherwise carry thirty answers to a question
     * about one day.
     */
    @Test fun theSummaryCardSitsUnderTodaysHeadingAndNoOthers() {
        agenda(listOf(event(1, today, 9, "Porada")))

        val header = rule.onNodeWithTag("day-$today").getUnclippedBoundsInRoot()
        val card = rule.onNodeWithTag("summary-card").getUnclippedBoundsInRoot()

        assertTrue(
            "the card is inside today",
            card.top >= header.top && card.bottom <= header.bottom,
        )
        rule.onNodeWithTag("summary-events", useUnmergedTree = true)
            .assertTextContains("1 událost")
        // One card, not one per day: the list reaches a month back.
        rule.onAllNodesWithTag("summary-card").assertCountEquals(1)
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
        agenda(listOf(event(1, today, 9, "Porada")), onOpen = { e, _ -> opened = e.eventId })

        rule.onNodeWithTag("event-1-$today").performClick()

        assertEquals(1L, opened)
    }

    /**
     * Nothing is claimed before anything is known.
     *
     * The choices arrive from DataStore and then from the calendar provider, so for the first
     * frames of every launch there is no answer yet. Treating that as "he has ticked nothing"
     * opened the app by telling him his calendars were off.
     */
    @Test fun itSaysNothingAboutCalendarsBeforeItKnows() {
        rule.setContent {
            DoDayTheme {
                AgendaScreen(store = emptyStore, choices = null, onOpenEvent = { _, _ -> }, today = today)
            }
        }

        rule.onNodeWithText(context.getString(R.string.no_calendars)).assertDoesNotExist()
    }

    @Test fun itSaysSoOnceItKnowsNothingIsTicked() {
        rule.setContent {
            DoDayTheme {
                AgendaScreen(
                    store = emptyStore,
                    choices = CalendarChoices.none,
                    onOpenEvent = { _, _ -> },
                    today = today,
                )
            }
        }

        rule.onNodeWithText(context.getString(R.string.no_calendars)).assertIsDisplayed()
    }

    /**
     * The day a row is drawn under is the day that travels, not the event's first day.
     *
     * A trip has a row under every day it covers, and the day is half of the shared element's
     * key: handing on the first day meant tapping Wednesday's row tried to grow the detail out
     * of Monday's row, which is usually not even on screen.
     */
    @Test fun tappingAMiddleDayOfATripReportsThatDay() {
        var openedOn: LocalDate? = null
        val trip = event(1, today, 9, "Výlet").copy(end = LocalDateTime.of(today.plusDays(2), LocalTime.of(16, 0)))
        agenda(listOf(trip), onOpen = { _, day -> openedOn = day })

        rule.onNodeWithTag("event-1-${today.plusDays(1)}").performScrollTo().performClick()

        assertEquals(today.plusDays(1), openedOn)
    }

    /**
     * Agenda rebuilt after a trip to the event detail has its rows in the first frame.
     *
     * Navigation disposes the screen, so coming back composes it from scratch; if it starts
     * empty, the detail has nothing to shrink back into and the transition stutters before the
     * list pops in.
     *
     * The source here answers once and then never again, so the screen's own request for the
     * window hangs for ever: a row on screen can only have come from what the store already
     * held. Holding the frame clock still would prove the same thing, but a test that pauses
     * the clock takes the clock down with it and the next test in the suite finds no
     * composition at all.
     */
    @Test fun aRecognisedEventShowsItsIcon() {
        agenda(listOf(event(1, today, 9, "Gym")))

        // Unmerged: the icon has no content description of its own, so it folds into the row's
        // semantics — which is what a screen reader should hear, one node saying the whole row.
        rule.onNodeWithTag("icon-SPORT", useUnmergedTree = true).assertExists()
    }

    @Test fun anUnrecognisedEventShowsNoIcon() {
        agenda(listOf(event(1, today, 9, "NW Plan")))

        rule.onNodeWithTag("icon-SPORT", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("icon-MEETING", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun aRebuiltAgendaHasItsRowsStraightAway() {
        val store = CalendarStore(
            FakeEventSource(
                events = listOf(event(1, today, 9, "Porada")),
                calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
                answersAtMost = 1,
            ),
        )
        // The one answer it gives: the window Agenda asks for, fetched before the screen is
        // ever shown — as it would have been on the way to the event detail.
        runBlocking { store.load(today.minusDays(30), today.plusDays(180), choices) }

        rule.setContent {
            DoDayTheme {
                AgendaScreen(store = store, choices = choices, onOpenEvent = { _, _ -> }, today = today)
            }
        }

        rule.onNodeWithTag("event-1-$today").assertExists()
    }
}
