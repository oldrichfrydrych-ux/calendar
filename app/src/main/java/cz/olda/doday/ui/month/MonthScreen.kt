package cz.olda.doday.ui.month

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.layout.touchTarget
import cz.olda.doday.ui.agenda.EventRow
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.calendar.eventsByDay
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.free.collapsed
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeDaysOver
import cz.olda.doday.ui.holiday.HolidaySource
import cz.olda.doday.ui.holiday.rememberHolidaysIn
import cz.olda.doday.ui.motion.EventSurface
import cz.olda.doday.ui.motion.dayKey
import cz.olda.doday.ui.motion.rowMotion
import cz.olda.doday.ui.motion.sharedDay
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** How far the pager reaches either way from this month. */
private const val MONTHS_EITHER_WAY = 12

/**
 * The month as six weeks of cells, and how many of its days are still Olda's.
 *
 * The dots are deliberately not a count of everything on a day: the routine earns none, so a
 * cell with nothing under it is a day he can still give away. That is the only question this
 * screen answers, and the figure in the header is the same answer added up.
 */
@Composable
fun MonthScreen(
    store: CalendarStore,
    choices: CalendarChoices?,
    today: LocalDate,
    now: LocalDateTime,
    holidays: HolidaySource,
    onOpenDay: (LocalDate) -> Unit = {},
    onOpenEvent: (EventInstance, LocalDate) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    selectedMonth: LocalDate = today,
    window: FreeWindow = FreeWindow.Default,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val scope = rememberCoroutineScope()
    val thisMonth = remember(today) { YearMonth.from(today) }
    val pagerState = rememberPagerState(
        initialPage = pageOfMonth(thisMonth, YearMonth.from(selectedMonth)),
        pageCount = { MONTHS_EITHER_WAY * 2 + 1 },
    )
    val month = monthAt(thisMonth, pagerState.currentPage)
    // Saveable, so a rotation does not take the day list away. The day list says which day it
    // is about, and that day belongs to the month it was tapped in: paged away from, it goes.
    var selected by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(month) {
        if (selected?.let { YearMonth.from(it) } != month) selected = null
    }

    Column(modifier = modifier.fillMaxSize().testTag("screen-month")) {
        MonthHeader(
            month = month,
            store = store,
            choices = choices,
            now = now,
            window = window,
            onBack = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
            onForward = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
        )
        WeekdayRow(month)

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
            MonthPage(
                month = monthAt(thisMonth, page),
                store = store,
                choices = choices,
                today = today,
                holidays = holidays,
                selected = selected,
                // The first tap chooses the day and lists it; the second opens it. Two taps
                // rather than one because the list under the grid is most of what he wants,
                // and a single tap that left for Den would make it unreachable.
                onSelect = { day -> if (day == selected) onOpenDay(day) else selected = day },
            )
        }

        // The list is always there, as the mockup has it: the day Olda chose, or the day the
        // month opens on until he chooses one. Only the list reads `openOn` — nothing is
        // selected until he taps, so the ring and the tap-again-to-open rule are untouched.
        DayList(
            day = selected ?: openOn(month, today),
            store = store,
            choices = choices,
            onOpenEvent = onOpenEvent,
            contentPadding = contentPadding,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The chosen day's events under the grid, as Agenda draws them.
 *
 * The same `EventRow`, so an event looks the same wherever Olda meets it and the icons the
 * mockup puts here come with it.
 */
@Composable
private fun DayList(
    day: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices?,
    onOpenEvent: (EventInstance, LocalDate) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDoDayColors.current
    var instances by remember(day, choices) {
        mutableStateOf(choices?.let { store.cached(day, day.plusDays(1), it) }.orEmpty())
    }
    LaunchedEffect(day, choices) {
        if (choices != null) instances = store.load(day, day.plusDays(1), choices)
    }
    val events = remember(instances, day) {
        collapsed(instances.filter { it.occursOn(day) }).sortedWith(
            compareBy({ !it.allDay }, { it.start }),
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("list-$day"),
        contentPadding = contentPadding,
    ) {
        item {
            Text(
                text = DayFormats.dayHeader(day),
                style = DoDayType.small,
                color = colors.quietInk,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
            )
        }
        if (events.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_events),
                    style = DoDayType.small,
                    color = colors.quietInk,
                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                )
            }
        }
        items(events, key = { it.eventId.toString() + "-" + it.beginMillis }) { event ->
            EventRow(
                instance = event,
                color = store.colorFor(event, choices ?: CalendarChoices.none),
                day = day,
                onClick = { onOpenEvent(event, day) },
                surface = EventSurface.MONTH,
                modifier = rowMotion()
                    .padding(horizontal = 12.dp)
                    .testTag("event-${event.eventId}-$day"),
            )
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth,
    store: CalendarStore,
    choices: CalendarChoices?,
    now: LocalDateTime,
    window: FreeWindow,
    onBack: () -> Unit,
    onForward: () -> Unit,
) {
    val colors = LocalDoDayColors.current
    val grid = remember(month) { monthGrid(month) }
    val days = remember(month) { (1..month.lengthOfMonth()).map { month.atDay(it) } }
    var instances by remember(month, choices) {
        mutableStateOf(
            choices?.let { store.cached(grid.first(), grid.last().plusDays(1), it) }.orEmpty(),
        )
    }
    LaunchedEffect(month, choices) {
        if (choices != null) instances = store.load(grid.first(), grid.last().plusDays(1), choices)
    }
    // The same watch the grid below keeps. Without it a day booked elsewhere grew a dot in the
    // grid while the header went on counting it free — the count disagreeing with the cells,
    // in the direction that gives away a day he no longer has.
    LaunchedEffect(month, choices) {
        if (choices == null) return@LaunchedEffect
        store.changes().collect {
            instances = store.load(grid.first(), grid.last().plusDays(1), choices)
        }
    }

    // Over the month's own days, never over the forty-two cells: December 2026 leads with two
    // days of November, and counting those would answer a question nobody asked.
    //
    // Through an index rather than the list: this count and the grid below draw on the same
    // frame, and a month of days each walking the whole month's events is what paging used to
    // spend its budget on.
    val freeDays = remember(instances, days, choices, now, window) {
        freeDaysOver(days, eventsByDay(days, instances), choices ?: CalendarChoices.none, now, window)
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = DayFormats.monthTitle(month.atDay(1)),
                style = DoDayType.title,
                color = colors.ink,
            )
            Text(
                text = stringResource(freeDaysWording(freeDays), freeDays),
                style = DoDayType.small,
                color = colors.quietInk,
            )
        }
        Arrow(Icons.Rounded.ChevronLeft, R.string.month_previous, "month-back", onBack)
        Arrow(Icons.Rounded.ChevronRight, R.string.month_next, "month-forward", onForward)
    }
}

