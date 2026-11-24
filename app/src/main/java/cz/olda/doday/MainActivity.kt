package cz.olda.doday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.DoDayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            // The bars are transparent, so their icons have to contrast with the app's own
            // background rather than with whatever the system assumed at launch.
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            DoDayTheme(darkTheme = dark) { DoDayApp() }
        }
    }
}

// Opening the tapped event from a reminder notification lived here, on the deleted
// CalendarViewModel. ReminderNotifications still sends MainActivity the EXTRA_EVENT_ID,
// EXTRA_BEGIN and EXTRA_ALL_DAY extras; the handling comes back with event detail in Phase 1.
