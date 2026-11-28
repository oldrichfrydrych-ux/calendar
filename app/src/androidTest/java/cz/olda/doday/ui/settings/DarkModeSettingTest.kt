package cz.olda.doday.ui.settings

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DarkMode
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.ThemeSettings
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

/**
 * Systém, Světlý or Tmavý.
 *
 * The sheet's end of it: that the row says what is stored and that a tap stores what he picked.
 * What the stored value then does to the screen is `DarkModeTest`'s and `MainActivity`'s.
 */
@RunWith(AndroidJUnit4::class)
class DarkModeSettingTest {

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

    @Test fun theSheetShowsWhatIsStored() {
        openSheet(CalendarSettings(theme = ThemeSettings(darkMode = DarkMode.DARK)))

        rule.onNodeWithTag("settings-dark-mode").performScrollTo()
            .assertTextContains(context.getString(R.string.settings_dark_dark), substring = true)
    }

    @Test fun pickingDarkStoresIt() {
        openSheet()

        rule.onNodeWithTag("settings-dark-mode").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("dark-mode-DARK").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(DarkMode.DARK, settings.current.theme.darkMode)
    }

    /** Systém is the default, and it is a choice he can come back to. */
    @Test fun theDefaultIsTheSystem() {
        openSheet()

        assertEquals(DarkMode.SYSTEM, settings.current.theme.darkMode)
        rule.onNodeWithTag("settings-dark-mode").performScrollTo()
            .assertTextContains(context.getString(R.string.settings_dark_system), substring = true)
    }
}
