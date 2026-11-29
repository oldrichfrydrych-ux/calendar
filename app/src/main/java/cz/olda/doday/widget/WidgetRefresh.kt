package cz.olda.doday.widget

import cz.olda.doday.data.CalendarSettings

/**
 * Whether a settings change is one the home screen can see.
 *
 * The widget draws from four of them and nothing else: which light-or-dark Olda chose, which
 * calendars are ticked, whether they have been set up at all, and whose holidays count as red.
 * Everything else in Nastavení — his reminder default, the free window, where Plán writes — is
 * invisible on a month grid, and redrawing for those would send the widget to the calendar
 * provider every time he touched a switch.
 *
 * Pure on purpose: it is the one part of this that can be tested without a phone.
 */
fun widgetNeedsRefresh(before: CalendarSettings, after: CalendarSettings): Boolean =
    before.theme.darkMode != after.theme.darkMode ||
        before.calendarChoices != after.calendarChoices ||
        before.calendarsConfigured != after.calendarsConfigured ||
        before.holidayCountries != after.holidayCountries
