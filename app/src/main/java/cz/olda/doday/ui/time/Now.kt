package cz.olda.doday.ui.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * How long until the clock reads a new minute.
 *
 * Waiting a flat minute would drift and leave the now line up to fifty-nine seconds behind the
 * clock; waiting for the turn of the minute keeps it on the minute it claims to be on.
 */
internal fun millisToNextMinute(at: LocalDateTime): Long =
    60_000L - (at.second * 1_000L + at.nano / 1_000_000L)

/**
 * The time, kept current to the minute.
 *
 * Without this the now line sat wherever it was when the screen was first composed, and a phone
 * left on overnight woke with "Dnes" over yesterday: both the date and the time were read once,
 * as default arguments, and never again. `docs/design.md` → Motion asks for a now line that
 * moves to its new minute, which it cannot do if nothing tells it the minute changed.
 */
@Composable
fun rememberNow(): State<LocalDateTime> = produceState(LocalDateTime.now()) {
    while (true) {
        val now = LocalDateTime.now()
        value = now
        delay(millisToNextMinute(now))
    }
}
