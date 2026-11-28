package cz.olda.doday.ui.week

import cz.olda.doday.ui.day.snappedMinute
import cz.olda.doday.ui.free.FreeWindow

/** An hour, in minutes: the grain a band can actually be aimed at. */
private const val HOUR = 60

/**
 * Which minute of the day a point [x] along a band's time track is, or null when it is not on
 * the track.
 *
 * Snapped to the whole hour, not the quarter. A band carries Olda's entire free-time window in a
 * thumb's width — sixteen hours over a few hundred pixels — so a quarter of an hour is half a
 * millimetre, and at that size the finger would be choosing the time rather than him. The time
 * is then his to correct in the sheet, which is what the pickers are for.
 *
 * [trackLeft] and [trackWidth] are passed in because the track does not start at the band's left
 * edge: the weekday label comes first, and it grows with the font.
 */
fun minuteOnBand(x: Float, trackLeft: Float, trackWidth: Float, window: FreeWindow): Int? {
    if (trackWidth <= 0f) return null
    val along = x - trackLeft
    if (along < 0f || along > trackWidth) return null
    val raw = window.startMinute + (along / trackWidth * window.minutes).toInt()
    return snappedMinute(raw, HOUR).coerceIn(window.startMinute, window.endMinute)
}
