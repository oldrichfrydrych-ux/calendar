package cz.olda.doday.ui.motion

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cz.olda.doday.R

/** As quiet as it goes: the tick in the fingers leads, and this only adds to it. */
private const val VOLUME = 0.35f

/**
 * Played as what it is: a touch sound.
 *
 * `USAGE_ASSISTANCE_SONIFICATION` is the whole of respecting the phone. It is the usage
 * Android's own touch-sounds setting silences, and the one silent and Do Not Disturb already
 * govern — so Do-day needs no switch of its own to get out of step with his.
 */
internal fun clickAttributes(): AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/**
 * One short sample in a `SoundPool`, which is the only player that can keep up with a drag.
 *
 * A `MediaPlayer` per tick would allocate and decode inside the gesture; a pool decodes once at
 * the start and plays from memory. Two streams rather than one, so a fast drag overlaps the tail
 * of the last click instead of dropping the next one.
 */
internal class AndroidClicks(context: Context) : Clicks {

    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(clickAttributes())
        .build()

    /** False until the pool reports the sample decoded: playing before that makes no sound. */
    @Volatile
    var ready = false
        private set

    
    @Volatile
    private var released = false

    private val sound: Int

    init {
        // Set before the load, not after: a sample this small can finish decoding first, and a
        // listener attached afterwards would never hear about it.
        pool.setOnLoadCompleteListener { _, _, status -> if (status == 0) ready = true }
        sound = pool.load(context, R.raw.tik, 1)
    }

    override fun tick() {
        if (ready && !released) pool.play(sound, VOLUME, VOLUME, 1, 0, 1f)
    }

    /** Harmless twice: a composition can leave more than once, and a pool cannot. */
    fun release() {
        if (released) return
        released = true
        pool.release()
    }
}

/** The app's own clicks, released when the composition goes. */
@Composable
fun ProvideClicks(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val pool = remember(context) { AndroidClicks(context) }
    val touch = remember(context) { TouchSounds(context.contentResolver) }
    val clicks = remember(pool, touch) { WhenTouchSoundsOn({ touch.on }, pool) }
    DisposableEffect(pool, touch) {
        onDispose {
            pool.release()
            touch.stop()
        }
    }
    CompositionLocalProvider(LocalClicks provides clicks, content = content)
}

/**
 * The phone's "Zvuky při dotyku", watched rather than read in the gesture.
 *
 * `Settings.System.getInt` is a binder call, and a drag asks about the sound every fifteen
 * minutes of grid it crosses. So the answer is read once and kept current by an observer, and
 * [on] is a field rather than a call to Android.
 */
internal class TouchSounds(private val resolver: ContentResolver) {

    @Volatile
    var on: Boolean = read()
        private set

    private val watching = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            on = read()
        }
    }

    init {
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.SOUND_EFFECTS_ENABLED),
            false,
            watching,
        )
    }

    /** Harmless twice, as `release` is: a composition can leave more than once. */
    fun stop() = resolver.unregisterContentObserver(watching)

    /** On unless he has turned it off: a phone that has never been asked makes touch sounds. */
    private fun read(): Boolean =
        Settings.System.getInt(resolver, Settings.System.SOUND_EFFECTS_ENABLED, 1) != 0
}
