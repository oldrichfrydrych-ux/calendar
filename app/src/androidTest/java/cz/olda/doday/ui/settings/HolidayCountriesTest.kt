package cz.olda.doday.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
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
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.permission.NotificationPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Whose holidays Do-day draws.
 *
 * Already stored and already read — `DeviceHolidays.effectiveCountries` has used it since
 * Phase 1 — and never settable until now. Nothing ticked means "whatever country this phone is
 * in", which is the one case worth saying out loud in the sheet, because an empty list looks
 * like nothing at all.
 */
@RunWith(AndroidJUnit4::class)
class HolidayCountriesTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)

    private lateinit var settings: FakeSettings

    /** See `SettingsSheetTest`: an activity torn down mid-spring takes the next test's launch with it. */
    @After fun letTheSheetSettle() {
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private fun openSheet(stored: CalendarSettings = CalendarSettings()) {
        settings = FakeSettings(
            stored.copy(
                calendarChoices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.PERSONAL))),
                calendarsConfigured = true,
            ),
        )
        rule.setContent {
            DoDayTheme(darkTheme = false) {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    settings = settings,
                    notifications = NotificationPermissionState(granted = true, request = {}),
                )
            }
        }
        rule.onNodeWithTag("agenda-settings").performClick()
        rule.waitForIdle()
    }

    @Test fun nothingTickedFollowsThePhone() {
        openSheet()

        rule.onNodeWithText(context.getString(R.string.settings_holidays_hint))
            .performScrollTo().assertIsDisplayed()
        assertEquals(emptySet<String>(), settings.current.holidayCountries)
        assertEquals(
            listOf(Locale.getDefault().country),
            settings.current.effectiveCountries,
        )
    }

    @Test fun tickingOneStoresIt() {
        openSheet()

        rule.onNodeWithTag("settings-country-SK").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(setOf("SK"), settings.current.holidayCountries)
        assertEquals(listOf("SK"), settings.current.effectiveCountries)
    }

    @Test fun tickingTwoStoresBoth() {
        openSheet()

        rule.onNodeWithTag("settings-country-CZ").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("settings-country-SK").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(setOf("CZ", "SK"), settings.current.holidayCountries)
    }

    @Test fun untickingTheLastGoesBackToThePhone() {
        openSheet(CalendarSettings(holidayCountries = setOf("SK")))

        rule.onNodeWithTag("settings-country-SK").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(emptySet<String>(), settings.current.holidayCountries)
        assertEquals(listOf(Locale.getDefault().country), settings.current.effectiveCountries)
    }
}
