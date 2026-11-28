package cz.olda.doday.ui.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.permission.NotificationPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The hours of a day Do-day counts, as Olda sets them.
 *
 * The most consequential row in the sheet: the same pair decides the free hours in Den and
 * Týden, the free days in Měsíc, and where a block sits on a Týden band. So the round trip is
 * what matters here — a tap changes what is stored, and what is stored changes the figure on
 * the screen behind the sheet while it is still open.
 */
@RunWith(AndroidJUnit4::class)
class WindowSettingTest {

    @get:Rule
    val rule = createComposeRule()

    private val today: LocalDate = LocalDate.now()
    private val mine = 15L

    private val phone = listOf(
        DeviceCalendar(mine, "Můj kalendář", "olda", "com.google", 0, true, true),
    )

    private lateinit var settings: FakeSettings

    /** See `SettingsSheetTest`: an activity torn down mid-spring takes the next test's launch with it. */
    @After fun letTheSheetSettle() {
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private fun event(id: Long, hour: Int) = EventInstance(
        eventId = id,
        calendarId = mine,
        title = "Událost $id",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(today, LocalTime.of(hour, 0)),
        end = LocalDateTime.of(today, LocalTime.of(hour + 1, 0)),
        color = 0,
        recurring = false,
        beginMillis = id,
    )

    private fun shell(stored: CalendarSettings) {
        settings = FakeSettings(
            stored.copy(
                calendarChoices = CalendarChoices(listOf(CalendarChoice(mine, CalendarColor.PERSONAL))),
                calendarsConfigured = true,
            ),
        )
        rule.setContent {
            DoDayTheme(darkTheme = false) {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(events = listOf(event(1, 9)), calendars = phone)),
                    settings = settings,
                    notifications = NotificationPermissionState(granted = true, request = {}),
                )
            }
        }
    }

    private fun openSheet(stored: CalendarSettings = CalendarSettings()) {
        shell(stored)
        rule.onNodeWithTag("agenda-settings").performClick()
        rule.waitForIdle()
    }

    @Test fun theSheetShowsTheStoredWindow() {
        openSheet(CalendarSettings(freeWindow = freeWindowOf(5, 23)))

        rule.onNodeWithTag("settings-window-from").performScrollTo().assertTextContains("05:00", substring = true)
        rule.onNodeWithTag("settings-window-to").performScrollTo().assertTextContains("23:00", substring = true)
    }

    @Test fun pickingAnHourStoresIt() {
        openSheet()

        rule.onNodeWithTag("settings-window-from").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("window-from-5").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(LocalTime.of(5, 0), settings.current.freeWindow.start)
        assertEquals(LocalTime.of(22, 0), settings.current.freeWindow.end)
    }

    /** A day that ends before it begins is not a choice he can make. */
    @Test fun anEndBeforeTheStartIsNotOffered() {
        openSheet(CalendarSettings(freeWindow = freeWindowOf(20, 23)))

        rule.onNodeWithTag("settings-window-to").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("window-to-8").assertDoesNotExist()
        rule.onNodeWithTag("window-to-23").performScrollTo().assertIsDisplayed()
    }

    /**
     * The figure moves while the sheet is open.
     *
     * Stored rather than tapped, because what this pins is the screen behind: Týden's header
     * must recompute from the window rather than keep the number it was born with.
     */
    @Test fun aWiderWindowMovesTheWeekHeader() {
        shell(CalendarSettings())
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.onNodeWithTag("level-TYDEN").performClick()
        rule.waitForIdle()
        val before = freeHoursShown()

        runBlocking { settings.update { it.copy(freeWindow = freeWindowOf(5, 23)) } }
        rule.waitForIdle()

        assertTrue("$before h before, ${freeHoursShown()} h after", freeHoursShown() > before)
    }

    @Test fun theDefaultIsTheDayPhaseTwoChose() {
        openSheet()

        assertEquals(FreeWindow.Default, settings.current.freeWindow)
        rule.onNodeWithTag("settings-window-from").performScrollTo().assertTextContains("06:00", substring = true)
    }

    /** The hours out of "23.–29. listopadu · 92 h volna", whatever this week happens to hold. */
    private fun freeHoursShown(): Int {
        val said = rule.onNodeWithTag("week-free").fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString(" ") { it.text }
        return Regex("(\\d+) h").find(said)!!.groupValues[1].toInt()
    }
}
