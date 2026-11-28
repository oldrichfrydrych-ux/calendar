package cz.olda.doday.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.EditScope
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/**
 * Which occurrences of a repeating event this change touches.
 *
 * Olda's decision, and the spine of this phase: a repeating event never changes without being
 * asked about. "Just this one" is chosen already, because it is both the commonest answer and
 * the least destructive — a wrong tap there costs one Tuesday, a wrong tap on "all" costs the
 * year.
 *
 * It appears for an edit, for a delete, and for a drag in Den, which is why it lives on its own
 * rather than inside the sheet.
 */
@Composable
fun ScopeDialog(
    visible: Boolean,
    onPick: (EditScope) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.scope_title),
    /** Which answers this change can actually have; all three unless something rules one out. */
    scopes: List<EditScope> = EditScope.entries,
    /** Why an answer is missing, when one is. */
    note: String? = null,
) {
    if (!visible) return
    val colors = LocalDoDayColors.current
    // The first one offered: the commonest answer, and the least destructive of those left.
    var chosen by remember(scopes) { mutableStateOf(scopes.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("scope-dialog"),
        title = { Text(text = title, style = DoDayType.body, color = colors.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (note != null) {
                    Text(
                        text = note,
                        style = DoDayType.small,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                if (EditScope.OCCURRENCE in scopes) {
                    Choice(EditScope.OCCURRENCE, R.string.scope_occurrence, chosen) { chosen = it }
                }
                if (EditScope.THIS_AND_FOLLOWING in scopes) {
                    Choice(EditScope.THIS_AND_FOLLOWING, R.string.scope_following, chosen) { chosen = it }
                }
                if (EditScope.ALL in scopes) {
                    Choice(EditScope.ALL, R.string.scope_all, chosen) { chosen = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(chosen) }, modifier = Modifier.testTag("scope-confirm")) {
                Text(stringResource(R.string.scope_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("scope-cancel")) {
                Text(stringResource(R.string.scope_cancel))
            }
        },
    )
}

@Composable
private fun Choice(
    scope: EditScope,
    labelRes: Int,
    chosen: EditScope,
    onPick: (EditScope) -> Unit,
) {
    val colors = LocalDoDayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scope-${scope.name}")
            .selectable(
                selected = scope == chosen,
                role = Role.RadioButton,
                onClick = { onPick(scope) },
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = scope == chosen, onClick = null)
        Text(
            text = stringResource(labelRes),
            style = DoDayType.bodySoft,
            color = colors.text,
            modifier = Modifier.padding(start = 8.dp).clickable { onPick(scope) },
        )
    }
}
