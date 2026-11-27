package cz.olda.doday.ui.shell

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Today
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
 *
 * Each tab carries two drawings of its icon and one movement. The two drawings are Material's
 * own way of saying which tab is live — outlined at rest, filled when chosen — so selection
 * does not depend on the pill behind the icon. The movement is what the icon does when a finger
 * lands on it, and the four are deliberately different: see [TabFlourish].
 */
enum class Destination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    val iconSelected: ImageVector,
    val flourish: TabFlourish,
) {
    /** Home: today's summary and one continuous list forward. */
    AGENDA(
        route = "agenda",
        labelRes = R.string.tab_agenda,
        icon = Icons.Outlined.Today,
        iconSelected = Icons.Rounded.Today,
        flourish = TabFlourish.PAGE_TURN,
    ),

    /** Day, Week and Month, behind a switch at the top of the screen. */
    CALENDAR(
        route = "calendar",
        labelRes = R.string.tab_calendar,
        icon = Icons.Outlined.CalendarMonth,
        iconSelected = Icons.Rounded.CalendarMonth,
        flourish = TabFlourish.SETTLE,
    ),

    /** Dragging Inbox items into the free time of a day. */
    PLAN(
        route = "plan",
        labelRes = R.string.tab_plan,
        icon = Icons.Outlined.Schedule,
        iconSelected = Icons.Rounded.Schedule,
        flourish = TabFlourish.SWEEP,
    ),

    /** Someday items and the every-week and every-month goals. */
    INBOX(
        route = "inbox",
        labelRes = R.string.tab_inbox,
        icon = Icons.Outlined.Inbox,
        iconSelected = Icons.Rounded.Inbox,
        flourish = TabFlourish.LIFT,
    );

    companion object {
        val start = AGENDA

        fun ofRoute(route: String?): Destination? = entries.firstOrNull { it.route == route }
    }
}
