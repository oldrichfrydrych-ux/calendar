package cz.olda.doday.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.common.FieldGutterGap
import cz.olda.doday.ui.common.FieldIcon
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/** The rule under the name: a hairline at rest, the accent while he is in it. */
private val RuleHeight = 1.5.dp

/**
 * The event's name, as the one big thing on the sheet.
 *
 * A borderless field with a rule under it rather than Material's outlined box: the sheet is
 * white cards and soft capsules, and an outlined rectangle is the one shape `docs/design.md` →
 * Look never asks for. The rule takes the accent while the field has focus, which is the only
 * thing left saying where the cursor is once the box is gone.
 */
@Composable
fun TitleField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    var focused by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.editor_name),
                    style = DoDayType.title,
                    color = colors.quietInk,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = DoDayType.title.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(RuleHeight)
                .background(if (focused) colors.accent else colors.lines),
        )
    }
}

/**
 * A row you type into: the icon in its circle, then the words, and no box at all.
 *
 * Místo and Poznámka were the last two outlined rectangles on the sheet. As rows they line up
 * with every other field, which is the whole point of the gutter.
 */
@Composable
fun InlineField(
    icon: ImageVector,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tag: String,
    singleLine: Boolean = true,
) {
    val colors = LocalDoDayColors.current

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FieldGutterGap),
    ) {
        FieldIcon(icon)
        Box(modifier = Modifier.fillMaxWidth()) {
            if (value.isEmpty()) {
                Text(text = placeholder, style = DoDayType.bodySoft, color = colors.quietInk)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = DoDayType.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.accent),
                singleLine = singleLine,
                modifier = Modifier.fillMaxWidth().testTag(tag),
            )
        }
    }
}

/**
 * A row with a switch at its end.
 *
 * The tag sits on the switch rather than the row, because that is where it sat before and the
 * tests that drive "Celý den" are about the switch, not about the words beside it.
 */
@Composable
fun SwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    val colors = LocalDoDayColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FieldGutterGap),
    ) {
        FieldIcon(icon)
        Text(
            text = label,
            style = DoDayType.bodySoft,
            color = colors.quietInk,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                checkedBorderColor = colors.accent,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}
