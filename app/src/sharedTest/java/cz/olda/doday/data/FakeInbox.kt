package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An Inbox held in memory, so a screen can be tested without DataStore or a `Context`. */
class FakeInbox(
    initial: List<InboxItem> = emptyList(),
    initialGoals: List<Goal> = emptyList(),
    /** Which of the four states the screen should be drawn in. */
    private val reach: InboxAvailability = InboxAvailability.READY,
) : InboxSource {

    private val state = MutableStateFlow(initial)

    private val goalState = MutableStateFlow(initialGoals)

    override val availability: Flow<InboxAvailability> = MutableStateFlow(reach).asStateFlow()

    override val items: Flow<List<InboxItem>> = state.asStateFlow()

    override suspend fun add(item: InboxItem) {
        state.value = state.value + item
    }

    override suspend fun remove(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }

    override val goals: Flow<List<Goal>> = goalState.asStateFlow()

    override suspend fun addGoal(goal: Goal) {
        goalState.value = goalState.value + goal
    }

    override suspend fun updateGoal(goal: Goal) {
        goalState.value = goalState.value.map { if (it.id == goal.id) goal else it }
    }

    override suspend fun removeGoal(id: String) {
        goalState.value = goalState.value.filterNot { it.id == id }
    }
}
