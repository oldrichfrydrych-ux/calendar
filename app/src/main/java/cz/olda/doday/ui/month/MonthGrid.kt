package cz.olda.doday.ui.month

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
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
): List<CalendarColor> = instances
    .filter { it.occursOn(day) && !it.allDay && !isRoutine(it, choices) }
    .sortedBy { it.start }
    .take(MOST_DOTS)
    .map { choices.colorFor(it.calendarId) ?: CalendarColor.PERSONAL }
