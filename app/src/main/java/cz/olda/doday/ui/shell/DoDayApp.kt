package cz.olda.doday.ui.shell

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.olda.doday.ui.agenda.AgendaScreen
import cz.olda.doday.ui.day.DayScreen
import java.time.LocalDate
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.calendar.rememberCalendarChoices
import cz.olda.doday.ui.calendar.rememberCalendarStore
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.permission.CalendarPermissionScreen
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.permission.rememberCalendarPermission
import cz.olda.doday.ui.theme.LocalDoDayColors

private val BarInset = 16.dp

/**
 * The whole app below the status bar: whichever top-level screen is current, with the floating
 * bar over it.
 *
 * The bar floats above the content rather than sitting under it, as the Option 2 mockups have it,
 * so the content scrolls on behind the bar's shadow.
 */
@Composable
fun DoDayApp(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    permission: CalendarPermissionState = rememberCalendarPermission(),
    store: CalendarStore = rememberCalendarStore(),
) {
    val colors = LocalDoDayColors.current
    val choices by rememberCalendarChoices()
    // Day remembers where Olda left it; tapping Kalendář again brings it home.
    var selectedDay by remember { mutableStateOf(LocalDate.now()) }
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val selected = Destination.ofRoute(currentRoute) ?: Destination.start

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        if (!permission.granted) {
            // The bar stays below this, so the app still looks like itself while it waits.
            CalendarPermissionScreen(onRequest = permission.request)
        } else {
            NavHost(
                navController = navController,
                startDestination = Destination.start.route,
                // Old content leaves quickly; the new one fades in while growing the last 2 %,
                // so the eye reads one screen arriving rather than two trading places.
                enterTransition = { fadeIn(move()) + scaleIn(move(), initialScale = 0.98f) },
                exitTransition = { fadeOut(quick()) },
                popEnterTransition = { fadeIn(move()) + scaleIn(move(), initialScale = 0.98f) },
                popExitTransition = { fadeOut(quick()) },
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(Destination.AGENDA.route) {
                    AgendaScreen(
                        store = store,
                        choices = choices,
                        onOpenEvent = { },
                        // The bar floats over the list, so the last row has to clear it.
                        contentPadding = PaddingValues(bottom = BarInset * 2 + 64.dp),
                    )
                }
                composable(Destination.CALENDAR.route) {
                    DayScreen(
                        store = store,
                        choices = choices,
                        onOpenEvent = { },
                        selectedDay = selectedDay,
                        onDayChange = { selectedDay = it },
                        contentPadding = PaddingValues(bottom = BarInset * 2 + 64.dp),
                    )
                }
                for (destination in Destination.entries - Destination.AGENDA - Destination.CALENDAR) {
                    composable(destination.route) { PlaceholderScreen(destination) }
                }
            }
        }

        FloatingBar(
            selected = selected,
            onSelect = { destination ->
                // A second tap on the tab you are already on brings Day back to today, which
                // matters because the shell restores whichever day was last shown.
                if (destination == selected && destination == Destination.CALENDAR) {
                    selectedDay = LocalDate.now()
                }
                navController.switchTab(destination)
            },
            onAdd = { },
            addEnabled = false,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = BarInset, vertical = BarInset),
        )
    }
}

/**
 * Switch to a top-level tab the way a bottom bar should: one entry per tab at most, the tab's own
 * scroll position restored, and Agenda always underneath.
 *
 * Keeping Agenda on the stack is what makes back from any other tab return to Agenda, and back
 * on Agenda leave the app — which is also what the system's back-to-home preview animates.
 */
private fun NavHostController.switchTab(destination: Destination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun <T> move(): FiniteAnimationSpec<T> = Motion.move()

private fun <T> quick(): FiniteAnimationSpec<T> = Motion.quick()
