package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDateTime

/**
 * Something Olda typed that is not an event yet.
 *
 * It keeps a length rather than a time, because that is what the Inbox is for: things that
 * need a slot rather than things that have one. [wishedFor] is the day and time his line
 * mentioned, if it did — a wish, not a commitment, and what Phase 5's Plán will turn into real
 * time by dragging it into a gap.
 */
data class InboxItem(
    val id: String,
    val title: String,
    val lengthMinutes: Int,
    val wishedFor: LocalDateTime? = null,
)

/** How often a goal comes round. */
enum class GoalPeriod { WEEK, MONTH }

/**
 * Something Olda wants to do again and again.
 *
 * Not an event and not a captured line: a goal has no day of its own, only a length and how
 * often it should happen. Phase 4 counts it from his calendar — any event whose title contains
 * the goal's title counts — and suggests a slot for the ones that are behind.
 */
data class Goal(
    val id: String,
    val title: String,
    val lengthMinutes: Int,
    val timesPerPeriod: Int,
    val period: GoalPeriod,
)

/**
 * Whether the Inbox can be reached at all, and if not, why not.
 *
 * Four states, because they are four different things to tell Olda and only one of them is his
 * to do anything about. [NOT_INSTALLED] is the task app missing from the phone; [NOT_PERMITTED]
 * is both apps there but signed with different keys, so Android refuses the one permission they
 * share; [NO_GOALS_YET] is a task app that keeps tasks but is older than the goals half of the
 * contract, which Do-day then treats as having no goals rather than learning by exception.
 */
enum class InboxAvailability { READY, NOT_INSTALLED, NOT_PERMITTED, NO_GOALS_YET }

/**
 * Where captured lines and standing goals go.
 *
 * An interface because the Inbox belongs to the task app in the long run, as `CLAUDE.md` says:
 * Do-day codes against this and runs on a local stand-in until that app shares its data, so
 * Phase 6 can swap the implementation without touching a screen.
 */
interface InboxSource {

    /**
     * An Inbox that lives in this app can always be reached, so only the shared one overrides
     * this.
     */
    val availability: Flow<InboxAvailability> get() = flowOf(InboxAvailability.READY)

    val items: Flow<List<InboxItem>>

    suspend fun add(item: InboxItem)

    suspend fun remove(id: String)

    val goals: Flow<List<Goal>>

    suspend fun addGoal(goal: Goal)

    /** Replaces the stored goal with the same id; a goal that is not there is left alone. */
    suspend fun updateGoal(goal: Goal)

    suspend fun removeGoal(id: String)
}
