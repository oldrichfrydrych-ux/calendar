package cz.olda.doday.ui.motion

import android.media.AudioAttributes
import android.provider.Settings
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The one noise this app makes, and the attribute that makes it respect the phone.
 *
 * `USAGE_ASSISTANCE_SONIFICATION` is half of respecting the phone: it puts the click on the
 * system stream, which silent, vibrate, Do Not Disturb and the system volume all govern. The
 * other half is the "Zvuky při dotyku" switch, which no sample player reads and which Do-day
 * therefore honours itself - see `WhenTouchSoundsOn` and `ClicksTest`.
 */
@RunWith(AndroidJUnit4::class)
class ClickSoundTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun theSoundLoads() {
        val clicks = AndroidClicks(context)
        try {
            val deadline = System.currentTimeMillis() + 5_000
            while (!clicks.ready && System.currentTimeMillis() < deadline) Thread.sleep(20)

            assertTrue("the pool never reported tik.ogg decoded", clicks.ready)
        } finally {
            clicks.release()
        }
    }

    @Test fun itPlaysAsATouchSound() {
        assertEquals(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION, clickAttributes().usage)
    }

    /**
     * A composition can leave more than once; a `SoundPool` cannot be released twice.
     *
     * Waiting for the decode first is the point: released before it is ready, `tick` returns at
     * its first condition and `play` on a dead pool is never reached - which is the call the
     * guard exists for.
     */
    @Test fun releasingItTwiceIsHarmless() {
        val clicks = AndroidClicks(context)
        val deadline = System.currentTimeMillis() + 5_000
        while (!clicks.ready && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertTrue("the sample never decoded, so this test proves nothing", clicks.ready)

        clicks.release()
        clicks.release()

        clicks.tick()
    }

    /**
     * The switch Do-day honours itself.
     *
     * `USAGE_ASSISTANCE_SONIFICATION` buys the volume stream, not this: "Zvuky při dotyku"
     * writes `SOUND_EFFECTS_ENABLED`, which only `playSoundEffect` consults. `WhenTouchSoundsOn`
     * is where the decision lives and `ClicksTest` pins it; this is the reading of the setting.
     */
    @Test fun itReadsThePhonesTouchSoundsSetting() {
        val watcher = TouchSounds(context.contentResolver)
        try {
            val system =
                Settings.System.getInt(context.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1)

            assertEquals(system != 0, watcher.on)
        } finally {
            watcher.stop()
        }
    }

    /** Silence is the default, so the one place that turns it on has to be tested. */
    @Test fun theAppProvidesARealOne() {
        var seen: Clicks? = null
        rule.setContent {
            ProvideClicks {
                val here = LocalClicks.current
                SideEffect { seen = here }
            }
        }
        rule.waitForIdle()

        assertNotSame("nothing provided a real Clicks", NoClicks, seen)
    }
}
