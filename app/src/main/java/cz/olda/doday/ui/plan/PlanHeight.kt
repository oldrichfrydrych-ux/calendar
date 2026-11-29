package cz.olda.doday.ui.plan

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.free.FreeWindow

/**
 * The shortest an hour may be drawn and still be honest to drop on.
 *
 * A quarter of an hour is a quarter of this, and seven dp is about as small a target as a thumb
 * can mean. Below it the timeline scrolls rather than squeezing further.
 */
val PlanMinHourHeight: Dp = 28.dp

/**
 * How tall one hour is on Plán, so that Olda's whole free window fits [available].
 *
 * Not Den's fixed 64 dp. Olda's call on 29 November was that Plán shows the window whole and
 * never scrolls: the day he can see is the day he can plan into, and the hours on screen are
 * exactly the hours `planGaps` will offer. With sixteen hours and a phone's worth of space that
 * lands near 38 dp, which is what the approved mockup draws.
 *
 * [PlanMinHourHeight] is the floor, for a window of twenty-three hours or a very small screen.
 * Below it the hours would be too small to aim at, so the timeline scrolls instead — the
 * documented fallback, not the normal case.
 */
fun planHourHeight(available: Dp, window: FreeWindow): Dp {
    val hours = window.minutes / 60
    if (hours <= 0) return PlanMinHourHeight
    return maxOf(available / hours, PlanMinHourHeight)
}
