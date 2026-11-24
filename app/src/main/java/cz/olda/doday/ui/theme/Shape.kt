package cz.olda.doday.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Rounded, friendly, and never rounder than it has to be: `docs/design.md` → Look gives cards and
 * sheets 24 dp, chips 18–22, and capsules a radius of half their height capped at 24.
 */
object DoDayShape {
    val card = RoundedCornerShape(24.dp)
    val sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
    val chip = RoundedCornerShape(20.dp)
    val row = RoundedCornerShape(18.dp)

    /**
     * A capsule of a known height: its ends are full half-circles until the thing is taller than
     * 48 dp, past which the radius holds at 24 so a long event capsule does not turn into a pill.
     */
    fun capsule(height: Dp): RoundedCornerShape =
        RoundedCornerShape(minOf(height / 2, 24.dp))
}

/** The Material 3 slots, so untouched components round the same way. */
val DoDayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = DoDayShape.chip,
    large = DoDayShape.card,
    extraLarge = RoundedCornerShape(28.dp),
)
