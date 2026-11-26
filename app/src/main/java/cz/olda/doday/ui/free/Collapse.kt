package cz.olda.doday.ui.free

import cz.olda.doday.data.EventInstance

/**
 * Folds an all-day event that arrives twice into one.
 *
 * Google Contacts writes every birthday onto both of Olda's Gmail accounts and he shows both, so
 * each one reaches him twice: two rows in Agenda, two dots in a Měsíc cell, two marks in a
 * Týden band. Unticking an account would fix it at the cost of everything else on that account.
 *
 * Only all-day events with a title, and only within the same day. A timed event he keeps on two
 * calendars is his own doing and stays twice; untitled events — Viki's calendar carries several
 * — are not alike just because neither has a name.
 */
fun collapsed(instances: List<EventInstance>): List<EventInstance> {
    val seen = mutableSetOf<Pair<String, Long>>()
    return instances.filter { instance ->
        if (!instance.allDay || instance.title.isBlank()) return@filter true
        seen.add(instance.title to instance.firstDay.toEpochDay())
    }
}
