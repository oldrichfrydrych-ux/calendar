package cz.olda.doday.ui.week

import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.layout.touchTarget
import cz.olda.doday.ui.shell.Drop
import cz.olda.doday.ui.shell.LocalDropTarget
import java.time.LocalTime
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.inbox.Offer
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.layout.scaledWidth
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.axisHours
import cz.olda.doday.ui.free.freeMinutesOver
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields

/** How far the pager reaches either way from this week. */
private const val WEEKS_EITHER_WAY = 52

/**
 * The week as seven bands, and how many hours of it are still free.
 *
 * The one question this screen answers is where a free evening is. The bands are drawn with the
 * events on them rather than with the gaps, because Olda wants to see what is in the way; the
 * figure in the header is what the gaps add up to.
 */
@Composable
fun WeekScreen(
    store: CalendarStore,
    choices: CalendarChoices?,
    today: LocalDate,
    now: LocalDateTime,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    selectedWeek: LocalDate = today,
    window: FreeWindow = FreeWindow.Default,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    /** The goals that are behind, for the section under the bands. */
    offers: List<Offer> = emptyList(),
    /** The same offers as marks on the bands, dashed, each on its own day. */
    ghosts: List<Ghost> = emptyList(),
    onAccept: (Offer, LocalDateTime) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val thisWeek = remember(today) { weekOf(today).first() }
    val pagerState = rememberPagerState(
        initialPage = pageOfWeek(thisWeek, weekOf(selectedWeek).first()),
        pageCount = { WEEKS_EITHER_WAY * 2 + 1 },
    )
    val monday = weekAt(thisWeek, pagerState.currentPage)

    Column(modifier = modifier.fillMaxSize().testTag("screen-week")) {
        WeekHeader(
            monday = monday,
            store = store,
            choices = choices,
            now = now,
            window = window,
            onBack = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
            onForward = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
        )

        // With a section under it the pager takes the height its bands need and no more, so
        // the section gets the rest of the screen rather than a strip at the bottom of a
        // full-height page. With nothing to suggest there is no section, and then the pager
        // keeps the whole screen — otherwise the empty half below the bands would stop paging
        // the week, which is the one gesture this screen has.
        HorizontalPager(
            state = pagerState,
            modifier = if (offers.isEmpty()) Modifier.weight(1f) else Modifier.fillMaxWidth(),
        ) { page ->
            WeekPage(
                monday = weekAt(thisWeek, page),
                store = store,
                choices = choices,
                today = today,
                onOpenDay = onOpenDay,
                window = window,
                ghosts = ghosts,
            )
        }

        // Outside the pager, because it is always about *this* week however far ahead the
        // bands are scrolled — and because repeating the same three rows on a hundred and five
        // pages would be a hundred and five copies of one answer. The marks on the bands are
        // placed by date and so appear only on the week that holds them, which is the honest
        // other half of "čárkovaně v pásech".
        FindTime(
            offers = offers,
            onAccept = onAccept,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            contentPadding = contentPadding,
        )
    }
}

@Composable
private fun WeekHeader(
    monday: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices?,
    now: LocalDateTime,
    window: FreeWindow,
    onBack: () -> Unit,
    onForward: () -> Unit,
) {
    val colors = LocalDoDayColors.current
    val days = remember(monday) { weekOf(monday) }
    var instances by remember(monday, choices) {
        mutableStateOf(choices?.let { store.cached(monday, monday.plusDays(7), it) }.orEmpty())
    }
    LaunchedEffect(monday, choices) {
        if (choices != null) instances = store.load(monday, monday.plusDays(7), choices)
    }
    // The same watch the page below keeps. Without it the figure went on describing the week as
    // it was when the screen opened, while the bands under it moved.
    LaunchedEffect(monday, choices) {
        if (choices == null) return@LaunchedEffect
        store.changes().collect { instances = store.load(monday, monday.plusDays(7), choices) }
    }

    val freeHours = remember(instances, days, now, window) {
        freeMinutesOver(days, instances, choices ?: CalendarChoices.none, now, window) / 60
    }
    val week = remember(monday) { monday.get(WeekFields.ISO.weekOfWeekBasedYear()) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.week_number, week),
                style = DoDayType.title,
                color = colors.ink,
            )
            Text(
                text = DayFormats.weekRange(monday) + " · " +
                    stringResource(R.string.week_free_hours, freeHours),
                style = DoDayType.small,
                color = colors.quietInk,
                modifier = Modifier.testTag("week-free"),
            )
        }
        Arrow(Icons.Rounded.ChevronLeft, R.string.week_previous, "week-back", onBack)
        Arrow(Icons.Rounded.ChevronRight, R.string.week_next, "week-forward", onForward)
    }
}

