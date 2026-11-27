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
    instances.any { it.occursOn(day) && it.allDay && !isRoutine(it, choices) }

fun dotsFor(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
): List<CalendarColor> = instances
    .filter { it.occursOn(day) && !it.allDay && !isRoutine(it, choices) }
    .sortedBy { it.start }
    .take(MOST_DOTS)
    .map { choices.colorFor(it.calendarId) ?: CalendarColor.PERSONAL }
