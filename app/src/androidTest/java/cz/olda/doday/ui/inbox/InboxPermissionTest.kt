package cz.olda.doday.ui.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.EventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The first launch, before Olda has granted anything.
 *
 * The phone's calendar provider does not answer a query without `READ_CALENDAR`: it throws. So
 * nothing in the shell may ask it anything until he has said yes — and the Inbox's own window is
 * read in the shell's body, above the permission screen, which is where that rule got lost. The
 * app died on the permission screen, with no way to grant anything from there.
 */
@RunWith(AndroidJUnit4::class)
class InboxPermissionTest {

    @get:Rule
    val rule = createComposeRule()

    /** What `CalendarRepository` does without the permission: it throws rather than answering. */
    private class RefusingSource : EventSource {
        override suspend fun instances(from: LocalDate, toExclusive: LocalDate):
            List<EventInstance> = throw SecurityException("Permission Denial: READ_CALENDAR")

        override suspend fun calendars(): List<DeviceCalendar> =
            throw SecurityException("Permission Denial: READ_CALENDAR")

        override fun changes(): Flow<Unit> = emptyFlow()
    }

    @Test fun theShellAsksTheCalendarNothingBeforeItIsAllowed() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = false, request = {}),
                    store = CalendarStore(RefusingSource()),
                    writer = FakeEventWriter(),
                    // Non-null even when nothing is granted: the stored ticks are read from
                    // settings, which need no permission, so `choices != null` is not a gate.
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(initialGoals = listOf(Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK))),
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-permission").assertIsDisplayed()
    }
}
