package cz.olda.doday.ui.month

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.calendar.eventsByDay
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.isRoutine
import cz.olda.doday.ui.theme.CalendarColor
import java.time.LocalDate
import java.time.YearMonth

/** How many dots a cell shows before it stops counting. */
private const val MOST_DOTS = 3

/**
 * The six weeks a month is drawn in, Monday first.
 *
 * Always six, never five or seven, so the grid is the same height every month and paging
 * between them does not make the screen jump.
 */
fun monthGrid(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1)
    val start = first.minusDays(((first.dayOfWeek.value - DayFormats.weekStart().value) + 7) % 7L)
    return (0L until 42L).map { start.plusDays(it) }
}

/**
 * Which day a month lists under its grid before Olda has tapped one.
 *
 * The mockup has Měsíc open with a day already under it — the grid, then "Úterý 24." and what
 * is on it — and the screen opened with nothing there, which left two fifths of the phone
 * empty until he tapped. Today when today is in this month; otherwise the month's first day,
 * since a list about a day in another month is a list about a screen nobody is looking at.
 *
 * Only the list reads this. What Olda has *chosen* stays nothing until he taps, so the ring and
 * the tap-again-to-open rule are unchanged: the first tap on today still only chooses it.
 */
fun openOn(month: YearMonth, today: LocalDate): LocalDate =
    if (YearMonth.from(today) == month) today else month.atDay(1)

/** What one cell of the grid draws: its day, its dots, and whether it carries a mark. */
data class MonthDay(
    val day: LocalDate,
    val dots: List<CalendarColor>,
    val mark: Boolean,
)

/**
 * Every cell of [grid], answered in one pass over [instances].
 *
 * This is what the screen draws from. Asking [dotsFor] and [allDayOn] per cell is the same
 * answer and reads better in a test, but it walks the month's events eighty-four times on the
 * frame that draws the month — which is what made paging between months drop a frame in five.
 * The events are indexed by day once ([eventsByDay]) and each cell reads its own day's list.
 */
fun monthDays(
    grid: List<LocalDate>,
    instances: List<EventInstance>,
    choices: CalendarChoices,
): List<MonthDay> {
    val byDay = eventsByDay(grid, instances)
    return grid.map { day ->
        val onDay = byDay[day].orEmpty()
        MonthDay(day = day, dots = dotsOf(onDay, choices), mark = markOf(onDay, choices))
    }
}

/**
 * Whether [day] carries something all-day that is not routine: leave, a conference, a trip.
 *
 * Drawn as a mark rather than a dot, as the design asks, because it takes no hours and so earns
 * no place among the things that do. It has to be drawn as *something*, though — a week of leave
 * with nothing under its cells read exactly like a week of free days, which is the one thing
 * this screen exists not to do.
 *
 * A birthday is not a commitment, but it is still marked: it is one glyph in the corner of a
 * cell, and a Měsíc that quietly knew about Olda's mother's birthday and said nothing would be
 * worse than one that mentions it.
 */
fun allDayOn(day: LocalDate, instances: List<EventInstance>, choices: CalendarChoices): Boolean =
    markOf(instances.filter { it.occursOn(day) }, choices)

/**
 * The colours of the dots under a day, one per event that is not routine.
 *
 * Routine events earn no dot. That is what makes the grid readable at all: Olda's routine puts
 * something on all thirty days of a month, so a dot per event would show thirty full cells and
 * hide the sixteen days that are actually his. A free day is a cell with nothing under it.
 *
 * All-day events earn no dot either — a birthday is not a commitment, and his arrive in pairs.
 */
fun dotsFor(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
): List<CalendarColor> = dotsOf(instances.filter { it.occursOn(day) }, choices)

/** The rule itself, over the events of one day. Both ways in answer with this. */
private fun markOf(onDay: List<EventInstance>, choices: CalendarChoices): Boolean =
    onDay.any { it.allDay && !isRoutine(it, choices) }

private fun dotsOf(onDay: List<EventInstance>, choices: CalendarChoices): List<CalendarColor> =
    onDay
        .filter { !it.allDay && !isRoutine(it, choices) }
        .sortedBy { it.start }
        .take(MOST_DOTS)
        .map { choices.colorFor(it.calendarId) ?: CalendarColor.PERSONAL }
