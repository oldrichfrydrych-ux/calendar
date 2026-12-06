package cz.olda.doday.ui.agenda

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.week.BandBlock
import cz.olda.doday.ui.week.bandBlocks
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * What the card over today says: how much is on, how much is left, and the shape of the day.
 *
 * Every number here is somebody else's answer read back rather than worked out again. The count
 * is the day's own events as the Dnes widget counts them, the free minutes are `freeMinutesOn`
 * to the minute, and the bar is `bandBlocks` — the very placement a week band uses, so the day
 * drawn here and the same day drawn on Týden are the same picture at two widths. Three numbers
 * that quietly disagree with the screen beside them are worse than no numbers at all.
 *
 * Tasks are missing on purpose. The mockup's card says "3 události · 2 úkoly · 4 h volno" and
 * the middle one needs task rows Do-day does not have yet; a count that is always nought would
 * be a worse answer than a gap. When they arrive, they go here.
 */
data class DaySummary(
    /** Every event on the day, all-day ones included: a birthday is still something on today. */
    val events: Int,
    val freeMinutes: Int,
    val blocks: List<BandBlock>,
    /** Where the clock sits along the window, or null outside it and on any other day. */
    val nowFraction: Float?,
)

fun daySummary(
    day: LocalDate,
    instances: List<EventInstance>,
    choices: CalendarChoices,
    now: LocalDateTime,
    window: FreeWindow = FreeWindow.Default,
): DaySummary = DaySummary(
    events = instances.count { it.occursOn(day) },
    freeMinutes = freeMinutesOn(day, instances, choices, now, window),
    blocks = bandBlocks(day, instances, window),
    nowFraction = nowFraction(day, now, window),
)

/**
 * The tick, or null when there is nothing to tick.
 *
 * Null rather than clamped to an end: a tick pinned to the left edge at five in the morning
 * would say the day has not started when what is true is that his window has not.
 */
private fun nowFraction(day: LocalDate, now: LocalDateTime, window: FreeWindow): Float? {
    if (now.toLocalDate() != day) return null
    val minute = now.hour * 60 + now.minute
    if (minute !in window.startMinute..window.endMinute) return null
    return (minute - window.startMinute).toFloat() / window.minutes
}