@Composable
private fun Arrow(icon: ImageVector, description: Int, tag: String, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    // The room is a thumb wide; the chevron stays the 24 dp vector it is drawn as. An `Icon`
    // handed 48 dp of room scales its glyph to fill it — a third larger, which is the paint
    // changing to buy the room, and that is the spec's own anti-goal.
    Box(
        modifier = Modifier
            .testTag(tag)
            .touchTarget()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(description),
            tint = colors.quietInk,
            modifier = Modifier.testTag("$tag-face").size(24.dp),
        )
    }
}

/** The weekday letters over the columns, so a cell's place reads as a weekday. */
@Composable
private fun WeekdayRow(month: YearMonth) {
    val colors = LocalDoDayColors.current
    // The grid's own first week, whatever `DayFormats.weekStart` says it starts on.
    val week = remember(month) { monthGrid(month).take(7) }
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        week.forEach { day ->
            Text(
                text = DayFormats.weekdayShort(day),
                style = DoDayType.small,
                color = colors.quietInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthPage(
    month: YearMonth,
    store: CalendarStore,
    choices: CalendarChoices?,
    today: LocalDate,
    holidays: HolidaySource,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
) {
    val grid = remember(month) { monthGrid(month) }
    var instances by remember(month, choices) {
        mutableStateOf(
            choices?.let { store.cached(grid.first(), grid.last().plusDays(1), it) }.orEmpty(),
        )
    }
    LaunchedEffect(month, choices) {
        if (choices != null) instances = store.load(grid.first(), grid.last().plusDays(1), choices)
    }
    LaunchedEffect(month, choices) {
        if (choices == null) return@LaunchedEffect
        store.changes().collect {
            instances = store.load(grid.first(), grid.last().plusDays(1), choices)
        }
    }
    val named by rememberHolidaysIn(holidays, grid.first(), grid.last().plusDays(1))

    // Every cell's dots and mark in one pass over the month's events. Per cell it was two passes
    // over the whole list, eighty-four in all, on the frame that draws the page — and `occursOn`
    // builds a date each time it is asked, so most of that work was the same date over again.
    val cells = remember(grid, instances, choices) {
        monthDays(grid, instances, choices ?: CalendarChoices.none)
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    val day = cell.day
                    val inMonth = YearMonth.from(day) == month
                    MonthCell(
                        day = day,
                        dots = cell.dots,
                        mark = cell.mark,
                        inMonth = inMonth,
                        isToday = day == today,
                        isSelected = day == selected,
                        // The header counts from now, so the grid stops looking free where the
                        // header stops counting.
                        spent = day < today,
                        holiday = named.containsKey(day),
                        onSelect = onSelect,
                        // The cell and Den's header are the same day to Compose, so the one
                        // grows into the other when the level changes. Only the month's own
                        // days carry the key: mid-swipe both pages are composed, and 31
                        // December exists in two grids at once.
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (inMonth) Modifier.sharedDay(dayKey(day.toEpochDay()))
                                else Modifier,
                            ),
                    )
                }
            }
        }
    }
}

/**
 * Which of the three Czech forms the free-day count takes.
 *
 * Chosen here rather than by a `<plurals>` resource: Android reads the plural rules of the
 * device's locale, and Olda's phone is set to en-CZ, whose two forms would print "2 volných
 * dnů".
 */
private fun freeDaysWording(days: Int): Int = when (czechCount(days)) {
    CzechCount.ONE -> R.string.month_free_days_one
    CzechCount.FEW -> R.string.month_free_days_few
    CzechCount.MANY -> R.string.month_free_days_many
}

/** Which page shows [month], clamped to the pager's reach. */
private fun pageOfMonth(thisMonth: YearMonth, month: YearMonth): Int =
    (MONTHS_EITHER_WAY + ChronoUnit.MONTHS.between(thisMonth, month))
        .coerceIn(0L, MONTHS_EITHER_WAY * 2L)
        .toInt()

/** The month a page shows. */
private fun monthAt(thisMonth: YearMonth, page: Int): YearMonth =
    thisMonth.plusMonths((page - MONTHS_EITHER_WAY).toLong())
