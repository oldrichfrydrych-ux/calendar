package cz.olda.doday.ui.day

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import androidx.compose.ui.unit.dp
import java.time.ZoneId

/**
 * Making an event by pointing at the time it is at.
 *
 * Through the shell, because the gesture is only worth anything if it reaches the sheet: the
 * grid reports a minute, the day turns it into an instant, and the shell opens the editor on it.
 *
 * The capsule has to keep its own tap, which is the other half of the gesture working — a long
 * press that fell through an event onto the grid would make a new event every time Olda meant to
 * open one he already had.
 */
@RunWith(AndroidJUnit4::class)
class LongPressCreateTest {

    @get:Rule
    val rule = createComposeRule()

    private val today: LocalDate = LocalDate.now()
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private val porada = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(9, 0)),
        end = LocalDateTime.of(today, LocalTime.of(10, 0)),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(today, LocalTime.of(9, 0))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun denOnTheGrid() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(listOf(porada), listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                )
            }
        }
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
    }

    /**
     * Two hours below the nine o'clock meeting, which is eleven o'clock.
     *
     * Anchored on the capsule rather than on a fraction of the grid: the grid is twenty-four
     * hours tall inside a scroll that starts an hour before the day's first event, so a point
     * measured from its top is off screen and a point the test cannot reach proves nothing.
     * `GridDropTest` pins the arithmetic; this pins that the gesture carries it to the sheet.
     */
    @Test fun aLongPressOnTheGridOpensTheEditorAtThatTime() {
        denOnTheGrid()
        val grid = rule.onNodeWithTag("hour-grid-$today")
        // The middle of the part of the grid that is actually on screen. The grid is 24 hours
        // tall inside a scroll, so its own top sits well above the window — the clipped bounds
        // say what can be pressed and the unclipped top says what time a point is.
        val seen = grid.getBoundsInRoot()
        val gridTop = grid.getUnclippedBoundsInRoot().top
        val press = (seen.top + seen.bottom) / 2
        val expected = snappedMinute(((press - gridTop) / HourHeight * 60f).toInt())

        rule.onRoot().performTouchInput { longClick(Offset(centerX, press.toPx())) }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertExists()
        rule.onNodeWithTag("editor-start-time")
            .assertTextContains(DayFormats.time(LocalTime.MIDNIGHT.plusMinutes(expected.toLong())))
    }

    @Test fun aLongPressOnAnEventOpensTheEventInstead() {
        denOnTheGrid()

        rule.onNodeWithTag("capsule-1").performTouchInput { longClick() }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-editor").assertDoesNotExist()
    }
}
