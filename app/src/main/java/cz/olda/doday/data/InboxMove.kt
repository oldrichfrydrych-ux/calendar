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
    typedHere.forEach { to.addGoal(it) }
    flag.edit { it[MOVED] = true }
    return typedHere.size
}
