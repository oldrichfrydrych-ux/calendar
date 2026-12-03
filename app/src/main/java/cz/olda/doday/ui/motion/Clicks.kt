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
