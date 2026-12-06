package cz.olda.doday.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.theme.LocalDoDayColors

/** The gutter's width, and the circle's. Wide enough to read, narrow enough not to be a button. */
val FieldIconSize = 28.dp

/** The space between the circle and the words, shared by every row that has a gutter. */
val FieldGutterGap = 10.dp

/** The glyph inside it. */
private val GlyphSize = 16.dp

/**
 * What a field is about, said in a circle at the start of its row.
 *
 * `docs/design.md` → Look puts icons inside capsules in a circle, and the app does it on the
 * floating buttons and in event rows; the editor was the one screen with no icons at all, and
 * reading it meant reading eleven labels in a column. This is that same shape, soft violet
 * rather than white because the editor's rows lie on a white sheet.
 *
 * A null [icon] draws the room an icon would take and nothing in it. That is the Do row: it
 * shares the question Od already asked, and a second clock beneath the first would be a mark
 * that says nothing while costing a reader a glance.
 *
 * No `contentDescription`: every row that uses this merges its own semantics, so the row already
 * speaks as one node. A description here would have a screen reader say "calendar" before every
 * label that already contains the word.
 */
@Composable
fun FieldIcon(
    icon: ImageVector?,
    fill: Color? = null,
    glyph: Color? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    if (icon == null) {
        Box(modifier = modifier.size(FieldIconSize))
        return
    }
    Box(
        modifier = modifier
            .size(FieldIconSize)
            .clip(CircleShape)
            .background(fill ?: colors.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glyph ?: colors.accent,
            modifier = Modifier.size(GlyphSize),
        )
    }
}
