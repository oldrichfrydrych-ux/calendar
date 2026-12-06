package cz.olda.doday.ui.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.layout.touchTarget
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.FreeWindow
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.unit.IntSize
import cz.olda.doday.ui.motion.EventSurface
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.motion.rowMotion
import cz.olda.doday.ui.shell.Destination
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * How far back and forward the list reaches.
 *
 * Fixed, not grown as Olda scrolls. Growing it from the scroll position fed itself: adding days
 * changes the layout, which fires the listener, which adds days — the device tests hung on it
 * rather than failing, which is how it was caught. Half a year of days is a few hundred rows,
 * nothing to a lazy list, and reading further ahead than that is what Phase 2's Month view is
 * for.
 */
private const val DAYS_BACK = 30L
private const val DAYS_FORWARD = 180L

/**
 * Home: today, tomorrow and onward in one continuous list.
 *
 * Anchored at today, but it reaches backwards too — looking up what happened on Monday is an
 * ordinary thing to want from a calendar. The window is fixed rather than growing as he
 * scrolls: see the constants below.
 */
@Composable
fun AgendaScreen(
    store: CalendarStore,
    choices: CalendarChoices?,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onOpenSettings: () -> Unit = {},
    /** Null when this phone has no task app: then no button is drawn at all. */
    onOpenTasks: (() -> Unit)? = null,
    slim: Boolean = false,
    now: LocalDateTime = LocalDateTime.now(),
    window: FreeWindow = FreeWindow.Default,
    holidays: Map<LocalDate, String> = emptyMap(),
    ghostsOn: (LocalDate) -> List<Ghost> = { emptyList() },
    onAcceptGhost: (Ghost) -> Unit = {},
    onDismissGhost: (Ghost) -> Unit = {},
) {
    val colors = LocalDoDayColors.current

    val from = remember(today) { today.minusDays(DAYS_BACK) }
    val toExclusive = remember(today) { today.plusDays(DAYS_FORWARD) }
    // Seeded from whatever the store already fetched, so Agenda rebuilt after a trip to the
    // event detail has its rows in the first frame and the detail has something to shrink into.
    var instances by remember(from, toExclusive, choices) {
        mutableStateOf(choices?.let { store.cached(from, toExclusive, it) }.orEmpty())
    }

    // Reload when the range changes, when Olda re-ticks a calendar, and when anything on the
    // phone edits one — the provider tells us rather than us asking again and again.
    LaunchedEffect(from, toExclusive, choices) {
        if (choices != null) instances = store.load(from, toExclusive, choices)
    }
    LaunchedEffect(choices) {
        if (choices == null) return@LaunchedEffect
        store.changes().collect { instances = store.load(from, toExclusive, choices) }
    }

    val days = remember(instances, from, toExclusive) { agendaDays(instances, from, toExclusive) }

    val listState = rememberLazyListState()
    val todayIndex = remember(days) { days.indexOfFirst { it.date == today }.coerceAtLeast(0) }
    LaunchedEffect(todayIndex > 0) {
        if (todayIndex > 0 && listState.firstVisibleItemIndex == 0) listState.scrollToItem(todayIndex)
    }

    // Its own background, not the shell's: while one tab slides over another both are on the
    // screen at once, and a screen you can see through shows the other one's words through it.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper)
            .testTag("screen-${Destination.AGENDA.name}"),
    ) {
        // Nothing at all until the answer is in: an empty screen for a moment is honest, and
        // "no calendars are on" when we do not yet know is not.
        if (choices != null && choices.shown.isEmpty()) {
            Text(
                text = stringResource(R.string.no_calendars),
                style = DoDayType.bodySoft,
                color = colors.quietInk,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            )
        } else if (choices != null) {
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            ) {
                items(
                    days, today, store, choices, onOpenEvent, holidays,
                    ghostsOn, onAcceptGhost, onDismissGhost,
                    summary = { day -> daySummary(day, instances, choices, now, window) },
                )
            }
        }

        // Out of the way on the way down, with the bar's labels. It floats over the list, so
        // left where it was it would sit on top of whichever row scrolled under it.
        AnimatedVisibility(
            visible = !slim,
            enter = fadeIn(Motion.quick()) + scaleIn(Motion.move(), initialScale = 0.8f),
            exit = fadeOut(Motion.quick()) + scaleOut(Motion.move(), targetScale = 0.8f),
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // First, so the settings circle keeps the corner Olda's thumb already knows.
                if (onOpenTasks != null) TaskAppButton(onClick = onOpenTasks)
                SettingsButton(onClick = onOpenSettings)
            }
        }
    }
}

/**
 * The way into the Settings sheet, over the top-right of the list.
 *
 * It floats rather than sitting in a bar of its own: Agenda is meant to be the list and nothing
 * else. Its own background keeps it readable when a row scrolls under it.
 */
