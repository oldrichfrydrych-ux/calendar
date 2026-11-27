package cz.olda.doday.ui.permission

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.runtime.LaunchedEffect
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

/**
 * The two permissions Do-day needs: reading to show a day, writing to change one.
 *
 * Both are asked for together. `WRITE_CALENDAR` has been declared since Phase 0 and never
 * requested, because until Phase 3 the app only read — and since Android 8 holding one
 * permission of a group does not imply the others, only that asking for them is silent. So this
 * second request costs Olda no dialog, and without it the first save throws.
 */
val CALENDAR_PERMISSIONS = arrayOf(
    Manifest.permission.READ_CALENDAR,
    Manifest.permission.WRITE_CALENDAR,
)

/** Whether every permission in [CALENDAR_PERMISSIONS] is held, as [check] reports them. */
fun calendarAccessGranted(check: (String) -> Boolean): Boolean = CALENDAR_PERMISSIONS.all(check)

/**
 * Whether to ask for the missing permission straight away rather than showing the gate.
 *
 * True only when reading is already granted and something else is not: that is the phone of
 * someone who has been using Do-day since before it could write, and Android grants the rest of
 * the group without a dialog. A fresh install holds nothing, and that one gets the screen which
 * explains itself first — asking out of nowhere on first launch is what Phase 1's permission
 * screen exists to avoid.
 */
fun shouldAskSilently(check: (String) -> Boolean): Boolean =
    !calendarAccessGranted(check) && check(Manifest.permission.READ_CALENDAR)

/**
 * Whether Do-day may read the phone's calendars, and how to ask.
 *
 * [throughSettings] is true once Android has stopped showing the dialog, so the screen can say
 * that the way back in is Android's own settings rather than a button that does nothing.
 */
data class CalendarPermissionState(
    val granted: Boolean,
    val request: () -> Unit,
    val throughSettings: Boolean = false,
)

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
    fun check() = calendarAccessGranted { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    var granted by remember { mutableStateOf(check()) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted = check() }

    // The upgrade case: reading was granted before this phase existed, writing was not, and the
    // one it is missing comes without a dialog. Asked once, so a refusal is not asked again.
    var askedSilently by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val silent = shouldAskSilently { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
        if (silent && !askedSilently) {
            askedSilently = true
            launcher.launch(CALENDAR_PERMISSIONS)
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = check()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Android stops showing the dialog after two refusals, and the launcher then returns
    // without ever calling back. The button would simply do nothing and the whole app would be
    // unreachable, so once asking has stopped working the screen offers the settings instead.
    var asked by remember { mutableStateOf(false) }
    val exhausted = asked && !granted

    return CalendarPermissionState(
        granted = granted,
        request = {
            if (exhausted) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } else {
                asked = true
                launcher.launch(CALENDAR_PERMISSIONS)
            }
        },
        throughSettings = exhausted,
    )
}

/** Shown in place of the day until Do-day may read the calendars. */
@Composable
fun CalendarPermissionScreen(
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
    throughSettings: Boolean = false,
) {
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
            text = stringResource(
                if (throughSettings) R.string.permission_body_settings else R.string.permission_body,
            ),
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
            Text(
                stringResource(
                    if (throughSettings) R.string.permission_button_settings
                    else R.string.permission_button,
                ),
                style = DoDayType.body,
            )
        }
    }
}
