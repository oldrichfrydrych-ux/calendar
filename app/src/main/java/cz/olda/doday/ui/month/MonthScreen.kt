package cz.olda.doday.ui.month

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.freeDaysOver
import cz.olda.doday.ui.holiday.HolidaySource
import cz.olda.doday.ui.holiday.rememberHolidaysIn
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
    modifier: Modifier = Modifier,
    selectedMonth: LocalDate = today,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val scope = rememberCoroutineScope()
    val thisMonth = remember(today) { YearMonth.from(today) }
    val pagerState = rememberPagerState(
        initialPage = pageOfMonth(thisMonth, YearMonth.from(selectedMonth)),
        pageCount = { MONTHS_EITHER_WAY * 2 + 1 },
    )
    val month = monthAt(thisMonth, pagerState.currentPage)
    var selected by remember { mutableStateOf<LocalDate?>(null) }

    Column(modifier = modifier.fillMaxSize().testTag("screen-month")) {
        MonthHeader(
            month = month,
            store = store,
            choices = choices,
            now = now,
            onBack = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
            onForward = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
        )
        WeekdayRow()

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            MonthPage(
                month = monthAt(thisMonth, page),
                store = store,
                choices = choices,
                today = today,
                holidays = holidays,
                selected = selected,
                onSelect = { selected = it },
                contentPadding = contentPadding,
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

    // Over the month's own days, never over the forty-two cells: December 2026 leads with two
    // days of November, and counting those would answer a question nobody asked.
    val freeDays = remember(instances, days, choices, now) {
        freeDaysOver(days, instances, choices ?: CalendarChoices.none, now)
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = DayFormats.monthTitle(month.atDay(1)),
                style = DoDayType.title,
                color = colors.text,
            )
            Text(
                text = stringResource(R.string.month_free_days, freeDays),
                style = DoDayType.small,
                color = colors.textSecondary,
            )
        }
        Arrow(Icons.Rounded.ChevronLeft, R.string.month_previous, onBack)
        Arrow(Icons.Rounded.ChevronRight, R.string.month_next, onForward)
    }
}

@Composable
private fun Arrow(icon: ImageVector, description: Int, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    Icon(
        imageVector = icon,
        contentDescription = stringResource(description),
        tint = colors.textSecondary,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
    )
}

/** The weekday letters over the columns, so a cell's place reads as a weekday. */
@Composable
private fun WeekdayRow() {
    val colors = LocalDoDayColors.current
    val week = remember { monthGrid(YearMonth.of(2026, 12)).take(7) }
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        week.forEach { day ->
            Text(
                text = DayFormats.weekdayShort(day),
                style = DoDayType.small,
                color = colors.textSecondary,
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
    contentPadding: PaddingValues,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        grid.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    MonthCell(
                        day = day,
                        dots = remember(instances, day, choices) {
                            dotsFor(day, instances, choices ?: CalendarChoices.none)
                        },
                        inMonth = YearMonth.from(day) == month,
                        isToday = day == today,
                        isSelected = day == selected,
                        holiday = named.containsKey(day),
                        onSelect = onSelect,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Which page shows [month], clamped to the pager's reach. */
private fun pageOfMonth(thisMonth: YearMonth, month: YearMonth): Int =
    (MONTHS_EITHER_WAY + ChronoUnit.MONTHS.between(thisMonth, month))
        .coerceIn(0L, MONTHS_EITHER_WAY * 2L)
        .toInt()

/** The month a page shows. */
private fun monthAt(thisMonth: YearMonth, page: Int): YearMonth =
    thisMonth.plusMonths((page - MONTHS_EITHER_WAY).toLong())
