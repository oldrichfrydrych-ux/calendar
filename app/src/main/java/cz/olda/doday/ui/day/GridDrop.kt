package cz.olda.doday.ui.day

/** Minutes in a day, which is where the grid stops. */
private const val MINUTES_IN_A_DAY = 24 * 60

/**
 * Which minute of the day a point [y] pixels down the grid is, or null when it is not on the
 * grid at all.
 *
 * The one piece of arithmetic between a finger and an event at the wrong time, so it is pure and
 * tested in pixels. Snapped with [snappedMinute], the same rounding the resize drag uses, and
 * never so late in the day that an event could not start there.
 */
fun minuteAtY(y: Float, hourPx: Float, step: Int = SNAP_MINUTES): Int? {
    if (y < 0f || hourPx <= 0f) return null
    val raw = (y / hourPx * 60f).toInt()
    if (raw >= MINUTES_IN_A_DAY) return null
    return snappedMinute(raw, step).coerceAtMost(MINUTES_IN_A_DAY - step)
}
