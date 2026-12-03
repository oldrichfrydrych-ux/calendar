package cz.olda.doday.ui.motion

import androidx.compose.runtime.staticCompositionLocalOf

/** Something that can make the one small noise this app makes. Android lives behind it. */
interface Clicks {
    fun tick()
}

/** Silence. The default, and what a test that is not about the sound gets. */
object NoClicks : Clicks {
    override fun tick() = Unit
}

/**
 * How the click gets made, for the whole tree.
 *
 * Silent by default on purpose: the real one holds a `Context` and a `SoundPool`, and those
 * belong to the running app rather than to every test that composes a screen. `ProvideClicks`
 * is the one place that turns the sound on, and `ClickSoundTest` pins that it does.
 */
val LocalClicks = staticCompositionLocalOf<Clicks> { NoClicks }

/**
 * A [Clicks] that plays only while the phone's touch sounds are on.
 *
 * `USAGE_ASSISTANCE_SONIFICATION` already buys the right volume stream — silent, vibrate, Do
 * Not Disturb and the system volume all govern a sound played with it. What it does not buy is
 * Android's own "Zvuky při dotyku" switch: that writes `SOUND_EFFECTS_ENABLED`, which only
 * `AudioManager.playSoundEffect` and `View.playSoundEffect` consult. Nothing that plays a
 * sample of its own reads it, so Do-day honours it here instead — which is what lets the app
 * keep its promise of having no switch of its own to get out of step with his.
 *
 * [on] is asked at every tick rather than once, because he can turn the switch off while a
 * finger is still on the grid.
 */
internal class WhenTouchSoundsOn(
    private val on: () -> Boolean,
    private val inner: Clicks,
) : Clicks {
    override fun tick() {
        if (on()) inner.tick()
    }
}
