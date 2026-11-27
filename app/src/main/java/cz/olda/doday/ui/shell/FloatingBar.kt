package cz.olda.doday.ui.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val BarHeight = 64.dp
private val PillInset = 8.dp
private val AddButtonSize = 48.dp

/** An unchosen tab is only its icon; the chosen one has to hold a word beside it. */
private val NarrowTab = 52.dp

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
    addEnabled: Boolean,
    modifier: Modifier = Modifier,
    slim: Boolean = false,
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
                // The labels fold away rather than vanishing, so the room they take is a
                // number between the two geometries rather than a choice between them.
                val room by animateFloatAsState(
                    targetValue = if (barShowsLabels(LocalDensity.current.fontScale, slim)) 1f else 0f,
                    animationSpec = Motion.move(),
                    label = "bar labels",
                )
                val geometry = barGeometry(maxWidth, tabs.size, NarrowTab, labelled = false)
                    .towards(barGeometry(maxWidth, tabs.size, NarrowTab, labelled = true), room)
                val narrowPx = with(LocalDensity.current) { geometry.narrow.toPx() }

                SelectedPill(
                    width = geometry.wide,
                    offsetPx = { with(geometry) { narrowPx * position }.roundToInt() },
                )

                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    tabs.forEach { destination ->
                        Tab(
                            destination = destination,
                            selected = destination == selected,
                            labelRoom = room,
                            geometry = geometry,
                            onClick = { onSelect(destination) },
                        )
                    }
                }
            }

            AddButton(onClick = onAdd, enabled = addEnabled)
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
 * Icon always, label only while this tab is the chosen one.
 *
 * Both the width and the label follow *this* tab's own selection, not the pill's travelling
 * position. Deriving them from the position made every tab the pill passed over widen and show
 * its label on the way: tapping Inbox from Agenda flashed "Kalendář" and then "Plán", each for
 * about a tenth of a second, and shuffled the whole row under the finger. The pill still reads
 * the position, and the geometry still holds, because a tab that is never chosen never widens.
 *
 * The width travels on Move with the pill; the label fades on Quick, so the word has arrived by
 * the time the pill stops rather than trailing after it.
 */
@Composable
private fun Tab(
    destination: Destination,
    selected: Boolean,
    labelRoom: Float,
    geometry: BarGeometry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    val label = stringResource(destination.labelRes)
    val chosen = if (selected) 1f else 0f
    val widthShare by animateFloatAsState(chosen, Motion.move(), label = "tab width")
    val labelAlpha by animateFloatAsState(chosen, Motion.quick(), label = "tab label")
    // The fill morph is a state change, so Quick; the icon's own movement is something
    // arriving under a finger, so Playful. Progress 1 is the icon at rest, which is where it
    // starts life and where every tap returns it to.
    val fill by animateFloatAsState(chosen, Motion.quick(), label = "tab fill")
    val flourish = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    Row(
        modifier = modifier
            .width(geometry.widthOf(widthShare))
            .fillMaxHeight()
            .testTag("tab-" + destination.name)
            // Inset and clipped to the pill before anything clickable goes on, so the touch
            // ripple is the pill's own shape. Without the clip it spread over the tab's square
            // bounds and flashed a rectangle behind the rounded highlight. The 48 dp that
            // remains is still a full touch target.
            .padding(vertical = PillInset)
            .clip(DoDayShape.capsule(BarHeight - PillInset * 2))
            .selectable(selected = selected, role = Role.Tab) {
                // The screen changes first and the icon moves after, in its own coroutine, so
                // nothing in the tap path waits for an animation. A second tap restarts the
                // movement from wherever this one has got to rather than queueing behind it,
                // which is what `snapTo` + `animateTo` on a kept `Animatable` gives.
                onClick()
                scope.launch {
                    flourish.snapTo(0f)
                    flourish.animateTo(1f, Motion.playful())
                }
            }
            // One node for the whole tab, so a screen reader says the label, the role and the
            // state together rather than reading the icon and the label one after the other.
            .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabIcon(destination = destination, fill = fill, progress = flourish.value)
        // The word fades with this tab's own selection and with the room the bar has for
        // words at all, so it is gone before the pill it sits in has finished narrowing.
        val shown = labelAlpha * labelRoom
        if (shown > 0.01f) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = DoDayType.small,
                color = colors.accentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(shown),
            )
        }
    }
}

/**
 * The tab's icon: outlined at rest, filled when chosen, and moving in its own way when tapped.
 *
 * Two drawings of the same glyph, stacked and crossfading, because Material says a navigation
 * icon fills when it is the live one and `material-icons-extended` ships both variants. Each is
 * left out of the tree entirely once its share is spent, exactly as the label beside it is:
 * that keeps the semantics clean and lets a test ask which drawing is on screen.
 *
 * One `graphicsLayer` carries whatever [flourishAt] says, so the four icons share this
 * composable and differ only in arithmetic. The pop on the chosen icon rides the same spring,
 * which is why the glyph swells as it arrives rather than afterwards.
 */
@Composable
private fun TabIcon(destination: Destination, fill: Float, progress: Float) {
    val colors = LocalDoDayColors.current
    val transform = flourishAt(destination.flourish, progress)
    val lift = with(LocalDensity.current) { transform.liftDp.dp.toPx() }
    // 1 → 1.12 → 1 across the movement, strongest in the middle, and only on the icon being
    // chosen: an unchosen tab has nothing to celebrate.
    val pop = 1f + 0.12f * fill * (1f - abs(1f - progress).coerceAtMost(1f))

    Box(
        modifier = Modifier
            .size(22.dp)
            .graphicsLayer {
                rotationX = transform.rotationX
                rotationZ = transform.rotationZ
                scaleX = transform.scaleX * pop
                scaleY = transform.scaleY * pop
                translationY = lift
            },
        contentAlignment = Alignment.Center,
    ) {
        if (fill < 0.99f) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("icon-${destination.name}-outlined")
                    .alpha(1f - fill),
            )
        }
        if (fill > 0.01f) {
            Icon(
                imageVector = destination.iconSelected,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("icon-${destination.name}-filled")
                    .alpha(fill),
            )
        }
    }
}

/** The accent circle at the right end; the one thing in the bar that is not a tab. */
@Composable
private fun AddButton(onClick: () -> Unit, enabled: Boolean) {
    val colors = LocalDoDayColors.current
    val description = stringResource(R.string.add)
    Box(
        modifier = Modifier
            .size(AddButtonSize)
            // Clip first, so the ripple is round like the button instead of square around it.
            .clip(CircleShape)
            // Dimmed and inert until the editor arrives in Phase 3. A button that looks live
            // and does nothing for two phases teaches Olda to distrust the bar.
            .alpha(if (enabled) 1f else 0.4f)
            .background(colors.accent)
            // clickable, not selectable: a button has no chosen state, and `selectable` had
            // TalkBack announcing this one as "not selected".
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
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
