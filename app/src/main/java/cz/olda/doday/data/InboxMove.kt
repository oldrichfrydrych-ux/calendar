package cz.olda.doday.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first

/** Set the first time the goals make the trip, and never unset. */
private val MOVED = booleanPreferencesKey("goals_moved")

/**
 * Hand the goals Olda typed into Do-day over to the task app, once.
 *
 * Until the Inbox was shared, a goal he typed went into Do-day's own store. From now on goals
 * live in the task app, and the ones already here would otherwise simply stop being counted.
 *
 * Once is the whole difficulty. A second run would insert every goal again, and a goal counted
 * twice makes a week look fuller than it is — so the flag goes in beside the goals it is moving
 * and is checked before anything is read. It is set only when the move actually happened: no
 * task app yet, or one too old for goals, leaves it alone, so the next start tries again.
 *
 * What it does not do is delete the local copy. That stays as a safety copy — this crosses into
 * another app, and the one thing worse than counting a goal twice is losing the list.
 *
 * @return how many goals were moved; 0 when it did nothing at all.
 */
suspend fun moveGoalsOnce(
    context: Context,
    from: InboxSource,
    to: InboxSource,
    flag: DataStore<Preferences> = context.inboxStore,
): Int {
    if (flag.data.first()[MOVED] == true) return 0
    if (to.availability.first() != InboxAvailability.READY) return 0
    val typedHere = from.goals.first()
    val before = to.goals.first().marks()
    // Only the ones that are not over there already. A half-finished move left the flag off, so
    // this may be the second attempt, and the one thing worse than a goal that did not travel is
    // the same goal counted twice.
    typedHere.filterNot { it.mark() in before }.forEach { to.addGoal(it) }
    val after = to.goals.first().marks()
    val arrived = typedHere.count { it.mark() in after }
    // Flagged only once every goal is accounted for — on what came back, never on what was
    // asked for. A provider that takes an insert and keeps nothing answers null, and a move
    // recorded as done would leave his goals on no screen at all.
    if (arrived == typedHere.size) flag.edit { it[MOVED] = true }
    return typedHere.count { it.mark() in after && it.mark() !in before }
}

/**
 * What makes a goal the same goal across the two apps.
 *
 * Not the id: the task app gives its rows ids of its own, so the copy over there never carries
 * the one Do-day stored. Title and period are what Olda typed and what he would recognise.
 */
private fun Goal.mark(): Pair<String, GoalPeriod> = title.trim() to period

private fun List<Goal>.marks(): Set<Pair<String, GoalPeriod>> = map { it.mark() }.toSet()