@Composable
private fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    val description = stringResource(R.string.settings_title)
    Box(
        modifier = modifier
            .testTag("agenda-settings")
            // Reserved outside the circle, never instead of it: the circle is 44 dp of paint and
            // stays 44, and only the box that answers a finger is a thumb wide.
            .touchTarget()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .testTag("agenda-settings-face")
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.card),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = description,
                tint = colors.quietInk,
            )
        }
    }
}

/**
 * The way into the task app, beside the way into Settings.
 *
 * The same circle as [SettingsButton] on purpose: they are two doors out of the same corner, and
 * a second shape there would read as a second kind of thing. Agenda has no top bar to hang either
 * of them in — giving it one would be a layout change, and the mockups still rule the layout.
 *
 * Drawn only when there is a task app to open; the caller passes null otherwise.
 */
@Composable
private fun TaskAppButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    val description = stringResource(R.string.task_app_open)
    Box(
        modifier = modifier
            .testTag("agenda-taskapp")
            .touchTarget()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .testTag("agenda-taskapp-face")
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.card),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Checklist,
                contentDescription = description,
                tint = colors.quietInk,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.items(
    days: List<AgendaDay>,
    today: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    holidays: Map<LocalDate, String>,
    ghostsOn: (LocalDate) -> List<Ghost>,
    onAcceptGhost: (Ghost) -> Unit,
    onDismissGhost: (Ghost) -> Unit,
    summary: (LocalDate) -> DaySummary,
) {
    for (day in days) {
        item(key = "day-${day.date}") {
            // The day slides as a whole when the window shifts; its own height is animated
            // too, because the rows inside it are a Column and not items of their own, so a
            // dismissed suggestion would otherwise close its gap in a single frame.
            Column(
                modifier = rowMotion()
                    .fillMaxWidth()
                    .animateContentSize(Motion.move(IntSize.VisibilityThreshold))
                    .testTag("day-${day.date}"),
            ) {
                DayHeader(day.date, today, holidays[day.date])
                // Today only. The card answers "how is today going", and a list that reaches
                // a month back would otherwise carry thirty answers to a question about one day.
                if (day.date == today) {
                    DaySummaryCard(
                        summary = summary(day.date),
                        colorOf = { store.colorFor(it, choices) },
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                val offers = ghostsOn(day.date)
                if (day.events.isEmpty() && offers.isEmpty()) {
                    EmptyDay()
                } else {
                    // The events and the offers in one order, by the hour they happen at: a
                    // suggestion is only useful where he would read it, between what is
                    // already before and after it.
                    val rows = (day.events.map { it.start to it } + offers.map { it.at to it })
                        .sortedBy { (at, row) ->
                            // All-day events describe the whole day, so they stay on top.
                            if (row is EventInstance && row.allDay) at.toLocalDate().atStartOfDay()
                            else at
                        }
                    for ((_, row) in rows) {
                        when (row) {
                            is EventInstance -> EventRow(
                                instance = row,
                                color = store.colorFor(row, choices),
                                day = day.date,
                                // The day this row is drawn under, not the event's first day:
                                // it is half of the shared element's key, and a multi-day
                                // event has a row under every day it covers.
                                onClick = { onOpenEvent(row, day.date) },
                                surface = EventSurface.AGENDA,
                                modifier = Modifier.testTag("event-${row.eventId}-${day.date}"),
                            )

                            is Ghost -> GhostRow(
                                ghost = row,
                                onAccept = { onAcceptGhost(row) },
                                onDismiss = { onDismissGhost(row) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, today: LocalDate, holiday: String?) {
    val colors = LocalDoDayColors.current
    val relative = when (date) {
        today -> stringResource(R.string.today)
        today.plusDays(1) -> stringResource(R.string.tomorrow)
        else -> null
    }
    Column(modifier = Modifier.padding(top = 20.dp, bottom = 6.dp)) {
        Text(
            text = relative ?: DayFormats.dayHeader(date),
            style = DoDayType.heading,
            color = if (date == today) colors.accentText else colors.ink,
        )
        // The date under a relative word, and the holiday's name after it. Phase 1 hid Google's
        // holiday calendars and left the days unmarked; this is where they say themselves.
        val under = listOfNotNull(DayFormats.dayHeader(date).takeIf { relative != null }, holiday)
        if (under.isNotEmpty()) {
            Text(
                text = under.joinToString(" · "),
                style = DoDayType.small,
                color = colors.quietInk,
            )
        }
    }
}

@Composable
private fun EmptyDay() {
    val colors = LocalDoDayColors.current
    Text(
        text = stringResource(R.string.no_events),
        style = DoDayType.small,
        color = colors.quietInk,
        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
    )
}
