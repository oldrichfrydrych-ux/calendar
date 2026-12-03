package cz.olda.doday.widget

import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.icon.EventIcon
import cz.olda.doday.ui.icon.iconFor
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Inside this many minutes a start is worth counting down to, as Další counts it down. */
private const val SOON_MINUTES = 60L

/** How many hour labels sit under the bar: its two ends and two even points between. */
private const val HOUR_LABELS = 4

/** The two halves of the capsule row. */
private const val CAPSULES = 2

/** A marker, not words: the provider turns it into "Zbytek dne je volný" from `strings.xml`. */
internal const val REST_OF_DAY_FREE = "REST_OF_DAY_FREE"

/** One event on the day bar, as the part of Olda's window it covers. */
internal class BarSegment(
    val fromFraction: Float,
    val toFraction: Float,
    /** `CalendarColor.name`: the provider turns it into the strong colour. */
    val calendar: String,
)

/**
 * One of the two events under the bar.
 *
 * The times are numbers rather than words, as `NextContent`'s are: "za 25 minut" has three
 * Czech forms and they live in `strings.xml`, where the provider can reach them.
 */
internal class TodayCapsule(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    /** Minutes until it starts, when that is under an hour and it is today. Else null. */
    val soonMinutes: Int?,
    val calendar: String,
    /** Null draws the plain dot. */
    val icon: EventIcon?,
    /** Tomorrow's first, standing in for a half today cannot fill: the provider says "zítra". */
    val tomorrow: Boolean,
    val eventId: Long,
    val beginMillis: Long,
)

/**
 * What Dnes says, as plain data.
 *
 * The bar's positions are fractions of **Olda's own free window** and not of a fixed day, so a
 * window of 5–23 moves every segment: the provider only multiplies them by the width it was
 * given. No Android and no words that are not already date names, which is what lets every one
 * of these numbers be checked without a phone.
 */
internal class TodayContent(
    val dayNumber: Int,
    /** "Čtvrtek", from the same Czech locale every screen uses. */
    val weekday: String,
    /** "prosinec", and how many events the day holds, all-day ones included. */
    val monthAndCount: Pair<String, Int>,
    val freeHours: Int,
    /** How much of the window is already behind the clock, 0 before it and 1 after. */
    val goneFraction: Float,
    /** Where to draw the now tick, or null when the clock is outside the window. */
    val nowFraction: Float?,
    val segments: List<BarSegment>,
    val hourLabels: List<Int>,
    /** Nought, one or two. */
    val capsules: List<TodayCapsule>,
    /** [REST_OF_DAY_FREE] when a half has nothing to show, else null. */
    val emptyLabel: String?,
)

internal fun todayContent(data: WidgetData, now: LocalDateTime): TodayContent {
    val today = now.toLocalDate()
    val window = data.window
    val timedToday = data.events.filter { !it.allDay && it.occursOn(today) }
    val capsules = capsules(data, timedToday, now)

    return TodayContent(
        dayNumber = today.dayOfMonth,
        weekday = DayFormats.dayTitle(today).substringBefore(' '),
        monthAndCount = DayFormats.monthName(today) to data.events.count { it.occursOn(today) },
        freeHours = freeMinutesOn(today, data.events, data.choices, now, window) / 60,
        goneFraction = fractionOf(now, window),
        nowFraction = fractionOf(now, window).takeIf { inside(now, window) },
        segments = timedToday.mapNotNull { segment(it, today, window, data) },
        hourLabels = hourLabels(window),
        capsules = capsules,
        emptyLabel = REST_OF_DAY_FREE.takeIf { capsules.size < CAPSULES },
    )
}

private fun minutesOf(at: LocalDateTime, day: LocalDate): Int = when {
    at.toLocalDate() < day -> 0
    at.toLocalDate() > day -> 24 * 60
    else -> at.hour * 60 + at.minute
}

private fun fractionOf(now: LocalDateTime, window: FreeWindow): Float {
    val minutes = now.hour * 60 + now.minute
    return ((minutes - window.startMinute).toFloat() / window.minutes).coerceIn(0f, 1f)
}

private fun inside(now: LocalDateTime, window: FreeWindow): Boolean {
    val minutes = now.hour * 60 + now.minute
    return minutes in window.startMinute..window.endMinute
}

/** An event clipped to the window, or null when it falls wholly outside it. */
private fun segment(
    instance: EventInstance,
    today: LocalDate,
    window: FreeWindow,
    data: WidgetData,
): BarSegment? {
    val from = minutesOf(instance.start, today).coerceAtLeast(window.startMinute)
    val to = minutesOf(instance.end, today).coerceAtMost(window.endMinute)
    if (to <= from) return null
    return BarSegment(
        fromFraction = (from - window.startMinute).toFloat() / window.minutes,
        toFraction = (to - window.startMinute).toFloat() / window.minutes,
        calendar = data.colorOf(instance).name,
    )
}

/** The window's two ends and two even points between, as whole hours. */
private fun hourLabels(window: FreeWindow): List<Int> = (0 until HOUR_LABELS).map { i ->
    val minute = window.startMinute + window.minutes * i / (HOUR_LABELS - 1)
    Math.round(minute / 60f)
}

/**
 * The next two that have not ended, and tomorrow's first for a half today cannot fill.
 *
 * Only one of tomorrow's, however empty today is: two capsules from tomorrow would make Dnes a
 * widget about another day. The empty half says the rest of the day is free instead.
 */
private fun capsules(
    data: WidgetData,
    timedToday: List<EventInstance>,
    now: LocalDateTime,
): List<TodayCapsule> {
    val left = timedToday
        .filter { it.end.isAfter(now) }
        .sortedBy { it.start }
        .take(CAPSULES)
        .map { capsule(it, data, now, tomorrow = false) }
    if (left.size == CAPSULES) return left

    val tomorrow = now.toLocalDate().plusDays(1)
    val first = data.events
        .filter { !it.allDay && it.start.toLocalDate() == tomorrow }
        .minByOrNull { it.start }
        ?: return left
    return left + capsule(first, data, now, tomorrow = true)
}

private fun capsule(
    instance: EventInstance,
    data: WidgetData,
    now: LocalDateTime,
    tomorrow: Boolean,
): TodayCapsule {
    val minutes = Duration.between(now, instance.start).toMinutes()
    return TodayCapsule(
        title = instance.title,
        start = instance.start,
        end = instance.end,
        soonMinutes = minutes.toInt()
            .takeIf { !tomorrow && minutes in 0 until SOON_MINUTES },
        calendar = data.colorOf(instance).name,
        icon = iconFor(instance.title),
        tomorrow = tomorrow,
        eventId = instance.eventId,
        beginMillis = instance.beginMillis,
    )
}
