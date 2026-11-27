package cz.olda.doday.data

/**
 * Which occurrences of a repeating event an edit or a delete touches.
 *
 * Olda's decision, and the spine of Phase 3: a repeating event never changes without being asked
 * about. A non-repeating event is always [ALL], since it has only the one occurrence, and the
 * screens ask nothing.
 */
enum class EditScope {

    /** Only the occurrence that was tapped; the rest of the series stands. */
    OCCURRENCE,

    /** That occurrence and every later one; the series is split in two. */
    THIS_AND_FOLLOWING,

    /** The whole series, from its first occurrence to its last. */
    ALL,
}

/**
 * Writing to the calendar, as the screens see it.
 *
 * A seam of its own rather than more methods on [EventSource], for two reasons. Reading and
 * writing are asked for in different places — most screens only read — and, more practically,
 * nothing could be tested before this existed: `FakeEventSource` can stand in for the provider's
 * answers, but the save and delete it has no methods for live on the concrete
 * `CalendarRepository`, which holds a `Context` and the phone's real calendars. Every screen in
 * this phase is tested against `FakeEventWriter` instead.
 *
 * [occurrenceStart] is the occurrence that was tapped, in epoch milliseconds — the same
 * `beginMillis` the detail route already carries, because a series' own start says nothing about
 * which Tuesday is on screen. It is required for [EditScope.OCCURRENCE] and
 * [EditScope.THIS_AND_FOLLOWING] and ignored for [EditScope.ALL].
 */
interface EventWriter {

    /** The whole series behind an event, for the editor to show; null if it has gone. */
    suspend fun loadDraft(eventId: Long): EventDraft?

    /** Creates when the draft has no id, otherwise changes what [scope] says. Returns the id. */
    suspend fun save(draft: EventDraft, scope: EditScope, occurrenceStart: Long?): Long

    /** Removes what [scope] says: one occurrence, this one onwards, or the series. */
    suspend fun delete(eventId: Long, scope: EditScope, occurrenceStart: Long?)
}
