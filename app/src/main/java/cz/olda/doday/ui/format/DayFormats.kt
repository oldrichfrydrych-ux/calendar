package cz.olda.doday.ui.format

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Every date and time Do-day shows, in Czech.
 *
 * Czech is pinned here rather than taken from the phone. Do-day ships Czech strings only, and
 * Olda's phone is set to en-CZ — English language, Czech region — so following the device would
 * put "Monday 1 December" in the middle of a Czech screen.
 *
 * Pure `java.time`: no `android.*`, no `Context`, so this travels to Windows with the rest of
 * the core and can be tested without a device.
 */
object DayFormats {

    val czech: Locale = Locale.of("cs", "CZ")

    private val dayHeader = DateTimeFormatter.ofPattern("EEEE d. MMMM", czech)
    private val monthTitle = DateTimeFormatter.ofPattern("LLLL yyyy", czech)
    private val monthName = DateTimeFormatter.ofPattern("LLLL", czech)

    /** "29. listopadu" — the genitive month, as a date inside a sentence takes it in Czech. */
    private val dayAndMonth = DateTimeFormatter.ofPattern("d. MMMM", czech)
    private val time = DateTimeFormatter.ofPattern("HH:mm", czech)

    /** "pondělí 1. prosince" — a day's own heading in Agenda. */
    fun dayHeader(date: LocalDate): String = date.format(dayHeader)

    /** "1. prosince" — the date without its weekday, where something else already says it. */
    fun dayAndMonth(date: LocalDate): String = date.format(dayAndMonth)

    /**
     * "Sobota" — the weekday on its own, capitalised.
     *
     * Czech writes weekdays in lower case mid-sentence; this one opens a line of its own.
     */
    fun weekday(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, czech)
            .replaceFirstChar { it.titlecase(czech) }

    /** "po" — the week strip, where only two letters fit. */
    fun weekdayShort(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.SHORT, czech).trimEnd('.')

    /** "1" — the number under a week-strip pill; no leading zero. */
    fun dayOfMonth(date: LocalDate): String = date.dayOfMonth.toString()

    /** "09:05" — 24-hour and zero-padded, so a column of times lines up. */
    fun time(time: LocalTime): String = time.format(this.time)

    /** "15:00 – 16:30" — an en dash with spaces, as the mockups have it. */
    fun timeRange(start: LocalTime, end: LocalTime): String = "${time(start)} – ${time(end)}"

    /** "prosinec 2026" — the month's own name, not the "of December" form. */
    fun monthTitle(date: LocalDate): String = date.format(monthTitle)

    /**
     * "Úterý 1." — Den's own heading, as the mockup has it.
     *
     * Capitalised by hand: Czech writes weekdays in lower case mid-sentence, and this one opens
     * a screen rather than a sentence.
     */
    fun dayTitle(date: LocalDate): String = weekday(date) + " " + date.dayOfMonth + "."

    /** "prosinec" — the month on its own, under [dayTitle]. */
    fun monthName(date: LocalDate): String = date.format(monthName)

    /** "23.–29. listopadu", the week a Monday opens. */
    fun weekRange(monday: LocalDate): String {
        val sunday = monday.plusDays(6)
        val from = if (monday.month == sunday.month) monday.dayOfMonth.toString() + "."
        else monday.format(dayAndMonth)
        return from + "–" + sunday.format(dayAndMonth)
    }

    /**
     * Monday, always.
     *
     * Not `WeekFields.of(locale)`: the region decides there, and a phone set to another region
     * would start Olda's week on Sunday.
     */
    fun weekStart(): DayOfWeek = DayOfWeek.MONDAY
}
