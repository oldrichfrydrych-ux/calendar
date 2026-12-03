package cz.olda.doday.ui.motion

import android.media.AudioAttributes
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
 * `USAGE_ASSISTANCE_SONIFICATION` is the whole of "respect the phone": it is what Android's own
 * touch-sounds setting silences, and what silent and Do Not Disturb already govern. Getting it
 * right is Review Focus 1, and it is a value, so it can be asserted rather than listened to.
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

    /** A composition can leave more than once; a `SoundPool` cannot be released twice. */
    @Test fun releasingItTwiceIsHarmless() {
        val clicks = AndroidClicks(context)

        clicks.release()
        clicks.release()

        clicks.tick()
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