@Composable
private fun Arrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: Int,
    tag: String,
    onClick: () -> Unit,
) {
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

@Composable
private fun WeekPage(
    monday: LocalDate,
    store: CalendarStore,
    choices: CalendarChoices?,
    today: LocalDate,
    onOpenDay: (LocalDate) -> Unit,
    window: FreeWindow,
    ghosts: List<Ghost>,
) {
    val days = remember(monday) { weekOf(monday) }
    var instances by remember(monday, choices) {
        mutableStateOf(choices?.let { store.cached(monday, monday.plusDays(7), it) }.orEmpty())
    }
    LaunchedEffect(monday, choices) {
        if (choices != null) instances = store.load(monday, monday.plusDays(7), choices)
    }
    LaunchedEffect(monday, choices) {
        if (choices == null) return@LaunchedEffect
        store.changes().collect { instances = store.load(monday, monday.plusDays(7), choices) }
    }

    // Where each band's time track is, so a dropped + can be told which day and which hour it
    // landed on. One entry per day of this week; a band that has not been placed yet has none.
    val tracks = remember(monday) { mutableStateMapOf<LocalDate, Rect>() }
    val target = LocalDropTarget.current
    DisposableEffect(target, monday, window, tracks) {
        target.register(monday) { at ->
            val (day, track) = tracks.entries
                .firstOrNull { (_, rect) -> rect.contains(at) }
                ?.let { it.key to it.value }
                ?: return@register null
            val minute = minuteOnBand(at.x, track.left, track.width, window) ?: return@register null
            Drop(
                at = LocalDateTime.of(day, LocalTime.MIDNIGHT).plusMinutes(minute.toLong()),
                bounds = track,
            )
        }
        onDispose { target.unregister(monday) }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        days.forEach { day ->
            DayBand(
                day = day,
                blocks = remember(instances, day, window) { bandBlocks(day, instances, window) },
                marks = remember(instances, day) { allDayMarks(day, instances) },
                ghosts = remember(ghosts, day, window) { bandGhosts(day, ghosts, window) },
                colorOf = { store.colorFor(it, choices ?: CalendarChoices.none) },
                onOpenDay = onOpenDay,
                today = today,
                onTrackPlaced = { tracks[day] = it },
            )
        }
        HourAxis(window = window)
    }
}

/** The window's hours under the bands, so a block's place reads as a time. */
@Composable
private fun HourAxis(window: FreeWindow) {
    val colors = LocalDoDayColors.current
    // Measured from the band's own label and mark widths, not from a number that happens to
    // match them today — the label column grows with the font and the axis has to follow it.
    val trackStart = scaledWidth(LabelWidth, LocalDensity.current.fontScale) + MarksWidth
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = trackStart, top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        axisHours(window).forEach { hour ->
            Text(text = "$hour", style = DoDayType.timeSmall, color = colors.quietInk)
        }
    }
}

/** Which page shows the week starting [monday], clamped to the pager's reach. */
private fun pageOfWeek(thisWeek: LocalDate, monday: LocalDate): Int =
    (WEEKS_EITHER_WAY + ChronoUnit.WEEKS.between(thisWeek, monday))
        .coerceIn(0L, WEEKS_EITHER_WAY * 2L)
        .toInt()

/** The Monday a page shows. */
private fun weekAt(thisWeek: LocalDate, page: Int): LocalDate =
    thisWeek.plusWeeks((page - WEEKS_EITHER_WAY).toLong())
