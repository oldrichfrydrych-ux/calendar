package cz.olda.doday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cz.olda.doday.ui.theme.DoDayTheme
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Placeholder until Task 6 puts DoDayApp here; it exists so the theme can be seen.
        setContent {
            DoDayTheme {
                val colors = LocalDoDayColors.current
                Box(
                    modifier = Modifier.fillMaxSize().background(colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Do-day", style = DoDayType.title, color = colors.text)
                }
            }
        }
    }
}

// Opening the tapped event from a reminder notification lived here, on the deleted
// CalendarViewModel. ReminderNotifications still sends MainActivity the EXTRA_EVENT_ID,
// EXTRA_BEGIN and EXTRA_ALL_DAY extras; the handling comes back with event detail in Phase 1.
