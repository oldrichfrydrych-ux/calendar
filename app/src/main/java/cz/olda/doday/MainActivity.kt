package cz.olda.doday

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.view.WindowCompat
import cz.olda.doday.data.DarkMode
import cz.olda.doday.data.SettingsStore
import cz.olda.doday.notify.ReminderEvent
import cz.olda.doday.notify.reminderEvent
import cz.olda.doday.ui.calendar.rememberSettings
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.motion.ProvideClicks
import cz.olda.doday.ui.theme.DoDayTheme
import cz.olda.doday.ui.theme.FontChoice
import cz.olda.doday.ui.theme.darkTheme
import cz.olda.doday.widget.opensEditor
import cz.olda.doday.widget.opensTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    /**
     * The event a tapped reminder asked for, until the shell has opened it.
     *
     * The activity is `singleTask`, so a reminder tapped while Do-day is already running
     * arrives at [onNewIntent] rather than at a fresh [onCreate]. Both feed this.
     */
    private var openEvent by mutableStateOf<ReminderEvent?>(null)

    /** The same, for the two things a widget can ask for. */
    private var openEditor by mutableStateOf(false)
    private var openTab by mutableStateOf<Destination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openEvent = intent?.reminderEvent()
        openEditor = intent?.opensEditor() == true
        openTab = intent?.opensTab()
        // The two preferences read before the first frame rather than after it. Everything else
        // can arrive a moment late and only fills a screen in; these are the whole screen, and
        // waiting for the flow would open Do-day light and then turn it dark in front of him —
        // or, while two faces are still being compared, redraw every word one frame in.
        val chosenTheme = runCatching {
            runBlocking { SettingsStore(applicationContext).settings.first().theme }
        }.getOrNull()
        val chosenMode = chosenTheme?.darkMode ?: DarkMode.SYSTEM
        val chosenFace = chosenTheme?.face ?: FontChoice.MANROPE
        setContent {
            // Read here rather than inside the theme: the status-bar icons below are decided
            // by the same answer, and two reads of it could disagree for a frame.
            val settings = rememberSettings()
            val stored by remember(settings) { settings.settings }.collectAsState(initial = null)
            val dark = darkTheme(
                mode = stored?.theme?.darkMode ?: chosenMode,
                systemDark = isSystemInDarkTheme(),
            )
            // The bars are transparent, so their icons have to contrast with the app's own
            // background rather than with whatever the system assumed at launch.
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            DoDayTheme(darkTheme = dark, face = stored?.theme?.face ?: chosenFace) {
                // The one place the quiet click is turned on: below this the tree is silent, so
                // every test that composes a screen stays silent too.
                ProvideClicks {
                    DoDayApp(
                        // Test tags reach UiAutomator as resource ids, which is what lets the
                        // baseline profile's journey find a tab by the same name every device
                        // test calls it. Nothing in the app reads them; it is a window for tools.
                        modifier = Modifier.semantics { testTagsAsResourceId = true },
                        settings = settings,
                        openEvent = openEvent,
                        // Cleared once the shell has navigated, so coming back from the detail
                        // does not reopen it, and a rotation does not either.
                        onEventOpened = { openEvent = null },
                        openEditor = openEditor,
                        onEditorOpened = { openEditor = false },
                        openTab = openTab,
                        onTabOpened = { openTab = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openEvent = intent.reminderEvent()
        openEditor = intent.opensEditor()
        openTab = intent.opensTab()
    }
}
