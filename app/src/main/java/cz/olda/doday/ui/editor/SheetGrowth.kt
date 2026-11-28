package cz.olda.doday.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin

/**
 * Where the editor sheet grows from, as a fraction of its own size.
 *
 * `docs/design.md` has promised since Phase 0 that the sheet "grows out of the + button", and
 * the code has always slid it up from the bottom instead. This is what makes good on it — and
 * on the harder version Olda asked for, growing out of wherever the + was dropped.
 *
 * A fraction outside 0..1 is not a mistake: the + sits in the bar below the sheet's own bottom
 * edge, and a drop high up Den's grid is above its top. Both are origins a scale can turn
 * about, which is exactly why this is a fraction and not a point.
 */
fun growthOrigin(anchor: Offset?, sheet: Rect?): TransformOrigin {
    // Nothing to grow from — opened from the Inbox or from the detail screen — and nothing to
    // measure against before the first time the sheet has been laid out. The bottom middle is
    // the honest default: it is where the sheet has always come from.
    if (anchor == null || sheet == null || sheet.width <= 0f || sheet.height <= 0f) {
        return TransformOrigin(0.5f, 1f)
    }
    return TransformOrigin(
        pivotFractionX = (anchor.x - sheet.left) / sheet.width,
        pivotFractionY = (anchor.y - sheet.top) / sheet.height,
    )
}
