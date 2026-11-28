package cz.olda.doday.ui.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EditScope
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Deleting an event, and the five seconds in which it has not happened yet.
 *
 * Through the shell, because the three pieces only mean anything together: the detail screen
 * asks, the row goes at once, and the provider is not touched until the Undo bar has gone.
 */
@RunWith(AndroidJUnit4::class)
class DeleteTest {

    @get:Rule
    val rule = createComposeRule()

    private val today: LocalDate = LocalDate.now()
    private val at = LocalDateTime.of(today, LocalTime.of(16, 0))
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private fun second() = event(recurring = false).copy(
        eventId = 2,
        title = "Zubař",
        start = at.plusHours(3),
        end = at.plusHours(4),
        beginMillis = at.plusHours(3).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun event(recurring: Boolean) = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = at,
        end = at.plusHours(1),
        color = 0,
        recurring = recurring,
        beginMillis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun shell(recurring: Boolean = false): FakeEventWriter {
        val writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(listOf(event(recurring)), listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                )
            }
        }
        rule.onNodeWithTag("event-1-$today").performClick()
        rule.waitForIdle()
        return writer
    }

    /**
     * Two deletes inside the five seconds, and both events go.
     *
     * The review's finding: the second delete replaced the first, the first's wait found itself
     * superseded and wrote nothing, and the event he had deleted came back on the next read.
     * One Undo bar means the first delete's chance has passed — so it is written at once.
     */
    @Test fun aSecondDeleteDoesNotLetTheFirstEventOff() {
        val writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(
                        FakeEventSource(listOf(event(recurring = false), second()), listOf(mine)),
                    ),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                )
            }
        }

        rule.onNodeWithTag("event-1-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("event-2-$today").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        // The first one is written straight away; the second waits out its own window.
        rule.waitUntil(timeoutMillis = 10_000) { writer.deleted.size == 2 }
        assertEquals(listOf(1L, 2L), writer.deleted.map { it.eventId }.sorted())
    }

    @Test fun aOneOffEventAsksNothingAndGoesAtOnce() {
        shell()

        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("scope-dialog").assertDoesNotExist()
        // Back in the list, and the row has gone even though nothing has been written yet.
        rule.onNodeWithTag("event-1-$today").assertDoesNotExist()
        rule.onNodeWithTag("undo-bar").assertIsDisplayed()
    }

    @Test fun aRepeatingEventAsksWhichOccurrences() {
        val writer = shell(recurring = true)

        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("scope-dialog").assertIsDisplayed()
        assertEquals("it deleted before asking", 0, writer.deleted.size)

        // Closed before the test ends: a dialog window still up when the activity is torn
        // down takes the next test.s launch with it.
        rule.onNodeWithTag("scope-cancel").performClick()
        rule.waitForIdle()
    }

    @Test fun undoBringsTheRowBackAndWritesNothing() {
        val writer = shell()
        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("undo-bar").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("event-1-$today").assertIsDisplayed()
        assertEquals(0, writer.deleted.size)
    }

    /**
     * Without an Undo the delete goes through — after the window, which these tests do not
     * wait out. The shell's own window is five seconds; here the test waits for the write
     * rather than for the clock.
     */
    @Test fun withoutUndoTheDeleteGoesThrough() {
        val writer = shell()

        rule.onNodeWithTag("detail-delete").performScrollTo().performClick()
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 10_000) { writer.deleted.isNotEmpty() }

        val deleted = writer.deleted.single()
        assertEquals(1L, deleted.eventId)
        assertEquals(EditScope.ALL, deleted.scope)
        rule.onNodeWithTag("undo-bar").assertDoesNotExist()
    }
}
