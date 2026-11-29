package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import cz.olda.doday.ui.week.weekOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The Inbox as Olda reads it: how the week is going, and what to do about it.
 *
 * Every number on the screen comes off his own calendar, which is why the tests put events in a
 * store and then read the screen rather than feeding the row a count. A row that said "1 ze 2"
 * while his calendar held two Gyms would be the one failure that makes the whole screen useless.
 */
@RunWith(AndroidJUnit4::class)
class InboxGoalsTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

    private val week: List<LocalDate> = weekOf(LocalDate.now())
    private val monday: LocalDate = week.first()

    private var ids = 0L

    private fun event(
        day: LocalDate,
        at: LocalTime,
        title: String = "Gym",
        minutes: Long = 90,
        id: Long = ++ids,
    ) = EventInstance(
        eventId = id,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, at),
        end = LocalDateTime.of(day, at).plusMinutes(minutes),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, at)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun shell(
        events: List<EventInstance> = emptyList(),
        goals: List<Goal> = listOf(gym),
        items: List<InboxItem> = emptyList(),
    ) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events, listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(items, goals),
                )
            }
        }
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
    }

    @Test fun aGoalShowsItsCount() {
        shell(listOf(event(monday, LocalTime.of(18, 0), id = 1)))

        rule.onNodeWithTag("goal-count-g1", useUnmergedTree = true)
            .assertTextContains("1 ze 2 tento týden", substring = true)
    }

    /** A count he cannot check is a count he has to trust, so the row opens to its evidence. */
    @Test fun aGoalRowOpensToWhatCounted() {
        shell(listOf(event(monday, LocalTime.of(18, 0), id = 7)))

        rule.onNodeWithTag("goal-g1").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("goal-counted-7").assertExists()
    }

    @Test fun aShortGoalShowsItsSlot() {
        shell()

        rule.onNodeWithTag("goal-slot-g1").assertExists().assertTextContains(":", substring = true)
    }

    /** At its target there is nothing to find, so neither a chip nor an apology. */
    @Test fun aMetGoalShowsNoSlot() {
        shell(
            listOf(
                event(monday, LocalTime.of(6, 0), id = 1),
                event(monday.plusDays(1), LocalTime.of(6, 0), id = 2),
            ),
        )

        rule.onNodeWithTag("goal-count-g1", useUnmergedTree = true).assertTextContains("2 ze 2", substring = true)
        rule.onNodeWithTag("goal-slot-g1").assertDoesNotExist()
        rule.onNodeWithText(noSlotFor(R.string.inbox_this_week)).assertDoesNotExist()
    }

    /** A full week says so rather than offering a slot that is not there. */
    @Test fun aGoalWithNowhereToGoSaysSo() {
        val full = week.mapIndexed { index, day ->
            event(day, LocalTime.MIDNIGHT, "Porada", minutes = 23 * 60 + 59, id = 100L + index)
        }

        shell(full)

        rule.onNodeWithTag("goal-slot-g1").assertDoesNotExist()
        rule.onNodeWithText(noSlotFor(R.string.inbox_this_week)).assertIsDisplayed()
    }

    /** "nevejde se tento týden" — the line a goal with nowhere to go shows. */
    private fun noSlotFor(period: Int): String =
        context.getString(R.string.inbox_no_slot, context.getString(period))

    /**
     * A monthly goal counts a month, so it must not say "tento týden".
     *
     * The count, the "nevejde se" line and the chip were all written for a week. A goal counting
     * the month while the row says "this week" is the one thing Phase 4 must never do: the
     * number would be right and the sentence under it wrong.
     */
    @Test fun aMonthGoalSaysTheMonth() {
        val monthly = Goal("m1", "Audit", 60, 1, GoalPeriod.MONTH)
        shell(goals = listOf(monthly))

        rule.onNodeWithTag("goal-count-m1", useUnmergedTree = true)
            .assertTextContains(context.getString(R.string.inbox_this_month), substring = true)
    }

    /**
     * The events a row opens to have to say which day they were.
     *
     * A monthly goal's evidence can be four Thursdays, and "čt 18:00" four times over does not
     * tell him which one counted — which is the whole point of opening the row.
     */
    @Test fun theEvidenceSaysWhichDay() {
        val day = monday.plusDays(1)
        shell(listOf(event(day, LocalTime.of(18, 0), id = 5)))

        rule.onNodeWithTag("goal-g1").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("goal-counted-5", useUnmergedTree = true)
            .assertTextContains("${day.dayOfMonth}.", substring = true)
    }

    @Test fun theBarsAreOnePerDayOfTheWeek() {
        shell()

        for (day in week) {
            rule.onNodeWithTag("bar-$day").assertExists()
        }
    }

    @Test fun theSomedayListIsStillThere() {
        shell(items = listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)))

        rule.onNodeWithText(context.getString(R.string.inbox_someday)).performScrollTo()
        rule.onNodeWithTag("inbox-a").assertTextContains("Zubař", substring = true)
        rule.onNodeWithTag("inbox-delete-a").assertExists()
    }

    /** The week is worth looking at whether or not anything has been captured. */
    @Test fun theScreenIsThereWithNothingCaptured() {
        shell()

        rule.onNodeWithText(context.getString(R.string.inbox_regularly)).assertIsDisplayed()
        rule.onNodeWithTag("bar-$monday").assertExists()
        rule.onNodeWithTag("inbox-new-goal").assertExists()
    }
}
