package cz.olda.doday.ui.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.EditScope
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.Repeat
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Editing an event that already exists, and the question a repeating one has to ask.
 *
 * The sheet is the same one the + button opens; what changes is that it starts full, drops the
 * quick-add line, and — for a series — refuses to write anything until Olda has said which
 * occurrences he meant.
 */
@RunWith(AndroidJUnit4::class)
class EditorEditTest {

    @get:Rule
    val rule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 2, 9, 0)
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val other = DeviceCalendar(5, "Práce", "olda@gmail.com", "com.google", 0, true, true)

    /** A weekly gym that started in September; the occurrence tapped is in December. */
    private val series = EventDraft(
        eventId = 4,
        calendarId = 2,
        title = "Gym",
        location = "Posilovna",
        start = LocalDateTime.of(2026, 9, 1, 18, 0),
        end = LocalDateTime.of(2026, 9, 1, 19, 30),
        repeat = Repeat.WEEKLY,
        rawRrule = "FREQ=WEEKLY",
    )

    private val oneOff = EventDraft(
        eventId = 7,
        calendarId = 2,
        title = "Zubař",
        start = LocalDateTime.of(2026, 12, 3, 9, 0),
        end = LocalDateTime.of(2026, 12, 3, 10, 0),
    )

    private val occurrence = LocalDateTime.of(2026, 12, 2, 18, 0)

    private fun millis(at: LocalDateTime): Long =
        at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun editing(
        draft: EventDraft,
        at: LocalDateTime = occurrence,
        calendars: List<DeviceCalendar> = listOf(mine),
    ): FakeEventWriter {
        val writer = FakeEventWriter()
        rule.setContent {
            DoDayTheme {
                EditorSheet(
                    visible = true,
                    writer = writer,
                    calendars = calendars,
                    prefill = at,
                    onDismiss = {},
                    now = now,
                    editing = draft.onOccurrence(at),
                    occurrenceStart = millis(at),
                )
            }
        }
        return writer
    }

    /**
     * The whole way round, as Olda meets it: a row in Agenda, the detail screen, Upravit.
     *
     * Everything else here drives the sheet directly. This one proves the detail screen asks
     * for the right occurrence and that the series is read and shifted before the sheet opens
     * — the wiring, which is where an event opened on the wrong Tuesday would come from.
     */
    @Test fun theEditButtonOnTheDetailScreenOpensTheSheet() {
        val today = java.time.LocalDate.now()
        val at = LocalDateTime.of(today, java.time.LocalTime.of(16, 0))
        val event = cz.olda.doday.data.EventInstance(
            eventId = 1,
            calendarId = 2,
            title = "Porada",
            location = null,
            description = null,
            allDay = false,
            start = at,
            end = at.plusHours(1),
            color = 0,
            recurring = false,
            beginMillis = millis(at),
        )
        val writer = FakeEventWriter(
            drafts = mapOf(
                1L to EventDraft(
                    eventId = 1,
                    calendarId = 2,
                    title = "Porada",
                    start = at,
                    end = at.plusHours(1),
                ),
            ),
        )
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(listOf(event), listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                )
            }
        }

        rule.onNodeWithTag("event-1-$today").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("detail-edit").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
        rule.onNodeWithTag("editor-title").assertTextContains("Porada")
    }

    @Test fun theSheetOpensWithTheEventInIt() {
        editing(oneOff, at = oneOff.start)

        rule.onNodeWithTag("editor-title").assertTextContains("Zubař")
        rule.onNodeWithTag("editor-start-time").assertTextContains("09:00", substring = true)
    }

    /** The line is for capturing something new; on an edit it would overwrite the fields. */
    @Test fun thereIsNoQuickAddLineWhenEditing() {
        editing(oneOff, at = oneOff.start)

        rule.onNodeWithTag("editor-line").assertDoesNotExist()
    }

    /** The series began in September. The sheet has to show the Tuesday he tapped. */
    @Test fun aRepeatingEventOpensOnTheOccurrenceYouTapped() {
        editing(series)

        rule.onNodeWithTag("editor-start-date").assertTextContains("2.", substring = true)
        rule.onNodeWithTag("editor-start-time").assertTextContains("18:00", substring = true)
    }

    @Test fun savingARepeatingEventAsksWhichOnes() {
        val writer = editing(series)

        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("scope-dialog").assertIsDisplayed()
        rule.onNodeWithTag("scope-OCCURRENCE").assertIsSelected()
        assertEquals("it wrote before asking", 0, writer.saved.size)

        rule.onNodeWithTag("scope-OCCURRENCE").performClick()
        rule.onNodeWithTag("scope-confirm").performClick()
        rule.waitForIdle()

        val saved = writer.saved.single()
        assertEquals(EditScope.OCCURRENCE, saved.scope)
        assertEquals(millis(occurrence), saved.occurrenceStart)
        assertEquals(4L, saved.draft.eventId)
    }

    /**
     * A calendar changed on a repeating event is not something one occurrence can do.
     *
     * The provider ignores a calendar on an exception row — the save reports success and the
     * occurrence stays where it was, which is a change of his quietly thrown away. So the
     * question is asked without that answer in it, and says why.
     */
    @Test fun oneOccurrenceCannotMoveToAnotherCalendar() {
        val writer = editing(series, calendars = listOf(mine, other))

        rule.onNodeWithTag("editor-calendar").performScrollTo().performClick()
        rule.onNodeWithTag("calendar-choice-5").performClick()
        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("scope-dialog").assertIsDisplayed()
        rule.onNodeWithTag("scope-OCCURRENCE").assertDoesNotExist()
        rule.onNodeWithTag("scope-ALL").performClick()
        rule.onNodeWithTag("scope-confirm").performClick()
        rule.waitForIdle()

        val saved = writer.saved.single()
        assertEquals(EditScope.ALL, saved.scope)
        assertEquals(5L, saved.draft.calendarId)
    }

    /** With the calendar left alone, all three answers are still there. */
    @Test fun leavingTheCalendarAloneKeepsAllThreeAnswers() {
        editing(series, calendars = listOf(mine, other))

        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("scope-OCCURRENCE").assertIsDisplayed()
        rule.onNodeWithTag("scope-cancel").performClick()
        rule.waitForIdle()
    }

    @Test fun theOtherTwoScopesGoThroughToo() {
        val writer = editing(series)

        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.onNodeWithTag("scope-THIS_AND_FOLLOWING").performClick()
        rule.onNodeWithTag("scope-confirm").performClick()
        rule.waitForIdle()

        assertEquals(EditScope.THIS_AND_FOLLOWING, writer.saved.single().scope)
    }

    /** One occurrence is all there is, so there is nothing to ask about. */
    @Test fun savingAOneOffEventAsksNothing() {
        val writer = editing(oneOff, at = oneOff.start)

        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("scope-dialog").assertDoesNotExist()
        assertEquals(EditScope.ALL, writer.saved.single().scope)
    }

    @Test fun dismissingTheDialogWritesNothing() {
        val writer = editing(series)

        rule.onNodeWithTag("editor-save").performScrollTo().performClick()
        rule.onNodeWithTag("scope-cancel").performClick()
        rule.waitForIdle()

        assertEquals(0, writer.saved.size)
        rule.onNodeWithTag("screen-editor").assertIsDisplayed()
    }
}
