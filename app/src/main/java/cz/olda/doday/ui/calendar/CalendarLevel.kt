package cz.olda.doday.ui.calendar

import androidx.annotation.StringRes
import cz.olda.doday.R

/**
 * The three ways Kalendář shows time, from closest to furthest.
 *
 * Three states of one screen rather than three destinations: the tab is `Destination.CALENDAR`
 * whichever is showing, so Phase 1's back behaviour — back from any tab returns to Agenda, and
 * the stack never grows past two — keeps holding.
 */
enum class CalendarLevel(@param:StringRes val labelRes: Int) {
    DEN(R.string.level_day),
    TYDEN(R.string.level_week),
    MESIC(R.string.level_month),
}
