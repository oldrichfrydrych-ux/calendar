package cz.olda.doday.ui.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How tall the bar itself is. Read by the shell, which has to keep the tabs clear of it. */
internal val BarHeight = 64.dp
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
    /** Where the + ended up, in root coordinates: its own centre. */
    onPlaced: (Offset) -> Unit = {},
    /** The + picked up: where it was taken from, in root coordinates. */
    onDragStart: (Offset) -> Unit = {},
    /** How far the finger has moved since the last report. */
    onDrag: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    /** The finger lifted without ever moving: put the ghost down and commit nothing. */
    onDragCancel: () -> Unit = {},
) {
    val colors = LocalDoDayColors.current
    val position by animateFloatAsState(
        targetValue = Destination.entries.indexOf(selected).toFloat(),
        animationSpec = Motion.move(),
        label = "tab pill",
    )

    Surface(
        modifier = modifier.testTag("bottom-bar").fillMaxWidth().height(BarHeight),
        shape = DoDayShape.capsule(BarHeight),
        // Near-black in both themes, as the task app's bar is. It was white here until
        // 2 December; the shadow below reads as depth on a dark pill, not as a halo.
        color = colors.bar,
        // Material infers a content colour from the background, and `bar` matches no slot in
        // its scheme, so without this every ripple in the bar would be drawn in the default
        // LocalContentColor — black, at 10% alpha, on a near-black field. No press feedback.
        contentColor = colors.onBar,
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

            AddButton(
                onClick = onAdd,
                enabled = addEnabled,
                onPlaced = onPlaced,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
                onDragCancel = onDragCancel,
            )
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
            .background(colors.barSelectedPill, DoDayShape.capsule(BarHeight - PillInset * 2)),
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
    // Keyed, so a tab can never inherit a neighbour's movement part way through if this list
    // is ever filtered or reordered.
    val flourish = remember(destination) { Animatable(1f) }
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
                // nothing in the tap path waits for an animation.
                onClick()
                scope.launch {
                    // A second tap replays the movement from the beginning: `Animatable`'s own
                    // mutex cancels the one in flight, so nothing queues, and `snapTo` puts the
                    // icon back to the start of the gesture. That is a jump, deliberately —
                    // progress 1 *is* rest, so a replay has to go back to 0, and a tap that
                    // answered with the tail end of the last movement would not read as an
                    // answer at all.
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
        // The progress goes in as a lambda, read during drawing rather than in composition, the
        // same way the pill takes its offset: the Playful spring ticks every frame, and reading
        // it here would recompose the whole tab — label, width, both icons — on each one, at
        // the single busiest moment in the app.
        TabIcon(destination = destination, fill = fill, progress = { flourish.value })
        // The word fades with this tab's own selection and with the room the bar has for
        // words at all, so it is gone before the pill it sits in has finished narrowing.
        val shown = labelAlpha * labelRoom
        if (shown > 0.01f) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = DoDayType.small,
                color = colors.onBar,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(shown),
            )
        }
    }
}

/**
 * The accent circle at the right end; the one thing in the bar that is not a tab.
 *
 * A tap opens the sheet, as it always has. A long press picks the button up: the ghost follows
 * the finger and the sheet opens on wherever it is dropped. The tap stays Material's own
 * `clickable` - role, ripple and all - and the drag is a second detector beside it, which
 * `clickable` leaves alone because it only claims the short press. What that costs is that a
 * long press released without moving arrives as an ordinary drag end rather than a cancel, so
 * the shell has to know whether the + was actually carried anywhere; the alternative, one
 * detector doing both, meant re-implementing the ripple and the semantics by hand.
 */
@Composable
private fun AddButton(
    onClick: () -> Unit,
    enabled: Boolean,
    onPlaced: (Offset) -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val colors = LocalDoDayColors.current
    val description = stringResource(R.string.add)
    val ripple = remember { MutableInteractionSource() }
    // Where the button is on the screen, so the ghost can start under the finger rather than at
    // the top-left corner of the world.
    var inRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .testTag("bottom-bar-add")
            .size(AddButtonSize)
            // Clip first, so the ripple is round like the button instead of square around it.
            .clip(CircleShape)
            // Dimmed and inert until the editor arrives in Phase 3. A button that looks live
            // and does nothing for two phases teaches Olda to distrust the bar.
            .alpha(if (enabled) 1f else 0.4f)
            .background(colors.barAccent)
            .onGloballyPositioned {
                inRoot = it.localToRoot(Offset.Zero)
                onPlaced(inRoot + Offset(it.size.width / 2f, it.size.height / 2f))
            }
            // clickable for the tap, so the ripple and the role are Material's own; the drag is
            // a long press, which `clickable` leaves alone.
            .clickable(
                enabled = enabled,
                interactionSource = ripple,
                // Dark on purpose: barAccent is a pale violet, so a light ripple on it is as
                // invisible as a dark one is on the bar itself.
                indication = ripple(color = colors.onBarAccent),
                role = Role.Button,
                onClick = onClick,
            )
            .pointerInput(enabled, inRoot) {
                if (!enabled) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { at -> onDragStart(inRoot + at) },
                    onDrag = { _, delta -> onDrag(delta) },
                    onDragEnd = onDragEnd,
                    // Not the same thing: a long press that never moved is him changing his
                    // mind, and `detectDragGesturesAfterLongPress` reports that here.
                    onDragCancel = onDragCancel,
                )
            }
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = colors.onBarAccent,
        )
    }
}
