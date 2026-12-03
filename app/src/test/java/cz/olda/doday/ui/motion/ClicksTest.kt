package cz.olda.doday.ui.motion

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The gate in front of the click, tested without a phone.
 *
 * `USAGE_ASSISTANCE_SONIFICATION` buys the right volume stream — silent, vibrate, Do Not
 * Disturb and the system volume all govern a sound played with it. What it does **not** buy is
 * Android's "Zvuky při dotyku" switch: that writes `SOUND_EFFECTS_ENABLED`, which only
 * `AudioManager.playSoundEffect` and `View.playSoundEffect` consult — no `SoundPool`,
 * `AudioTrack` or `MediaPlayer` reads it. So Do-day has to honour it itself, and this is where
 * that decision lives.
 */
class ClicksTest {

    private class Heard : Clicks {
        var count = 0
        override fun tick() {
            count++
        }
    }

    private class Felt : HapticFeedback {
        val asked = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            asked += hapticFeedbackType
        }
    }

    @Test fun itClicksWhileTheSettingIsOn() {
        val heard = Heard()

        WhenTouchSoundsOn({ true }, heard).tick()

        assertEquals(1, heard.count)
    }

    @Test fun itSaysNothingWhileTheSettingIsOff() {
        val heard = Heard()

        WhenTouchSoundsOn({ false }, heard).tick()

        assertEquals(0, heard.count)
    }

    /** Asked at each tick, not once at startup: he can turn the switch off mid-drag. */
    @Test fun itFollowsTheSwitchChangingUnderIt() {
        val heard = Heard()
        var on = true
        val clicks = WhenTouchSoundsOn({ on }, heard)

        clicks.tick()
        on = false
        clicks.tick()
        clicks.tick()
        on = true
        clicks.tick()

        assertEquals(2, heard.count)
    }

    /** Haptics lead, sound adds: the vibration is not the sound's to withhold. */
    @Test fun theTickStillVibratesWithTheSoundOff() {
        val felt = Felt()

        step(felt, WhenTouchSoundsOn({ false }, Heard()))

        assertEquals(listOf(Feel.Tick.type()), felt.asked)
    }

    /** And in that order, which is the proposal's first rule. */
    @Test fun theVibrationComesBeforeTheSound() {
        val order = mutableListOf<String>()
        val felt = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                order += "feel"
            }
        }
        val heard = object : Clicks {
            override fun tick() {
                order += "hear"
            }
        }

        step(felt, heard)

        assertEquals(listOf("feel", "hear"), order)
    }
}
