package cz.olda.doday.ui.motion

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the phone wants animations at all, following Android's animator duration scale, which
 * Accessibility → "Remove animations" and Developer options both write to.
 *
 * Compose already ends every animation on the next frame when the scale is zero, so ordinary
 * transitions need no help from this. It is for the things that would misbehave rather than
 * simply finish early: anything that repeats forever, such as a pulse, and anything whose
 * behaviour, not just its speed, should differ.
 *
 * The value is live. Olda turns the setting on in system settings and comes back to an app that
 * was never destroyed, so reading it once at startup would be wrong exactly when it matters.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var enabled by remember(resolver) { mutableStateOf(animationsEnabled(durationScale(resolver))) }

    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = animationsEnabled(durationScale(resolver))
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }

    return enabled
}

/**
 * Only a scale of exactly zero means off. Developer options' 0.5x and 10x are still animation,
 * merely faster or slower, and must not be read as a request for none.
 */
internal fun animationsEnabled(durationScale: Float): Boolean = durationScale != 0f

/** Defaults to 1, the normal scale, when the setting has never been written. */
private fun durationScale(resolver: ContentResolver): Float =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
