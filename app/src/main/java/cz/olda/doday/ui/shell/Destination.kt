package cz.olda.doday.ui.shell

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.ui.graphics.vector.ImageVector
import cz.olda.doday.R

/**
 * The four top-level screens, in the order they sit in the bar.
 *
 * The order is the enum's own, so the bar, the navigation graph and the tests cannot disagree
 * about which tab is third.
 */
enum class Destination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    /** Home: today's summary and one continuous list forward. */
    AGENDA("agenda", R.string.tab_agenda, Icons.Rounded.Today),

    /** Day, Week and Month, behind a switch at the top of the screen. */
    CALENDAR("calendar", R.string.tab_calendar, Icons.Rounded.CalendarMonth),

    /** Dragging Inbox items into the free time of a day. */
    PLAN("plan", R.string.tab_plan, Icons.Rounded.Schedule),

    /** Someday items and the every-week and every-month goals. */
    INBOX("inbox", R.string.tab_inbox, Icons.Rounded.Inbox);

    companion object {
        val start = AGENDA

        fun ofRoute(route: String?): Destination? = entries.firstOrNull { it.route == route }
    }
}
