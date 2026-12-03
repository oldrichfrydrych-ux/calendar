package cz.olda.doday.widget

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.inbox.counted
import cz.olda.doday.ui.inbox.periodOf
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * What Cíle says, decided without a phone.
 *
 * The one thing worth guarding hardest is that the figures are the Inbox's own: a widget that
 * counted a goal its own way would tell Olda he is behind on a screen where he is not, and he
 * would have no way of telling which of the two had it right.
 */
class GoalsContentTest {

    /** A Thursday in ISO week 49. */
    private val today: LocalDate = LocalDate.of(2026, 12, 3)
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(title: String, day: LocalDate = today): EventInstance {
        val start = LocalDateTime.of(day, LocalTime.of(18, 0))
        return EventInstance(
            eventId = ++ids,
            calendarId = 2,
            title = title,
            location = null,
            description = null,
            allDay = false,
            start = start,
            end = start.plusHours(1),
            color = 0,
            recurring = false,
            beginMillis = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
    }

    private fun goal(
        title: String,
        times: Int,
        minutes: Int = 60,
        period: GoalPeriod = GoalPeriod.WEEK,
    ) = Goal(id = title, title = title, lengthMinutes = minutes, timesPerPeriod = times, period = period)

    private fun content(
        goals: List<Goal>,
        events: List<EventInstance> = emptyList(),
        rows: Int = 3,
    ) = goalsContent(
        WidgetData(events, choices, goals, FreeWindow.Default, dark = false),
        today,
        rows,
    )

    @Test fun progressIsTheInboxsOwnCount() {
        val bean = goal("Běh", times = 3)
        val events = listOf(event("Běh"), event("Ranní běh", today.minusDays(2)), event("Běh", today.plusMonths(1)))

        val row = content(listOf(bean), events).rows.single()

        assertEquals(counted(bean, events, periodOf(bean, today)).size, row.done)
        assertEquals(2, row.done)
        assertEquals(3, row.target)
    }

    @Test fun theMostBehindGoalComesFirst() {
        val nearly = goal("Běh", times = 2)
        val far = goal("Plavání", times = 4)

        val rows = content(listOf(nearly, far), listOf(event("Běh"))).rows

        assertEquals(listOf("Plavání", "Běh"), rows.map { it.title })
    }

    /** `slots` drops a goal that is done; Cíle is a status list, so it keeps showing it. */
    @Test fun aMetGoalIsStillShownWithItsFullRing() {
        val done = goal("Běh", times = 1)

        val row = content(listOf(done), listOf(event("Běh"))).rows.single()

        assertEquals(1, row.done)
        assertEquals(1, row.target)
    }

    @Test fun everyGoalMetIsStillAList() {
        val content = content(listOf(goal("Běh", times = 1)), listOf(event("Běh")))

        assertNull("a finished week is not an empty one", content.emptyLabel)
        assertEquals(1, content.rows.size)
    }

    @Test fun noGoalsAtAllSaysSo() {
        val content = content(emptyList())

        assertEquals(NO_GOALS, content.emptyLabel)
        assertEquals(emptyList<GoalRowContent>(), content.rows)
    }

    @Test fun aGoalWhoseTitleMatchesNothingReadsZero() {
        val row = content(listOf(goal("Jóga", times = 2)), listOf(event("Běh"))).rows.single()

        assertEquals(0, row.done)
    }

    @Test fun theHeaderIsTheWeekUnlessEveryRowIsMonthly() {
        val weekly = goal("Běh", times = 2)
        val monthly = goal("Kino", times = 1, period = GoalPeriod.MONTH)

        assertEquals("$GOALS_WEEK:49", content(listOf(weekly, monthly)).header)
        assertEquals("$GOALS_MONTH:12", content(listOf(monthly)).header)
    }

    /** Three rows fit on the card, and a fourth goal waits for the Inbox. */
    @Test fun onlyAsManyRowsAsFit() {
        val five = (1..5).map { goal("Cíl $it", times = it) }

        assertEquals(3, content(five, rows = 3).rows.size)
        assertEquals(5, content(five, rows = 9).rows.size)
    }
}
