package cz.olda.doday.ui.plan

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Tapping a chip instead of carrying it.
 *
 * The drag says "exactly here"; the tap says "somewhere sensible, you choose", and until Phase 7
 * there was no tap at all — emptying the store was a long-press drag or nothing, which is awkward
 * one-handed and was the only action in Do-day with no way round it. It writes through the same
 * one function the drag ends in, so what he gets is the same event and the same five seconds of
 * Undo.
 */
@RunWith(AndroidJUnit4::class)
class PlanTapTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val tomorrow: LocalDate = LocalDate.now().plusDays(1)

    private lateinit var writer: FakeEventWriter
    private lateinit var inbox: FakeInbox

    private var ids = 0L

    /** A meeting on [day], so the free stretches around it are known whatever time it is. */
    private fun event(
        day: LocalDate,
        from: LocalTime,
        to: LocalTime,
        allDay: Boolean = false,
    ) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = if (allDay) "Dovolená" else "Porada",
        location = null,
        description = null,
        allDay = allDay,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(day, to),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, from)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun shell(items: List<InboxItem>, events: List<EventInstance> = emptyList()) {
        writer = FakeEventWriter()
        inbox = FakeInbox(items)
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events, listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                    settings = FakeSettings(CalendarSettings(planCalendarId = 2L)),
                )
            }
        }
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()
        // Tomorrow, so the whole window is ahead of the clock whenever the test runs.
        rule.onNodeWithTag("plan-forward").performClick()
        rule.waitForIdle()
    }

    private val zubar = InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)

    @Test fun tappingAChipPlansItInTheFirstStretchThatHoldsIt() {
        // Free from six until the meeting at half past seven, then booked all day.
        shell(listOf(zubar), listOf(event(tomorrow, LocalTime.of(7, 30), LocalTime.of(22, 0))))

        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()

        val saved = writer.saved.single()
        assertEquals("Zubař", saved.draft.title)
        assertEquals(LocalDateTime.of(tomorrow, LocalTime.of(6, 0)), saved.draft.start)
        rule.onNodeWithTag("undo-bar").assertExists()
    }

    @Test fun aTappedItemLeavesTheStore() {
        shell(listOf(zubar), listOf(event(tomorrow, LocalTime.of(7, 30), LocalTime.of(22, 0))))

        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()

        assertTrue(runBlocking { inbox.items.first() }.none { it.id == "a" })
    }

    @Test fun tappingAChipThatCannotBePlacedDoesNothing() {
        // Ninety minutes in the air and only ninety minutes' worth of day before the meeting —
        // but it starts at six and the stretch is 6:00 to 7:30, which is exactly ninety. So make
        // the meeting earlier: 6:00 to 7:00 free is an hour, and an hour cannot hold ninety.
        shell(
            listOf(InboxItem(id = "a", title = "Pneumatiky", lengthMinutes = 90)),
            listOf(event(tomorrow, LocalTime.of(7, 0), LocalTime.of(22, 0))),
        )

        rule.onNodeWithTag("plan-chip-full-a", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()

        assertEquals("it wrote something it had said it could not", 0, writer.saved.size)
        rule.onNodeWithTag("undo-bar").assertDoesNotExist()
        assertTrue(runBlocking { inbox.items.first() }.any { it.id == "a" })
    }

    /** A day he is away has no free stretches at all, however empty its hours look. */
    @Test fun aDayHeIsAwayPlacesNothing() {
        shell(listOf(zubar), listOf(event(tomorrow, LocalTime.MIDNIGHT, LocalTime.of(23, 59), allDay = true)))

        rule.onNodeWithTag("plan-chip-full-a", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()

        assertEquals(0, writer.saved.size)
    }

    /**
     * The day it opens on, which is the day he will tap on most.
     *
     * Every other test here walks to tomorrow, where a stretch starts at six o'clock on the
     * quarter. Today's starts at the clock, so this is the one that says what a tap does with
     * 14:07 — and the answer is the next quarter, never a minute that has already gone.
     *
     * The shell is told it is 14:07, rather than being asked to stand down whenever the run
     * happens late in the day. That is the minute the paragraph above describes, and it used
     * to be whichever minute the run started at: all evening this test skipped itself, and the
     * rest of the time it tested a minute nobody chose.
     */
    @Test fun aTapOnTodayLandsOnAQuarterOfAnHour() {
        val sevenPastTwo = LocalDate.now().atTime(14, 7)
        writer = FakeEventWriter()
        inbox = FakeInbox(listOf(zubar))
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                    settings = FakeSettings(CalendarSettings(planCalendarId = 2L)),
                    clock = mutableStateOf(sevenPastTwo),
                )
            }
        }
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()

        val saved = writer.saved.single().draft
        assertEquals(sevenPastTwo.toLocalDate(), saved.start.toLocalDate())
        assertEquals("not on a quarter: " + saved.start, 0, saved.start.minute % 15)
        assertTrue(
            "it planned a minute that has gone: " + saved.start,
            !saved.start.isBefore(sevenPastTwo),
        )
    }

    /** The tap is the drag's twin, so it has to ask the same one question. */
    @Test fun theFirstTapAsksWhichCalendar() {
        writer = FakeEventWriter()
        inbox = FakeInbox(listOf(zubar))
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(
                        FakeEventSource(
                            listOf(event(tomorrow, LocalTime.of(7, 30), LocalTime.of(22, 0))),
                            listOf(mine),
                        ),
                    ),
                    writer = writer,
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = inbox,
                    settings = FakeSettings(CalendarSettings(planCalendarId = null)),
                )
            }
        }
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("plan-forward").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("plan-chip-a").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("plan-calendar-sheet").assertExists()
        assertEquals("it wrote before asking", 0, writer.saved.size)

        rule.onNodeWithTag("plan-calendar-2").performClick()
        rule.waitForIdle()

        assertEquals(1, writer.saved.size)
    }
}
