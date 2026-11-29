package cz.olda.doday.ui.plan

import cz.olda.doday.data.EventDraft
import java.time.LocalDateTime

/**
 * What a planned thing becomes: an event, in the calendar Olda chose, at the time he let go of
 * it, for as long as it said it needed.
 *
 * Every path that plans something goes through here — the drop on Plán and the + on a ghost
 * capsule in Agenda and in Den — because the one thing that keeps going wrong when a draft is
 * built by hand is the reminder. `EventDraft.reminderMinutes` defaults to ten minutes nobody
 * chose, and a path that forgets to pass his Nastavení default silently uses them. That has now
 * happened twice, to the captured-Inbox-line path and to an accepted suggestion. There is one
 * place for it to be right.
 *
 * No id, so saving creates. Nothing else is carried: no description saying where it came from,
 * no colour. It is an event like any other, which is the whole point — Do-day keeps no second
 * record of what is planned.
 *
 * Pure Kotlin: it travels to Windows with the rest of the core.
 */
fun plannedDraft(
    title: String,
    start: LocalDateTime,
    lengthMinutes: Int,
    calendarId: Long,
    reminderMinutes: Int,
): EventDraft = EventDraft(
    calendarId = calendarId,
    title = title,
    start = start,
    end = start.plusMinutes(lengthMinutes.toLong()),
    reminderMinutes = reminderMinutes,
)
