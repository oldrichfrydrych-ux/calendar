package cz.olda.doday.ui.day

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.shell.Drop
import cz.olda.doday.ui.shell.LocalDropTarget
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.motion.dayKey
import cz.olda.doday.ui.motion.sharedDay
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * How far the pager reaches either way from today.
 *
 * Wider than the year either way the Day screen needs on its own: Měsíc pages twelve months,
 * and the last of those grids runs on into the month after it, about 380 days out. A day the
 * other levels can open and this one cannot is a tap that silently lands on another date.
 */
const val DAYS_EITHER_WAY = 400

/**
 * Which page of the pager shows [date].
 *
 * Days between, not `today.until(date).days`: that returns a `Period`, whose `days` is the
 * day-of-month part. A month out it reads 0, so the pager pulled itself back to today while the
 * week strip still said otherwise — the view showing one day under another day's name.
 */
fun pageOf(today: LocalDate, date: LocalDate): Int =
    (DAYS_EITHER_WAY + ChronoUnit.DAYS.between(today, date)).coerceIn(0L, DAYS_EITHER_WAY * 2L).toInt()

/** The date a page shows; the inverse of [pageOf] inside the pager's reach. */
fun dateOf(today: LocalDate, page: Int): LocalDate = today.plusDays((page - DAYS_EITHER_WAY).toLong())

/**
 * One day on an hour grid, with the week above it and a swipe to the next.
 *
 * The grid covers all twenty-four hours rather than the Week view's working window: an event at
 * seven in the morning must not be invisible because the day is drawn from eight.
 */
