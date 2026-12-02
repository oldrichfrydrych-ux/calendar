package cz.olda.doday.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Rounded, friendly, and never rounder than it has to be: `docs/design.md` → Look gives cards and
 * sheets 22 dp, chips 18–22, and capsules a radius of half their height capped at 24.
 *
 * 22 rather than 24 because that is the task app's own largest corner, and the two apps now draw
 * the same five figures (`docs/superpowers/specs/2026-12-02-sibling-look-design.md`).
 */
object DoDayShape {
    val card = RoundedCornerShape(22.dp)
    val sheet = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
    val chip = RoundedCornerShape(20.dp)
    val row = RoundedCornerShape(18.dp)

    /**
     * A capsule of a known height: its ends are full half-circles until the thing is taller than
     * 48 dp, past which the radius holds at 24 so a long event capsule does not turn into a pill.
     */
    fun capsule(height: Dp): RoundedCornerShape =
        RoundedCornerShape(minOf(height / 2, 24.dp))
}

/**
 * The Material 3 slots, so untouched components round the same way: the task app's own scale,
 * 8 / 12 / 16 / 20 / 22.
 *
 * `extraLarge` is the one that shows most, because a bottom sheet's top corners come from it. At
 * 28 — Material's default — the quick-add sheet was rounder than every card behind it.
 *
 * Written as figures rather than as `DoDayShape.chip` and `.card`, so that the Material scale and
 * Do-day's own shapes can be read, and changed, without one silently moving the other.
 */
val DoDayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(22.dp),
)
