package cz.olda.doday.ui.shell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private val BarHeight = 64.dp
private val PillInset = 8.dp
private val AddButtonSize = 48.dp

/** An unchosen tab is only its icon; the chosen one has to hold a word beside it. */
private val NarrowTab = 52.dp

/**
 * Past this text size the labels come off altogether.
 *
 * At twice the normal size "Kalendář" no longer fits the pill and renders as "Kale...", which
 * tells the reader less than the icon does. Dropping the word is the honest answer; capping how
 * far it scales would not be, since someone who asked for text that large meant it.
 */
private const val MaxLabelFontScale = 1.5f

/**
 * The floating bar: four tabs, then the add button.
 *
 * The chosen tab is wider than the others, because equal quarters cannot hold a label beside an
 * icon: they ellipsize even at the default font size. So the tabs share the room by how close
 * each is to being chosen, and the pill behind them slides on an offset lambda, not a padding.
 *
 * The offset works out to the simplest thing it could be. Whenever tab i is the chosen one,
 * every tab before it is narrow, so the pill always sits at i narrow widths from the left: at
 * rest and mid-slide alike, its place is the animated index times a narrow tab.
 */
@Composable
fun FloatingBar(
    selected: Destination,
    onSelect: (Destination) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current
    val position by animateFloatAsState(
        targetValue = Destination.entries.indexOf(selected).toFloat(),
        animationSpec = Motion.move(),
        label = "tab pill",
    )

    Surface(
        modifier = modifier.fillMaxWidth().height(BarHeight),
        shape = DoDayShape.capsule(BarHeight),
        // White in the light theme, as the mockups have it. In the dark theme white is not an
        // option and the background is not either, or the bar would be a shadow with nothing
        // inside it, so there the bar takes the raised surface tone.
        color = if (dark) colors.surface else colors.background,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = PillInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val tabs = Destination.entries
                val labelled = LocalDensity.current.fontScale <= MaxLabelFontScale
                // With no labels to make room for, the tabs go back to equal shares and the
                // arithmetic below quietly collapses: every tab is narrow, so nothing widens.
                val narrow = if (labelled) NarrowTab else maxWidth / tabs.size
                val wide = if (labelled) {
                    (maxWidth - narrow * (tabs.size - 1)).coerceAtLeast(narrow)
                } else {
                    narrow
                }
                val narrowPx = with(LocalDensity.current) { narrow.toPx() }

                SelectedPill(width = wide, offsetPx = { (position * narrowPx).roundToInt() })

                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    tabs.forEachIndexed { index, destination ->
                        // 1 for the chosen tab, 0 for any tab a whole step away, and the values
                        // in between while the choice is moving from one to the next.
                        val share = (1f - abs(position - index)).coerceIn(0f, 1f)
                        Tab(
                            destination = destination,
                            selected = destination == selected,
                            labelAlpha = if (labelled) share else 0f,
                            onClick = { onSelect(destination) },
                            modifier = Modifier
                                .width(narrow + (wide - narrow) * share)
                                .fillMaxHeight(),
                        )
                    }
                }
            }

            AddButton(onClick = onAdd)
        }
    }
}

/** The accent-soft pill behind the chosen tab; the only thing in the bar that carries the motion. */
@Composable
private fun SelectedPill(width: Dp, offsetPx: () -> Int) {
    val colors = LocalDoDayColors.current
    Box(
        modifier = Modifier
            .offset { IntOffset(offsetPx(), 0) }
            .padding(vertical = PillInset)
            .width(width)
            .fillMaxHeight()
            .background(colors.accentSoft, DoDayShape.capsule(BarHeight - PillInset * 2)),
    )
}

/**
 * Icon always, label only while the tab is chosen or on its way to being chosen.
 *
 * The label fades with Quick while the pill travels on Move, so the word has arrived by the time
 * the pill stops rather than trailing after it.
 */
@Composable
private fun Tab(
    destination: Destination,
    selected: Boolean,
    labelAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val label = stringResource(destination.labelRes)

    Row(
        modifier = modifier
            .testTag("tab-" + destination.name)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            // One node for the whole tab, so a screen reader says the label, the role and the
            // state together rather than reading the icon and the label one after the other.
            .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = null,
            tint = if (selected) colors.accentText else colors.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        if (labelAlpha > 0.01f) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = DoDayType.small,
                color = colors.accentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(labelAlpha),
            )
        }
    }
}

/** The accent circle at the right end; the one thing in the bar that is not a tab. */
@Composable
private fun AddButton(onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    val description = stringResource(R.string.add)
    Box(
        modifier = Modifier
            .size(AddButtonSize)
            .background(colors.accent, CircleShape)
            .selectable(selected = false, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = colors.onAccent,
        )
    }
}
