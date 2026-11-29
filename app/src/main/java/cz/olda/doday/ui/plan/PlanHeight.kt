package cz.olda.doday.ui.plan

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.free.FreeWindow

/**
 * The smallest hour a thumb can comfortably mean: a quarter of it is seven dp.
 *
 * Not a floor. A window wide enough to go under it is drawn smaller anyway, because the
 * alternative is hours that are off the screen — and an hour off the screen cannot be aimed at
 * at all, while a small one can. What a finger aims at is a free stretch's outline rather than a
 * single hour, and the drop snaps to the quarter once it lands, so aiming survives a cramped day
 * in a way it does not survive a clipped one.
 *
 * It stands as the answer for a window with no hours in it, and as the number to compare against
 * when wondering whether a day has become too tight to plan on.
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
 * So the window always divides the room it has, with no floor under it. There used to be one, and
 * because nothing here scrolls it did not hold the hours back — it pushed them off the bottom of
 * the screen, where they were drawn and measured but never seen and never droppable. Sixteen
 * hours at 28 dp is 448, which is more than a phone has at the largest display size: his own
 * window, on his own phone, with his own eyesight setting. That was the bug, and it was quiet.
 */
fun planHourHeight(available: Dp, window: FreeWindow): Dp {
    val hours = window.minutes / 60
    if (hours <= 0) return PlanMinHourHeight
    return available / hours
}
