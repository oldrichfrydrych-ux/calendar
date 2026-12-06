package cz.olda.doday.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.quickadd.quickAddStyles
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/** The glyph that marks the line as the clever one. */
private val SparkSize = 18.dp

/**
 * The sentence you type, and what the app made of it.
 *
 * A soft violet capsule rather than a field: it is not a value to set like the rows beneath it,
 * it is a thing to say, and the shape is the app's own way of marking something the app did
 * rather than something he filled in. Only shown when making an event — on an edit the line
 * would re-read fields from a sentence he never typed.
 *
 * The chips under it keep the tap that gives a word back: inside an editable line a tap belongs
 * to the cursor, and taking that away to strip a recognition would cost more than it gave. A
 * `VisualTransformation` changes only what is painted, so the text the field holds — and the
 * offsets every keystroke is measured in — are untouched.
 */
@Composable
fun QuickAddLine(
    state: EditorState,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val focus = LocalFocusManager.current
    var seen by remember { mutableStateOf(emptySet<IntRange>()) }
    var popped by remember { mutableStateOf(emptySet<IntRange>()) }
    val pop = remember { Animatable(0f) }

    LaunchedEffect(state.spans) {
        val claimed = state.spans.map { it.range }.toSet()
        val fresh = claimed - seen
        seen = claimed
        if (fresh.isNotEmpty()) {
            // Only the words that have just arrived, and only to 106 %: a line being typed
            // changes its mind often, and everything popping at once on every keystroke would
            // be a line that will not sit still.
            popped = fresh
            pop.snapTo(0f)
            pop.animateTo(1f, Motion.playful())
            pop.animateTo(0f, Motion.quick())
            popped = emptySet()
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(DoDayShape.chip)
                .background(colors.accentSoft)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(SparkSize),
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                if (state.line.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_line_hint),
                        style = DoDayType.bodySoft,
                        color = colors.accentText,
                    )
                }
                BasicTextField(
                    value = state.line,
                    onValueChange = { state.retype(it) },
                    textStyle = DoDayType.body.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    visualTransformation = { typed ->
                        TransformedText(
                            quickAddStyles(typed.text, state.spans, colors.accent, popped, pop.value),
                            OffsetMapping.Identity,
                        )
                    },
                    // Done puts the keyboard away, which is what the line is for: one sentence
                    // and then the fields. Without it the keyboard sits over half the sheet,
                    // including the pickers.
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("editor-line"),
                )
            }
        }

        if (state.spans.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.spans.forEach { span ->
                    UnderstoodChip(
                        text = state.line.substring(span.range),
                        kind = span.kind.name,
                        onTakeBack = { state.unrecognise(span) },
                    )
                }
            }
        }
    }
}

/** One thing the line gave up: the words, and a tap to take them back. */
@Composable
private fun UnderstoodChip(text: String, kind: String, onTakeBack: () -> Unit) {
    val colors = LocalDoDayColors.current
    Text(
        text = text,
        style = DoDayType.small,
        color = colors.accentText,
        modifier = Modifier
            .testTag("chip-$kind")
            .clip(DoDayShape.chip)
            .background(colors.accentSoft)
            .clickable(role = Role.Button, onClick = onTakeBack)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
