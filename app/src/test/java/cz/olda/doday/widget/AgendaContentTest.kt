package cz.olda.doday.widget

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * What Agenda's card has to say, decided without a phone.
 *
 * Every placement question lives here — which day a row belongs to, what order rows come in,
 * where a day header earns its place, when the card is empty — so the device tests are left
 * with the words and the taps and nothing else.
 */
class AgendaContentTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 3)   // a Thursday
    private val now: LocalDateTime = LocalDateTime.of(today, LocalTime.of(14, 0))
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(
        title: String,
        from: LocalDateTime,
        to: LocalDateTime = from.plusHours(1),
        allDay: Boolean = false,
        place: String? = null,
    ) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = title,
        location = place,
        description = null,
        allDay = allDay,
        start = from,
        end = to,
        color = 0,
        recurring = false,
        beginMillis = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(LocalDate.of(2026, 12, day), LocalTime.of(hour, minute))

    private fun data(
        events: List<EventInstance> = emptyList(),
        goals: List<Goal> = emptyList(),
        window: FreeWindow = FreeWindow.Default,
    ) = WidgetData(
        events = events,
        choices = choices,
        goals = goals,
        window = window,
        dark = false,
    )

    private fun titlesOf(content: AgendaContent) =
        content.rows.filterIsInstance<AgendaEventRow>().map { it.title }

    private fun daysOf(content: AgendaContent) = content.rows.filterIsInstance<AgendaDayRow>()

    @Test fun todayListsOnlyWhatHasNotEnded() {
        val content = agendaContent(
            data(listOf(event("ráno", at(3, 9), at(3, 10)), event("večer", at(3, 18), at(3, 19)))),
            now,
        )

        assertEquals(listOf("večer"), titlesOf(content))
    }

    @Test fun todayGetsNoDayHeaderAndEveryLaterDayDoes() {
        val content = agendaContent(
            data(listOf(event("dnes", at(3, 18)), event("zítra", at(4, 10)))),
            now,
        )

        val headers = daysOf(content)
        assertEquals(1, headers.size)
        assertEquals(LocalDate.of(2026, 12, 4), headers.single().date)
        assertTrue("tomorrow should be marked as such", headers.single().tomorrow)
    }

    @Test fun aDayWithNothingOnItGetsNoHeader() {
        val content = agendaContent(
            data(listOf(event("dnes", at(3, 18)), event("v pondělí", at(7, 10)))),
            now,
        )

        val headers = daysOf(content)
        assertEquals(1, headers.size)
        assertEquals(LocalDate.of(2026, 12, 7), headers.single().date)
        assertEquals(false, headers.single().tomorrow)
    }

    @Test fun allDayEventsSitAtTheTopOfTheirDay() {
        val content = agendaContent(
            data(
                listOf(
                    event("schůzka", at(4, 10)),
                    event("dovolená", at(4, 0), at(5, 0), allDay = true),
                ),
            ),
            now,
        )

        val after = content.rows.dropWhile { it !is AgendaDayRow }.drop(1)
        val first = after.first() as AgendaEventRow
        assertEquals("dovolená", first.title)
        assertTrue("the all-day row should say it is one", first.allDay)
    }

    @Test fun anEventCrossingMidnightAppearsOnBothDays() {
        val night = event("noční", at(3, 23), at(4, 1))
        val content = agendaContent(data(listOf(night)), now)

        val headerAt = content.rows.indexOfFirst { it is AgendaDayRow }
        val rows = content.rows.withIndex()
            .filter { (it.value as? AgendaEventRow)?.eventId == night.eventId }
            .map { it.index }
        assertEquals("it should sit under both days", 2, rows.size)
        assertTrue("one before tomorrow's header", rows.first() < headerAt)
        assertTrue("one after it", rows.last() > headerAt)
    }

    @Test fun suggestionsSitInTimeOrderOnTheirDay() {
        val content = agendaContent(
            data(listOf(event("ráno", at(4, 9)), event("večer", at(4, 20)))),
            now,
            ghosts = listOf(Ghost(goalId = "g", title = "Běh", at = at(4, 18), lengthMinutes = 45)),
        )

        val after = content.rows.dropWhile { it !is AgendaDayRow }.drop(1)
        assertEquals("ráno", (after[0] as AgendaEventRow).title)
        assertEquals("Běh", (after[1] as AgendaSuggestionRow).title)
        assertEquals("večer", (after[2] as AgendaEventRow).title)
    }

    @Test fun anEventAtTheSameMinuteAsASuggestionComesFirst() {
        val content = agendaContent(
            data(listOf(event("porada", at(4, 18)))),
            now,
            ghosts = listOf(Ghost(goalId = "g", title = "Běh", at = at(4, 18), lengthMinutes = 45)),
        )

        val event = content.rows.indexOfFirst { it is AgendaEventRow }
        val suggestion = content.rows.indexOfFirst { it is AgendaSuggestionRow }
        assertTrue("the real thing comes before the suggestion", event < suggestion)
    }

    @Test fun theClockPastTheWindowStillListsTomorrow() {
        val late = LocalDateTime.of(today, LocalTime.of(23, 30))
        val content = agendaContent(data(listOf(event("zítra", at(4, 9)))), late)

        assertEquals(0, content.freeHours)
        val first = content.rows.first() as AgendaDayRow
        assertEquals(LocalDate.of(2026, 12, 4), first.date)
        assertTrue(first.tomorrow)
    }

    @Test fun freeHoursAreTheWholeHoursAgendaWouldShow() {
        val events = listOf(event("porada", at(3, 15), at(3, 17)))
        val content = agendaContent(data(events), now)

        assertEquals(freeMinutesOn(today, events, choices, now, FreeWindow.Default) / 60, content.freeHours)
    }

    @Test fun theListStopsAtTheRowCap() {
        val many = (0 until 200).map { i ->
            event("věc $i", at(3 + i % 7, 8 + i % 10, i % 60))
        }
        val content = agendaContent(data(many), now, maxRows = AGENDA_MAX_ROWS)

        assertEquals(AGENDA_MAX_ROWS, content.rows.size)
    }

    /**
     * A cap so tight that only a day header fits still answers "nothing ahead".
     *
     * `emptyLabel` is what the card draws when the list has no rows, so it has to be read off
     * the list the card actually gets — the capped one. Found while building the card: the cut
     * can drop a trailing header and leave the rows empty, and a card with no rows and no line
     * in place of them is a blank card.
     */
    @Test fun aCapThatLeavesOnlyAHeaderStillSaysNothingIsAhead() {
        val content = agendaContent(data(listOf(event("zítra", at(4, 10)))), now, maxRows = 1)

        assertEquals(emptyList<AgendaRow>(), content.rows)
        assertEquals("$NOTHING_AHEAD:2026-12-09", content.emptyLabel)
    }

    @Test fun nothingAheadAtAllNamesTheLastDay() {
        val content = agendaContent(data(), now)

        assertEquals(emptyList<AgendaRow>(), content.rows)
        assertEquals("$NOTHING_AHEAD:2026-12-09", content.emptyLabel)
    }

    @Test fun somethingAheadSaysNothingAboutBeingEmpty() {
        val content = agendaContent(data(listOf(event("zítra", at(4, 10)))), now)

        assertNull(content.emptyLabel)
    }
}
