package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * A goal counted off the events that are really in the store.
 *
 * The count is the whole promise of Phase 4: it is not a separate record of what Olda did, it is
 * his calendar read back to him. A count that lags behind what he just saved would be a second
 * record, and a wrong one.
 */
@RunWith(AndroidJUnit4::class)
class InboxDataTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val gym = Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)

    /** The Monday of the week the app will be showing, whenever the test happens to run. */
    private val monday: LocalDate = LocalDate.now().let { it.minusDays(((it.dayOfWeek.value - 1).toLong())) }

    private var ids = 0L

    private fun event(day: LocalDate, at: LocalTime) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Gym",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, at),
        end = LocalDateTime.of(day, at).plusMinutes(90),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, at)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun shell(source: FakeEventSource) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(source),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(initialGoals = listOf(gym)),
                )
            }
        }
        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
    }

    @Test fun theScreenCountsWhatIsInTheStore() {
        val source = FakeEventSource(
            listOf(event(monday, LocalTime.of(18, 0)), event(monday.plusDays(2), LocalTime.of(18, 0))),
            listOf(mine),
        )

        shell(source)

        rule.onNodeWithTag("goal-count-g1", useUnmergedTree = true).assertTextContains("2 ze 2", substring = true)
    }

    /** What he saves a moment ago has to be in the count a moment later, not next launch. */
    @Test fun aSavedEventIsCountedAtOnce() {
        val source = FakeEventSource(listOf(event(monday, LocalTime.of(18, 0))), listOf(mine))
        shell(source)
        rule.onNodeWithTag("goal-count-g1", useUnmergedTree = true).assertTextContains("1 ze 2", substring = true)

        source.events = source.events + event(monday.plusDays(2), LocalTime.of(18, 0))
        runBlocking { source.emitChange() }
        rule.waitForIdle()

        rule.onNodeWithTag("goal-count-g1", useUnmergedTree = true).assertTextContains("2 ze 2", substring = true)
    }
}
