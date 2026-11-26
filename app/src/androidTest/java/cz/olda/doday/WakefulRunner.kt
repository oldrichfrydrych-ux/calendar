package cz.olda.doday

import android.os.Bundle
import android.os.PowerManager
import androidx.test.runner.AndroidJUnitRunner

/**
 * The test runner, holding the screen on for as long as the run lasts.
 *
 * A sleeping phone never resumes the activity the Compose rule launches, so the tests fail with
 * "no compose hierarchies found" — 42 of 48 with the screen off. Waking it before the run is not
 * enough: it dozes again part way through and everything after that fails. `svc power stayon`
 * only helps a phone that is charging, and `screen_off_timeout` cannot be put back afterwards,
 * because `settings get` fails when its output is redirected to a file.
 *
 * A wake lock across the whole instrumentation covers every test by construction, on battery or
 * not, and changes no setting of Olda's: the screen stays on while his tests run and goes back
 * to normal the moment they stop.
 */
class WakefulRunner : AndroidJUnitRunner() {

    private var lock: PowerManager.WakeLock? = null

    override fun onStart() {
        // The app under test, not the test APK: instrumentation runs inside the app's process,
        // so WAKE_LOCK is declared in `src/debug` and the lock belongs to that package.
        val power = targetContext.getSystemService(PowerManager::class.java)
        @Suppress("DEPRECATION") // Nothing else keeps the screen on from outside an Activity.
        lock = power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "doday:instrumentation",
        ).apply { acquire(RUN_LIMIT) }
        super.onStart()
    }

    override fun finish(resultCode: Int, results: Bundle) {
        lock?.takeIf { it.isHeld }?.release()
        super.finish(resultCode, results)
    }

    private companion object {
        /** Longer than any run here, and a backstop if the release is ever missed. */
        const val RUN_LIMIT = 10 * 60 * 1000L
    }
}
