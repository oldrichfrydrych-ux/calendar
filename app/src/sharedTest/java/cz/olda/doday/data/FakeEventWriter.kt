package cz.olda.doday.data

/**
 * An [EventWriter] that writes nothing and remembers everything, so a screen can be tested
 * without touching Olda's calendar.
 *
 * It records the scope and the occurrence it was given, not just the draft: the thing most worth
 * protecting in this phase is that a sheet asking to change one Tuesday says so, and a fake that
 * only kept the draft would let that go unnoticed.
 */
class FakeEventWriter(
    private val drafts: Map<Long, EventDraft> = emptyMap(),
    /** When true every write throws, which is how a screen's failure path is reached. */
    private val fails: Boolean = false,
) : EventWriter {

    data class Saved(val draft: EventDraft, val scope: EditScope, val occurrenceStart: Long?)

    data class Deleted(val eventId: Long, val scope: EditScope, val occurrenceStart: Long?)

    val saved = mutableListOf<Saved>()

    val deleted = mutableListOf<Deleted>()

    /** The id handed back for a created event, so a caller can be followed afterwards. */
    var nextId: Long = 1

    override suspend fun loadDraft(eventId: Long): EventDraft? = drafts[eventId]

    override suspend fun save(draft: EventDraft, scope: EditScope, occurrenceStart: Long?): Long {
        if (fails) throw IllegalStateException("the calendar refused the write")
        saved += Saved(draft, scope, occurrenceStart)
        return draft.eventId ?: nextId++
    }

    override suspend fun delete(eventId: Long, scope: EditScope, occurrenceStart: Long?) {
        if (fails) throw IllegalStateException("the calendar refused the write")
        deleted += Deleted(eventId, scope, occurrenceStart)
    }
}
