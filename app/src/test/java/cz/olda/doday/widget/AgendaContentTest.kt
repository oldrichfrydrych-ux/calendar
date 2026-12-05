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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    /**
     * A row of a multi-day event knows which of that event's days it is.
     *
     * Without it every day of a Friday-to-Monday trip drew "18:00 · do 09:00" — a start and an
     * end that happen on neither the Saturday nor the Sunday. The row cannot work it out for
     * itself without a clock of its own, and two clocks in one card can disagree, so the two
     * answers are settled here. `firstDay` and `lastDay` are the app's own, including their
     * handling of an end at midnight.
     */
    @Test fun eachRowOfAMultiDayEventKnowsWhichOfItsDaysItIs() {
        // Friday 4 December 18:00 until Monday 7 December 09:00.
        val content = agendaContent(data(listOf(event("výlet", at(4, 18), at(7, 9)))), now)
        val rows = content.rows.filterIsInstance<AgendaEventRow>()

        assertEquals("four days, four rows", 4, rows.size)
        assertEquals(listOf(false, true, true, true), rows.map { it.startsBefore })
        assertEquals(listOf(true, true, true, false), rows.map { it.endsAfter })
    }

    /** An event ending as the day turns ends that day, and does not run into the next one. */
    @Test fun anEventEndingAtMidnightDoesNotRunOnIntoTheNextDay() {
        val content = agendaContent(data(listOf(event("noc", at(4, 22), at(5, 0)))), now)
        val rows = content.rows.filterIsInstance<AgendaEventRow>()

        assertEquals(1, rows.size)
        assertFalse(rows.single().endsAfter)
        assertFalse(rows.single().startsBefore)
    }

    /**
     * The line for an empty card is ready even when this card is not empty.
     *
     * The card's header and its rows are drawn by two different readers — the provider and the
     * launcher's own call into the rows service — and only the second one decides whether the
     * list has anything in it. When the provider found rows and the service's read timed out,
     * the list was empty and the line the card shows in its place had never been set: a header
     * over a blank body, with nothing saying why. So the words travel always, and the launcher
     * shows them only when the list is empty.
     */
    @Test fun theEmptyLineIsReadyEvenWhenTheCardHasRows() {
        val content = agendaContent(data(listOf(event("zítra", at(4, 10)))), now)

        assertTrue(content.rows.isNotEmpty())
        assertEquals("$NOTHING_AHEAD:2026-12-09", content.emptyLabel)
    }

    /**
     * How far back the card's data is read, and why it is not "from today".
     *
     * Agenda draws seven days, but it counts goals over their whole period and places a
     * suggestion at the hour Olda usually keeps for that goal. Both of those look backwards: a
     * weekly goal run on Monday and Tuesday is done by Thursday, and a window starting on
     * Thursday counts none of it and offers him a run he has already had. `preferredHour` reads
     * only occurrences before now, so a forward-only window leaves every goal with no usual
     * hour at all. The same window the Inbox screen reads, so the app and the home screen cannot
     * offer two different Tuesdays.
     */
    @Test fun theCardsDataReachesBackOverTheWeekTheMonthAndTheGoalsHistory() {
        // Thursday 3 December 2026: the month starts on the 1st, the week on Monday 30 November,
        // and four weeks of history reach back to 2 November.
        assertEquals(LocalDate.of(2026, 11, 2), agendaFrom(today))
        assertEquals(LocalDate.of(2026, 12, 9), agendaTo(today))
    }

    /**
     * A content builder that throws is an empty card, never a dead process.
     *
     * The rows service already had this guard; the provider called the same chain without one,
     * and a throw there escapes a bare coroutine and takes the app's process down on every
     * refresh. `slots` has crashed once before on a time of day out of range.
     */
    @Test fun aContentBuilderThatThrowsIsAnEmptyCardAndNotACrash() {
        val thrown = agendaContentOrNull(data(), now) { _, _ -> error("no") }

        assertNull(thrown)
        assertNotNull(agendaContentOrNull(data(), now))
    }

    /**
     * The provider's read, handed to the rows service while it is fresh.
     *
     * Without it the card is read twice for one refresh — two calendar queries and two trips to
     * the task app's provider, which starting it up is the cost part two took out of Dnes and
     * Další. A clock that has gone backwards is not freshness either.
     */
    @Test fun theSnapshotIsHandedOnWhileItIsFreshAndNotAfter() {
        val read = data(listOf(event("porada", at(3, 15))))
        AgendaSnapshot.put(read, now)

        assertEquals(read, AgendaSnapshot.take(now.plusSeconds(5)))
        assertNull(AgendaSnapshot.take(now.plusMinutes(5)))
        assertNull(AgendaSnapshot.take(now.minusMinutes(1)))
        AgendaSnapshot.clear()
        assertNull(AgendaSnapshot.take(now))
    }

    /**
     * A read that has gone stale is let go, not merely refused.
     *
     * Answering null is not the whole job. This is a static field in whichever process the
     * launcher binds the row service in, and the read it holds is five weeks of instances plus
     * the goals: refused but kept, it stays alive for as long as that process does, long after
     * any card would draw it.
     *
     * Observable from outside because the clock can step back — a timezone change, a corrected
     * phone — and a read that was merely refused would be found fresh again and drawn.
     */
    @Test fun aStaleSnapshotIsLetGoAndNotOnlyRefused() {
        val read = data(listOf(event("porada", at(3, 15))))
        AgendaSnapshot.put(read, now)

        assertNull(AgendaSnapshot.take(now.plusMinutes(5)))

        assertNull("the stale read is still being held", AgendaSnapshot.take(now.plusSeconds(5)))
    }

    /**
     * The broadcasts the manifest asks for are the ones that redraw the card.
     *
     * `AppWidgetProvider.onReceive` answers only the `APPWIDGET_*` actions on its own, so a
     * filter for midnight is a promise the provider has to keep itself. Agenda is the widget
     * this matters most to: at midnight every header shifts and "Zítra" becomes today.
     */
    @Test fun midnightANewTimeAndANewZoneAllRedrawTheCard() {
        assertTrue(agendaRedrawOn("android.intent.action.DATE_CHANGED"))
        assertTrue(agendaRedrawOn("android.intent.action.TIME_SET"))
        assertTrue(agendaRedrawOn("android.intent.action.TIMEZONE_CHANGED"))
        assertFalse(agendaRedrawOn("android.appwidget.action.APPWIDGET_UPDATE"))
        assertFalse(agendaRedrawOn(null))
    }
}