@Composable
fun DayScreen(
    store: CalendarStore,
    choices: CalendarChoices?,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    now: LocalTime = LocalTime.now(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    selectedDay: LocalDate = today,
    onDayChange: (LocalDate) -> Unit = {},
    slim: Boolean = false,
    holidays: Map<LocalDate, String> = emptyMap(),
    window: FreeWindow = FreeWindow.Default,
    /** A dragged edge, reported as the event's new end on the day it was dragged. */
    onResize: (EventInstance, LocalDateTime) -> Unit = { _, _ -> },
    /** A long press on the grid, as the instant it was pressed at. */
    onPickTime: (LocalDateTime) -> Unit = {},
    onMove: (EventInstance, LocalDateTime) -> Unit = { _, _ -> },
    ghostsOn: (LocalDate) -> List<Ghost> = { emptyList() },
    onAcceptGhost: (Ghost) -> Unit = {},
    onDismissGhost: (Ghost) -> Unit = {},
) {
    val colors = LocalDoDayColors.current
    val pagerState = rememberPagerState(
        initialPage = pageOf(today, selectedDay),
        pageCount = { DAYS_EITHER_WAY * 2 + 1 },
    )
    val current = dateOf(today, pagerState.currentPage)

    LaunchedEffect(current) { onDayChange(current) }
    LaunchedEffect(selectedDay) {
        val target = pageOf(today, selectedDay)
        if (target != pagerState.currentPage) pagerState.animateScrollToPage(target)
    }

    val week = remember(current) {
        val monday = current.minusDays(((current.dayOfWeek.value - DayFormats.weekStart().value) + 7) % 7L)
        (0L..6L).map { monday.plusDays(it) }
    }

    Column(modifier = modifier.fillMaxSize().testTag("screen-${Destination.CALENDAR.name}")) {
        // On the way down the header and the week tuck away together, the same way the bar
        // gives up its labels: the hours are what Olda is scrolling for, and both are back as
        // soon as he scrolls up again.
        AnimatedVisibility(
            visible = !slim,
            enter = expandVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeIn(Motion.quick()),
            exit = shrinkVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeOut(Motion.quick()),
        ) {
            Column {
                DayHeader(
                    day = current,
                    store = store,
                    choices = choices,
                    today = today,
                    now = now,
                    holiday = holidays[current],
                    window = window,
                    onToday = { onDayChange(today) },
                )
                WeekStrip(
                    week = week,
                    selected = current,
                    today = today,
                    onSelect = { onDayChange(it) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            DayPage(
                day = dateOf(today, page),
                store = store,
                choices = choices,
                now = if (dateOf(today, page) == today) now else null,
                onOpenEvent = onOpenEvent,
                contentPadding = contentPadding,
                onResize = onResize,
                onPickTime = onPickTime,
                onMove = onMove,
                ghostsOn = ghostsOn,
                onAcceptGhost = onAcceptGhost,
                onDismissGhost = onDismissGhost,
                settled = pagerState.settledPage == page,
            )
        }
    }
}

/**
 * The day by name, the month and what is left of it, and the way back to today.
 *
 * The free-hours figure is the same arithmetic the Week and Month headers show, at one day:
 * the window from the clock to its end less what is booked over it. Time that has gone is not
 * free, so the number falls through the day rather than being a property of the date.
 */
@Composable
private fun DayHeader(
    day: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices?,
    today: LocalDate,
    now: LocalTime,
    holiday: String?,
    window: FreeWindow,
    onToday: () -> Unit,
) {
    val colors = LocalDoDayColors.current
    var instances by remember(day, choices) {
        mutableStateOf(choices?.let { store.cached(day, day.plusDays(1), it) }.orEmpty())
    }
    LaunchedEffect(day, choices) {
        if (choices != null) instances = store.load(day, day.plusDays(1), choices)
    }
    // The clock arrives as today's date and the time, rather than being read again here, so the
    // figure cannot disagree with the now line drawn from the same two values.
    val freeHours = remember(instances, day, today, now, window) {
        freeMinutesOn(day, instances, choices ?: CalendarChoices.none, LocalDateTime.of(today, now), window) / 60
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                // The Měsíc cell this day was opened from grows into these two lines.
                .sharedDay(dayKey(day.toEpochDay())),
        ) {
            Text(text = DayFormats.dayTitle(day), style = DoDayType.title, color = colors.text)
            Text(
                text = DayFormats.monthName(day) + " · " +
                    stringResource(R.string.day_free_hours, freeHours),
                style = DoDayType.small,
                color = colors.textSecondary,
            )
            holiday?.let {
                Text(text = it, style = DoDayType.small, color = colors.textSecondary)
            }
        }
        // Only away from today: a pill that takes you where you already are is noise.
        if (day != today) {
            Text(
                text = stringResource(R.string.today_pill),
                style = DoDayType.small,
                color = colors.accentText,
                modifier = Modifier
                    .testTag("day-today")
                    .clip(DoDayShape.chip)
                    .background(colors.accentSoft)
                    .clickable(role = Role.Button, onClick = onToday)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun DayPage(
    day: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices?,
    now: LocalTime?,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    contentPadding: PaddingValues,
    onResize: (EventInstance, LocalDateTime) -> Unit,
    onPickTime: (LocalDateTime) -> Unit,
    onMove: (EventInstance, LocalDateTime) -> Unit,
    ghostsOn: (LocalDate) -> List<Ghost>,
    onAcceptGhost: (Ghost) -> Unit,
    onDismissGhost: (Ghost) -> Unit,
    /** Whether the pager has settled on this page; only that one answers a dropped +. */
    settled: Boolean,
) {
    val colors = LocalDoDayColors.current
    // As in Agenda: what the store already has, so a page swiped back to is drawn at once.
    var instances by remember(day, choices) {
        mutableStateOf(choices?.let { store.cached(day.minusDays(1), day.plusDays(2), it) }.orEmpty())
    }

    LaunchedEffect(day, choices) {
        if (choices != null) instances = store.load(day.minusDays(1), day.plusDays(2), choices)
    }
    LaunchedEffect(day, choices) {
        if (choices == null) return@LaunchedEffect
        store.changes().collect {
            instances = store.load(day.minusDays(1), day.plusDays(2), choices)
        }
    }

    val placed = remember(instances, day) { layoutDay(instances, day) }
    val allDay = remember(instances, day) { allDayOf(instances, day) }

    val scroll = rememberScrollState()
    val hourPx = with(LocalDensity.current) { HourHeight.toPx() }
    LaunchedEffect(day, placed.isEmpty()) {
        // Open where the day is, not at midnight, with an hour above it for context. A day with
        // nothing on it is left at the top, so the "nothing planned" line is the first thing
        // read rather than something scrolled past.
        if (placed.isEmpty()) return@LaunchedEffect
        val minutes = (now ?: placed.first().startMinute.let { LocalTime.of(it / 60, it % 60) })
            .let { it.hour * 60 + it.minute }
        scroll.scrollTo(((minutes - 60).coerceAtLeast(0) / 60f * hourPx).roundToInt())
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(contentPadding)) {
        if (allDay.isNotEmpty()) {
            AllDayStrip(
                events = allDay,
                day = day,
                colorOf = { store.colorFor(it, choices ?: CalendarChoices.none) },
                onOpenEvent = onOpenEvent,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        // Only once we know what he has ticked: "nothing planned" before that is a guess.
        if (choices != null && placed.isEmpty() && allDay.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.no_events),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                )
            }
        }
        // This page answers what a dropped + means, while it is the page on screen. Registered
        // by identity rather than by assignment: the pager keeps the neighbouring days composed
        // and a level change composes Den beside Týden, so a page leaving must not clear a slot
        // it no longer holds — that is how the first drop after a swipe lands on yesterday.
        val target = LocalDropTarget.current
        // This page's own identity rather than its date: Plán registers with the same target,
        // and two screens showing the same day would otherwise be one owner.
        val owner = remember { Any() }
        // Two different things, and conflating them cost twelve hours. `boundsInRoot` is
        // *clipped*: inside a scroll its top is the top of the visible viewport, not the grid's
        // own midnight. So the rectangle says what can be hit, and the unclipped position says
        // what time a point is.
        var gridSeen by remember { mutableStateOf(Rect.Zero) }
        var gridTop by remember { mutableStateOf(0f) }
        // Not keyed on the bounds: they change on every frame of a scroll, and re-registering
        // mid-swipe is how the departing page came to own the slot and then dispose of it.
        DisposableEffect(target, day, hourPx, settled) {
            if (settled) {
                target.register(owner) { at ->
                    if (!gridSeen.contains(at)) return@register null
                    val minute = minuteAtY(at.y - gridTop, hourPx) ?: return@register null
                    Drop(
                        at = LocalDateTime.of(day, LocalTime.MIDNIGHT).plusMinutes(minute.toLong()),
                        bounds = Rect(
                            left = gridSeen.left,
                            top = gridTop + minute / 60f * hourPx,
                            right = gridSeen.right,
                            bottom = gridTop + (minute / 60f + 1f) * hourPx,
                        ),
                    )
                }
            }
            onDispose { target.unregister(owner) }
        }

        HourGrid(
            events = placed,
            day = day,
            colorOf = { store.colorFor(it, choices ?: CalendarChoices.none) },
            now = now,
            onOpenEvent = onOpenEvent,
            modifier = Modifier
                .padding(end = 16.dp)
                .onGloballyPositioned {
                    gridSeen = it.boundsInRoot()
                    gridTop = it.positionInRoot().y
                },
            // Minutes from midnight on this page's own day, which is the day that was dragged.
            onPickTime = { minute -> onPickTime(LocalDateTime.of(day, LocalTime.MIDNIGHT).plusMinutes(minute.toLong())) },
            onResize = { instance, endMinute ->
                onResize(
                    instance,
                    LocalDateTime.of(day, LocalTime.MIDNIGHT).plusMinutes(endMinute.toLong()),
                )
            },
            ghosts = ghostsOn(day),
            onAcceptGhost = onAcceptGhost,
            onDismissGhost = onDismissGhost,
            onMove = { instance, startMinute ->
                onMove(
                    instance,
                    LocalDateTime.of(day, LocalTime.MIDNIGHT).plusMinutes(startMinute.toLong()),
                )
            },
        )
    }
}
