package cz.olda.doday.ui.day

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Dragging an event's bottom edge in Den.
 *
 * The gesture has to show what it is doing while the finger is down and write nothing until it
 * lifts: for a repeating event the question comes afterwards, and a cancel has to put the
 * capsule back where it was. So these watch the capsule's height as much as the callback.
 */
@RunWith(AndroidJUnit4::class)
class ResizeDragTest {

    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 1)
    private val noon = LocalTime.of(12, 0)
    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    private fun event(allDay: Boolean = false) = EventInstance(
        eventId = 1,
        calendarId = calendarId,
        title = "Gym",
        location = null,
        description = null,
        allDay = allDay,
        start = LocalDateTime.of(today, LocalTime.of(12, 0)),
        end = if (allDay) LocalDateTime.of(today.plusDays(1), LocalTime.MIDNIGHT)
        else LocalDateTime.of(today, LocalTime.of(13, 0)),
        color = 0,
        recurring = false,
        beginMillis = 1,
    )

    private var resizedTo: LocalDateTime? = null

    private fun day(events: List<EventInstance> = listOf(event())) {
        rule.setContent {
            DoDayTheme {
                DayScreen(
                    store = CalendarStore(
                        FakeEventSource(
                            events = events,
                            calendars = listOf(
                                DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true),
                            ),
                        ),
                    ),
                    choices = choices,
                    onOpenEvent = { _, _ -> },
                    today = today,
                    now = noon,
                    onResize = { _, end -> resizedTo = end },
                )
            }
        }
        rule.waitForIdle()
    }

    private fun capsuleHeight(): Float = with(rule.onNodeWithTag("capsule-1").getUnclippedBoundsInRoot()) {
        (bottom - top).value
    }

    /**
     * Through the shell, where a dragged series has to ask before anything is written — the
     * same three-way question an edit or a delete asks, after the finger has lifted rather
     * than in the middle of the gesture.
     */
    @Test fun aDraggedSeriesAsksWhichOccurrences() {
        val writer = cz.olda.doday.data.FakeEventWriter()
        // Today, at an hour the grid opens near: the shell uses the real clock, and Den opens
        // on today scrolled to the current hour.
        val hour = LocalTime.now().hour.coerceAtMost(21)
        val start = LocalDateTime.of(LocalDate.now(), LocalTime.of(hour, 0))
        val repeating = event().copy(
            recurring = true,
            start = start,
            end = start.plusHours(1),
            beginMillis = start.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
        rule.setContent {
            DoDayTheme {
                cz.olda.doday.ui.shell.DoDayApp(
                    permission = cz.olda.doday.ui.permission.CalendarPermissionState(
                        granted = true,
                        request = {},
                    ),
                    store = CalendarStore(
                        FakeEventSource(
                            listOf(repeating),
                            listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
                        ),
                    ),
                    writer = writer,
                    choices = choices,
                )
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true)
            .performScrollTo()
            .performTouchInput {
                down(center)
                moveBy(Offset(0f, 60f))
                moveBy(Offset(0f, 60f))
                up()
            }
        rule.waitForIdle()

        rule.onNodeWithTag("scope-dialog").assertIsDisplayed()
        assertEquals("it wrote before asking", 0, writer.saved.size)

        // Closed before the test ends: a dialog window still up when the activity is torn
        // down takes the next test.s launch with it.
        rule.onNodeWithTag("scope-cancel").performClick()
        rule.waitForIdle()
    }

    @Test fun anOrdinaryEventHasAHandle() {
        day()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun anAllDayEventHasNone() {
        day(listOf(event(allDay = true)))

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).assertDoesNotExist()
    }

    /** While the finger is down the capsule grows and nothing has been decided. */
    @Test fun draggingTheEdgeMakesTheCapsuleTallerAndWritesNothing() {
        day()
        val before = capsuleHeight()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(Offset(0f, 200f))
        }
        rule.waitForIdle()

        assertTrue("the capsule did not follow the finger", capsuleHeight() > before)
        assertNull("it wrote while the finger was still down", resizedTo)
    }

    /** Letting go reports the new end, snapped, and the capsule keeps its new size. */
    @Test fun lettingGoReportsTheNewEnd() {
        day()

        rule.onNodeWithTag("resize-1", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(Offset(0f, 60f))
            moveBy(Offset(0f, 60f))
            moveBy(Offset(0f, 80f))
            up()
        }
        rule.waitForIdle()

        val end = requireNotNull(resizedTo) { "nothing was reported" }
        assertEquals(today, end.toLocalDate())
        assertEquals("it did not land on a quarter hour: $end", 0, end.toLocalTime().minute % 15)
        assertTrue("the event did not grow: $end", end.toLocalTime() > LocalTime.of(13, 0))
    }
}
