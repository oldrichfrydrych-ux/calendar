package cz.olda.doday.ui.editor

import cz.olda.doday.ui.day.SNAP_MINUTES
import java.time.Duration
import java.time.LocalDateTime

/**
 * What happens to the other end when Olda moves one.
 *
 * A picker can say things a finger on an hour grid cannot — a time before the start, a date
 * before the start's date, midnight in the middle of an event — so the rules live here, pure and
 * named, rather than inside a dialog's callback.
 */

/**
 * The longest event a rolled-over end may make.
 *
 * It is what tells "22:00 to 01:00" from "15:00 to 14:00". The first is a night out and three
 * hours long; the second is a slip of the thumb, and reading it as twenty-three hours would be
 * obeying the letter of what he tapped instead of the obvious sense of it.
 */
private const val LONGEST_ROLLED_HOURS = 12L

/**
 * [start] moved to [to], with [end] following so the event keeps its length.
 *
 * Moving an event is not resizing it: an hour-long meeting dragged from three o'clock to five is
 * still an hour long, and if that carries it past midnight then it carries it past midnight —
 * the grid's refusal to build multi-day events with a finger has nothing to say about a picker.
 */
fun movedStart(
    start: LocalDateTime,
    end: LocalDateTime,
    to: LocalDateTime,
): Pair<LocalDateTime, LocalDateTime> = to to to.plus(Duration.between(start, end))

/**
 * Where an end picked as [to] actually lands, given [start] and the [end] it has now.
 *
 * Three rules, in order. A date before the start's is a date he cannot have meant, so the time
 * he picked is kept and the day becomes the start's. A time that still lands at or before the
 * start rolls to the next day, but only if that makes an event shorter than
 * [LONGEST_ROLLED_HOURS]. Otherwise the pick was a slip — and refusing it has to leave the event
 * he already had alone: this returned one snap after the start until the branch review pointed
 * out that a mis-picked end then turned a 09:00–17:00 block into 09:00–09:15, refusing the pick
 * and destroying the event in the same breath.
 */
fun movedEnd(start: LocalDateTime, end: LocalDateTime, to: LocalDateTime): LocalDateTime {
    val sameDay = if (to.toLocalDate() < start.toLocalDate()) {
        LocalDateTime.of(start.toLocalDate(), to.toLocalTime())
    } else {
        to
    }
    if (sameDay > start) return sameDay

    val rolled = sameDay.plusDays(1)
    val rolledIsAnEvening = Duration.between(start, rolled) <= Duration.ofHours(LONGEST_ROLLED_HOURS)
    if (rolledIsAnEvening) return rolled
    // The pick is refused, so the event keeps the end it had — unless that was already at or
    // before the start, in which case the shortest an event may be.
    return maxOf(end, start.plusMinutes(SNAP_MINUTES.toLong()))
}

/**
 * The end an all-day event takes, so a late evening does not become two days off.
 *
 * A 22:00–01:00 event switched to all-day means one day, not a holiday spanning two; but an
 * event that really does run across days keeps them, because that is what it already said.
 */
fun allDayEnd(start: LocalDateTime, end: LocalDateTime): LocalDateTime =
    if (Duration.between(start, end) < Duration.ofDays(1)) {
        // Never before the start: pulling 01:00 back onto the start's own day left the sheet
        // reading "od 22:00 do 01:00", and turning all-day off again saved a zero-length event
        // over the real one.
        maxOf(start, LocalDateTime.of(start.toLocalDate(), end.toLocalTime()))
    } else {
        end
    }
