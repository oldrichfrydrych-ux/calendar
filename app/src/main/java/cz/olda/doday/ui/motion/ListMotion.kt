package cz.olda.doday.ui.motion

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.unit.IntOffset

/**
 * A row that slides into place instead of appearing there.
 *
 * `docs/design.md` → Motion: "List changes · rows that appear, disappear or move slide into
 * place". Without it a deleted row is gone between one frame and the next and everything under
 * it is already somewhere else, which reads as the list flinching rather than as one row going.
 *
 * Move for the sliding, because that is a change of place, and Quick for the fading, because
 * that is not. The same two springs as everything else in the app.
 */
@Composable
fun LazyItemScope.rowMotion(): Modifier = Modifier.animateItem(
    fadeInSpec = Motion.quick(),
    placementSpec = Motion.move(IntOffset.VisibilityThreshold),
    fadeOutSpec = Motion.quick(),
)
