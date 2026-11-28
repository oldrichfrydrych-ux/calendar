package cz.olda.doday.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/**
 * A row saying what something is set to, which opens a short list of what else it could be.
 *
 * The one shape in Do-day for choosing one of a few things. The editor sheet had it first; the
 * Settings sheet asks the same question about four more settings, and two sheets with two
 * nearly-identical rows is how they come to look slightly different from each other.
 */
@Composable
fun Picked(
    label: String,
    value: String,
    tag: String,
    open: Boolean,
    onOpen: () -> Unit,
    choices: @Composable () -> Unit,
) {
    val colors = LocalDoDayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clip(DoDayShape.row)
            .clickable(role = Role.Button, onClick = onOpen)
            // Merged on purpose: the row is the thing a finger hits and the thing a test asks
            // what it says, and a row that does not merge gives up its children's words.
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = DoDayType.bodySoft,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = DoDayType.body, color = colors.text)
    }
    if (open) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { choices() }
    }
}

/** One of the things [Picked] offers. */
@Composable
fun Choice(text: String, tag: String, onPick: () -> Unit) {
    val colors = LocalDoDayColors.current
    Text(
        text = text,
        style = DoDayType.bodySoft,
        color = colors.text,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clip(DoDayShape.row)
            .clickable(role = Role.Button, onClick = onPick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
