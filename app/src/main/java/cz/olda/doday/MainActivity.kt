package cz.olda.doday

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import cz.olda.doday.notify.ReminderEvent
import cz.olda.doday.notify.reminderEvent
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.DoDayTheme

class MainActivity : ComponentActivity() {

    /**
     * The event a tapped reminder asked for, until the shell has opened it.
     *
     * The activity is `singleTask`, so a reminder tapped while Do-day is already running
     * arrives at [onNewIntent] rather than at a fresh [onCreate]. Both feed this.
     */
    private var openEvent by mutableStateOf<ReminderEvent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openEvent = intent?.reminderEvent()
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
            DoDayTheme(darkTheme = dark) {
                DoDayApp(
                    openEvent = openEvent,
                    // Cleared once the shell has navigated, so coming back from the detail
                    // does not reopen it, and a rotation does not either.
                    onEventOpened = { openEvent = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openEvent = intent.reminderEvent()
    }
}
