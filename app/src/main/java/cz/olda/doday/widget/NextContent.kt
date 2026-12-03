package cz.olda.doday.widget

import cz.olda.doday.ui.icon.EventIcon
import cz.olda.doday.ui.icon.iconFor
import java.time.Duration
import java.time.LocalDateTime

/** How far ahead Další looks. Past this, "Nic naplánováno" is the honest answer. */
private const val HORIZON_DAYS = 7L

/** Inside this many minutes a start is worth counting down to, rather than just naming. */
private const val SOON_MINUTES = 60L

/**
 * What Další says, as plain data.
 *
 * No Android and no Czech: the times are `LocalDateTime` and the countdown is a number, because
 * the words belong in `strings.xml` and the provider is where resources are reachable. That is
 * also what lets every boundary in here be tested without a phone.
 */
internal class NextContent(
    val title: String?,
    val start: LocalDateTime?,
    val end: LocalDateTime?,
    val place: String?,
    /** Minutes until it starts, when that is under an hour. Null once it has, or past the hour. */
    val soonMinutes: Int?,
    /** It is under way: "teď". */
    val started: Boolean,
    /** The one after it, for the 2×2's bottom line. */
    val after: Pair<LocalDateTime, String>?,
    /** `CalendarColor.name`, for the capsule's colours. */
    val calendar: String?,
    val icon: EventIcon?,
    val eventId: Long?,
    val beginMillis: Long?,
) {
    /** Nothing ahead within the horizon. */
    val empty: Boolean get() = title == null
}

/**
 * The next timed event that has not ended, and the one after it.
 *
 * "Has not ended", not "has not started": an event under way is still the thing Olda is in, and
 * a widget that skipped to the next one would be telling him about an hour he is not in yet.
 *
 * All-day events are not candidates. They have no time to count down to, they are already on
 * Dnes's subtitle, and "za 25 min" against a thing that lasts all day means nothing.
 */
internal fun nextContent(data: WidgetData, now: LocalDateTime): NextContent {
    val horizon = now.plusDays(HORIZON_DAYS)
    val ahead = data.events
        .filter { !it.allDay && it.end.isAfter(now) && it.start.isBefore(horizon) }
        .sortedBy { it.start }

    val next = ahead.firstOrNull()
        ?: return NextContent(
            title = null, start = null, end = null, place = null, soonMinutes = null,
            started = false, after = null, calendar = null, icon = null,
            eventId = null, beginMillis = null,
        )

    val started = !next.start.isAfter(now)
    val minutes = Duration.between(now, next.start).toMinutes()
    val second = ahead.getOrNull(1)

    return NextContent(
        title = next.title,
        start = next.start,
        end = next.end,
        place = next.location?.takeIf { it.isNotBlank() },
        soonMinutes = if (!started && minutes < SOON_MINUTES) minutes.toInt() else null,
        started = started,
        after = second?.let { it.start to it.title },
        calendar = data.colorOf(next).name,
        icon = iconFor(next.title),
        eventId = next.eventId,
        beginMillis = next.beginMillis,
    )
}
