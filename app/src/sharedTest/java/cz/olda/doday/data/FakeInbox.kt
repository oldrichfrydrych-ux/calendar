package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An Inbox held in memory, so a screen can be tested without DataStore or a `Context`. */
class FakeInbox(initial: List<InboxItem> = emptyList()) : InboxSource {

    private val state = MutableStateFlow(initial)

    override val items: Flow<List<InboxItem>> = state.asStateFlow()

    override suspend fun add(item: InboxItem) {
        state.value = state.value + item
    }

    override suspend fun remove(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }
}
