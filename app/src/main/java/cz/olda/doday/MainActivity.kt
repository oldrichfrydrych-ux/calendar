package cz.olda.doday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Placeholder until Task 6 puts DoDayApp here.
        setContent { Text("Do-day") }
    }
}

// Opening the tapped event from a reminder notification lived here, on the deleted
// CalendarViewModel. ReminderNotifications still sends MainActivity the EXTRA_EVENT_ID,
// EXTRA_BEGIN and EXTRA_ALL_DAY extras; the handling comes back with event detail in Phase 1.
