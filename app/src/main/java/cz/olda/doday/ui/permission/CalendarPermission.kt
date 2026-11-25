package cz.olda.doday.ui.permission

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import cz.olda.doday.R
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/** Whether Do-day may read the phone's calendars, and how to ask. */
data class CalendarPermissionState(val granted: Boolean, val request: () -> Unit)

/**
 * Tracks calendar access, re-reading it whenever Do-day comes back to the foreground.
 *
 * The re-read is what covers access changing while the app is alive: Olda can be sitting on the
 * permission screen, grant access in Android's settings, and come back — Android does not
 * restart the process for a grant, so without this he would return to the same screen.
 */
@Composable
fun rememberCalendarPermission(): CalendarPermissionState {
    val context = LocalContext.current
    fun check() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
        PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(check()) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted = it }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = check()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    return CalendarPermissionState(
        granted = granted,
        request = { launcher.launch(Manifest.permission.READ_CALENDAR) },
    )
}

/** Shown in place of the day until Do-day may read the calendars. */
@Composable
fun CalendarPermissionScreen(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen-permission")
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.permission_title),
            style = DoDayType.title,
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.permission_body),
            style = DoDayType.bodySoft,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRequest,
            shape = DoDayShape.chip,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
            modifier = Modifier.testTag("permission-button"),
        ) {
            Text(stringResource(R.string.permission_button), style = DoDayType.body)
        }
    }
}
