package cz.olda.doday.ui.event

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.layout.touchTarget
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.EventSurface
import cz.olda.doday.ui.motion.eventKey
import cz.olda.doday.ui.motion.fadeWithScreen
import cz.olda.doday.ui.motion.sharedEvent
import cz.olda.doday.ui.layout.ThumbTarget
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.theme.LocalDoDayDarkTheme
import java.time.LocalDate

/**
 * One event, full screen, grown out of the row or capsule that was tapped.
 *
 * Editing opens the same sheet the + button does, grown out of the Upravit button. Deleting
 * arrives with it in this phase: a delete with no undo and no edit beside it is a trap.
 *
 * It loads its own occurrence from the id, the start time and the day, so a notification can
 * open it directly with no list behind it.
 */
@Composable
fun EventDetailScreen(
    eventId: Long,
    beginMillis: Long,
    day: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices?,
    onBack: () -> Unit,
    /**
     * The drawing this screen grew out of, which travels in the route.
     *
     * It is half of the shared element's key, so the capsule pairs with the row that was
     * actually tapped and with nothing else. A detail opened from a notification grew out of
     * nothing and says so with [EventSurface.NONE]: it simply appears.
     */
    surface: EventSurface = EventSurface.NONE,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit = {},
    /** True when the event repeats, so the shell knows to ask which occurrences. */
    onDelete: (Boolean) -> Unit = {},
) {
    val colors = LocalDoDayColors.current
    val dark = LocalDoDayDarkTheme.current

    var instance by remember(eventId, beginMillis) { mutableStateOf<EventInstance?>(null) }
    var loaded by remember(eventId, beginMillis) { mutableStateOf(false) }
    var calendarName by remember(eventId, beginMillis) { mutableStateOf<String?>(null) }

    LaunchedEffect(eventId, beginMillis, day) {
        val found = store.instance(eventId, beginMillis, day)
        instance = found
        loaded = true
        if (found != null) calendarName = store.calendarName(found.calendarId)
    }

    Box(modifier = modifier.fillMaxSize().testTag("screen-detail")) {
        // The backdrop fades on its own rather than travelling with the capsule: what shrinks
        // back into the list is the coloured pill, not a black rectangle with the screen in it.
        Box(modifier = Modifier.fillMaxSize().fadeWithScreen().background(colors.background))

        val event = instance
        when {
            event == null && !loaded -> Unit
            event == null -> Text(
                text = stringResource(R.string.event_missing),
                style = DoDayType.bodySoft,
                color = colors.textSecondary,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
            else -> {
                val color = store.colorFor(event, choices ?: CalendarChoices.none)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    // The coloured surface is the shared element; what is written on it is not.
                    // Going back, the heading fades where it stands and only the colour travels,
                    // shrinking into the capsule in the list.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sharedEvent(eventKey(surface, eventId, beginMillis, day.toEpochDay()))
                            .background(color.capsule(dark)),
                    ) {
                    Column(
                        modifier = Modifier
                            .fadeWithScreen()
                            .padding(start = 20.dp, end = 20.dp, top = 72.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = event.title.ifBlank { stringResource(R.string.event_no_title) },
                            style = DoDayType.title,
                            color = color.onCapsule(dark),
                        )
                        Text(
                            text = whenText(event),
                            style = DoDayType.body,
                            color = color.onCapsule(dark),
                        )
                    }
                    }

                    Column(
                        modifier = Modifier.fadeWithScreen().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        calendarName?.let {
                            Field(stringResource(R.string.detail_calendar), it)
                        }
                        event.location?.takeIf { it.isNotBlank() }?.let {
                            Field(stringResource(R.string.detail_place), it)
                        }
                        event.description?.takeIf { it.isNotBlank() }?.let {
                            Field(stringResource(R.string.detail_notes), it)
                        }
                        if (event.recurring) {
                            Field(stringResource(R.string.detail_repeats), stringResource(R.string.detail_recurring))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            // The sheet grows out of this button, the way it grows out of +.
                            ThumbTarget(tag = "detail-edit", onClick = { onEdit() }) {
                                Text(
                                    text = stringResource(R.string.detail_edit),
                                    style = DoDayType.body,
                                    color = colors.accentText,
                                    modifier = Modifier
                                        .clip(DoDayShape.chip)
                                        .background(colors.accentSoft)
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                )
                            }
                            // Beside the edit, never on its own: a delete with no edit next to
                            // it is a trap, which is why both waited for this phase.
                            ThumbTarget(
                                tag = "detail-delete",
                                onClick = { onDelete(event.recurring) },
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_delete),
                                    style = DoDayType.body,
                                    color = colors.textSecondary,
                                    modifier = Modifier
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        BackButton(
            onBack = onBack,
            modifier = Modifier.fadeWithScreen().padding(start = 12.dp, top = 12.dp),
        )
    }
}

@Composable
private fun Field(label: String, value: String) {
    val colors = LocalDoDayColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = DoDayType.small, color = colors.textSecondary)
        Text(text = value, style = DoDayType.body, color = colors.text)
    }
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    val description = stringResource(R.string.back)
    Box(
        modifier = modifier
            .testTag("detail-back")
            // Outside the circle, not instead of it: 44 dp of paint in 48 dp of room.
            .touchTarget()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .testTag("detail-back-face")
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = Icons.Rounded.ArrowBack, contentDescription = description, tint = colors.text)
        }
    }
}

/** "úterý 1. prosince · 15:00 – 16:30", or the whole day when it has no hours. */
@Composable
private fun whenText(event: EventInstance): String {
    val date = DayFormats.dayHeader(event.start.toLocalDate())
    return if (event.allDay) {
        "$date · ${stringResource(R.string.all_day)}"
    } else {
        "$date · ${DayFormats.timeRange(event.start.toLocalTime(), event.end.toLocalTime())}"
    }
}
