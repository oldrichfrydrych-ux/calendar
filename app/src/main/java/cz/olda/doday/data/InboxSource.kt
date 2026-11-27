package cz.olda.doday.data

import kotlinx.coroutines.flow.Flow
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

/**
 * Where captured lines go.
 *
 * An interface because the Inbox belongs to the task app in the long run, as `CLAUDE.md` says:
 * Do-day codes against this and runs on a local stand-in until that app shares its data, so
 * Phase 6 can swap the implementation without touching a screen.
 */
interface InboxSource {

    val items: Flow<List<InboxItem>>

    suspend fun add(item: InboxItem)

    suspend fun remove(id: String)
}
