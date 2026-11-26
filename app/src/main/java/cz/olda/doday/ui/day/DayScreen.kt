package cz.olda.doday.ui.day

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** How far the pager reaches either way from today. */
const val DAYS_EITHER_WAY = 365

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
        Column(modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)) {
            Text(
                text = DayFormats.monthTitle(current),
                style = DoDayType.title,
                color = colors.text,
            )
            holidays[current]?.let {
                Text(text = it, style = DoDayType.small, color = colors.textSecondary)
            }
        }
        // On the way down the week tucks under the month, the same way the bar gives up its
        // labels: the hours are what Olda is scrolling for, and the week is one tap away again
        // as soon as he scrolls back.
        AnimatedVisibility(
            visible = !slim,
            enter = expandVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeIn(Motion.quick()),
            exit = shrinkVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeOut(Motion.quick()),
        ) {
            WeekStrip(
                week = week,
                selected = current,
                today = today,
                onSelect = { onDayChange(it) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            DayPage(
                day = dateOf(today, page),
                store = store,
                choices = choices,
                now = if (dateOf(today, page) == today) now else null,
                onOpenEvent = onOpenEvent,
                contentPadding = contentPadding,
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
        HourGrid(
            events = placed,
            day = day,
            colorOf = { store.colorFor(it, choices ?: CalendarChoices.none) },
            now = now,
            onOpenEvent = onOpenEvent,
            modifier = Modifier.padding(end = 16.dp),
        )
    }
}
