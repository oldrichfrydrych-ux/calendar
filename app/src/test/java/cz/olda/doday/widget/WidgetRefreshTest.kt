package cz.olda.doday.widget

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DarkMode
import cz.olda.doday.data.ThemeSettings
import cz.olda.doday.ui.free.freeWindowOf
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Which settings changes the home screen has to be told about.
 *
 * Nothing in the app ever poked the widget: its only reason to redraw was the date changing, so
 * a setting he changed in Nastavení reached every screen at once and left the widget showing
 * yesterday's answer until midnight. This is the list of what it draws from — and the list is
 * short on purpose, because a widget redrawn for every keystroke in the editor is a widget that
 * reads the calendar provider all day.
 */
class WidgetRefreshTest {

    private val plain = CalendarSettings()

    @Test fun aDarkModeChangeReachesTheWidget() {
        val after = plain.copy(theme = ThemeSettings(darkMode = DarkMode.DARK))
        assertTrue(widgetNeedsRefresh(plain, after))
    }

    @Test fun soDoesTickingACalendar() {
        val after = plain.copy(
            calendarChoices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
        )
        assertTrue(widgetNeedsRefresh(plain, after))
    }

    @Test fun soDoesSettingUpTheCalendarsForTheFirstTime() {
        assertTrue(widgetNeedsRefresh(plain, plain.copy(calendarsConfigured = true)))
    }

    @Test fun soDoesChangingWhichCountrysHolidaysAreRed() {
        assertTrue(widgetNeedsRefresh(plain, plain.copy(holidayCountries = setOf("SK"))))
    }

    /** Dnes draws its whole bar across the free window, so moving it moves everything. */
    @Test fun soDoesMovingTheFreeWindow() {
        assertTrue(widgetNeedsRefresh(plain, plain.copy(freeWindow = freeWindowOf(5, 23))))
    }

    @Test fun aChangeTheWidgetCannotSeeDoesNot() {
        assertFalse(widgetNeedsRefresh(plain, plain.copy(defaultReminderMinutes = 30)))
    }

    @Test fun andNeitherDoesSavingTheSameThingTwice() {
        assertFalse(widgetNeedsRefresh(plain, plain))
    }
}
