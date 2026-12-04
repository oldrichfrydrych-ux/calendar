package cz.olda.doday.ui.plan

import cz.olda.doday.data.Goal
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.quickadd.ASSUMED_MINUTES

/**
 * One row of Plán's strip: something waiting for a time.
 *
 * A goal that is behind carries [done] of [target]; a *Někdy* item carries neither. Both are the
 * same kind of thing to a finger, which is why they share a type — Olda's store does not sort
 * itself into two piles in his head.
 */
data class Plannable(
    val id: String,
    val title: String,
    val lengthMinutes: Int,
    val done: Int?,
    val target: Int?,
)

/**
 * Everything waiting for a time, in the order Plán offers it.
 *
 * Goals first, because they come round again and an item does not; among them the ones with
 * least room left to catch up, then the longest, which is the order `slots` already uses when it
 * hands out suggested times. Items keep the order they were captured in.
 *
 * A goal at or past its target is not here: there is nothing to place. Nor is one whose title is
 * blank — it matches every event in his calendar, so it is never counted and could never be
 * planned into anything meaningful.
 */
fun plannables(
    goals: List<Goal>,
    countOf: (Goal) -> Int,
    items: List<InboxItem>,
): List<Plannable> {
    val behind = goals
        .filter { it.title.isNotBlank() && countOf(it) < it.timesPerPeriod }
        .sortedWith(compareBy({ it.timesPerPeriod - countOf(it) }, { -it.lengthMinutes }))
        .map { Plannable(it.id, it.title, it.lengthMinutes, countOf(it), it.timesPerPeriod) }

    // An item whose length nobody stated carries none, which the capture leaves at zero on
    // purpose; Plán is where the assumed hour comes back, because a row needs a height and a
    // gap to fit into.
    return behind + items.map {
        Plannable(it.id, it.title, it.lengthMinutes.takeIf { m -> m > 0 } ?: ASSUMED_MINUTES.toInt(), null, null)
    }
}
