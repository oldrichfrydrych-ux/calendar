package cz.olda.doday.ui.permission

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Whether Do-day may post reminder notifications, and how to ask. */
data class NotificationPermissionState(val granted: Boolean, val request: () -> Unit)

/**
 * Tracks permission to notify, re-reading it whenever Do-day comes back to the foreground.
 *
 * Below Android 13 there is nothing to ask for: notifications are allowed until the user turns
 * them off in settings, and there is no runtime permission to request. Do-day runs from 10, so
 * both cases are real.
 */
@Composable
fun rememberNotificationPermission(): NotificationPermissionState {
    val context = LocalContext.current
    val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun check() = !needsAsking || ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED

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

    return NotificationPermissionState(
        granted = granted,
        request = {
            if (needsAsking) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else granted = true
        },
    )
}
