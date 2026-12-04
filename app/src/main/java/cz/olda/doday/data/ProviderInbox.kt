package cz.olda.doday.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import cz.olda.doday.widget.refreshWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The Inbox as the task app keeps it, read and written across a `ContentProvider`.
 *
 * The contract both apps obey is `InboxContract` and
 * `docs/superpowers/specs/2026-12-04-inbox-sharing-design.md`; this class is only the near side
 * of it. A row Do-day cannot make sense of costs that row and nothing else: a goal whose period
 * this build has never heard of, or whose title is blank, is left out rather than guessed at,
 * because a blank title would match every event in his calendar.
 */
class ProviderInbox(
    private val context: Context,
    private val authority: String = InboxContract.DEFAULT_AUTHORITY,
    /**
     * What to poke when a goal is written, as `LocalInbox` has always done: Cíle counts goals,
     * and a card still counting a goal he has deleted is worse than a card that is a minute
     * late. A parameter so a test can watch it fire.
     */
    private val pokeWidgets: (Context) -> Unit = ::refreshWidgets,
) : InboxSource {

    /** The last lists that were read whole, so one bad refresh does not empty a screen. */
    @Volatile private var lastItems: List<InboxItem> = emptyList()

    @Volatile private var lastGoals: List<Goal> = emptyList()

    // Off the main thread: every one of these crosses into another app's process, and a screen
    // collecting it is being drawn.
    override val availability: Flow<InboxAvailability> =
        flow { emit(readAvailability()) }.flowOn(Dispatchers.IO)

    override val items: Flow<List<InboxItem>> = watching(InboxContract.items(authority)) {
        readItems()
    }

    override val goals: Flow<List<Goal>> = watching(InboxContract.goals(authority)) { readGoals() }

    /**
     * What is there now, and again whenever the task app says it has changed.
     *
     * Olda ticks something off over there and comes back here: the counts have to be right
     * already, not after a pull or a tab switch. One `ContentObserver` per kind, registered when
     * a screen starts collecting and let go the moment it stops — an observer outliving its
     * screen is a leak that keeps reading another app's database for nobody.
     */
    private fun <T> watching(uri: Uri, read: () -> List<T>): Flow<List<T>> =
        changesTo(uri).map { read() }.flowOn(Dispatchers.IO)

    /**
     * Unit now, and Unit again every time the task app says that address has changed.
     *
     * The reading deliberately happens elsewhere, in [watching]'s `map`. A `ContentObserver`
     * with no handler is called on a binder thread, and a binder thread carries the identity of
     * whoever made the call into this process — the system, here, not Do-day. A provider query
     * from inside the callback is therefore checked against that identity and refused: the first
     * run of this came back `NOT_PERMITTED` on every change, with the right permission held all
     * along. Conflated, so a sync that rewrites fifty rows costs one re-read.
     */
    private fun changesTo(uri: Uri): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        // Descendants too: the task app notifies the row it touched, not the list.
        //
        // Guarded, because with no task app on the phone this is not a quiet no-op: asking to
        // watch an authority nothing answers is refused outright — "Failed to find provider …
        // expected to find a valid ContentProvider for this authority" — and that would have
        // taken down every screen and every widget that reads the Inbox. The read below still
        // happens; there is simply nothing that could tell us it has changed.
        val watching = runCatching {
            context.contentResolver.registerContentObserver(uri, true, observer)
        }.isSuccess
        trySend(Unit)
        awaitClose {
            if (watching) {
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }.buffer(Channel.CONFLATED)

    override suspend fun add(item: InboxItem) = write {
        // No `_id`: which row this becomes is the task app's to decide, and the id Do-day is
        // holding is either one of its own or a placeholder from the screen that captured it.
        insert(InboxContract.items(authority), item.values())
    }

    override suspend fun remove(id: String) = write(id) { row ->
        delete(InboxContract.item(authority, row), null, null)
    }

    override suspend fun addGoal(goal: Goal) {
        write { insert(InboxContract.goals(authority), goal.values()) }
        pokeWidgets(context)
    }

    override suspend fun updateGoal(goal: Goal) {
        write(goal.id) { row -> update(InboxContract.goal(authority, row), goal.values(), null, null) }
        pokeWidgets(context)
    }

    override suspend fun removeGoal(id: String) {
        write(id) { row -> delete(InboxContract.goal(authority, row), null, null) }
        pokeWidgets(context)
    }

    /**
     * One call into the task app, which is allowed to fail and not allowed to crash.
     *
     * `query` answers null when nothing is behind the authority; `insert`, `update` and `delete`
     * do not — they throw `IllegalArgumentException("Unknown URL …")`, and a provider that is
     * there but signed with another key throws `SecurityException`. Both of those arrive inside
     * a coroutine a screen launched, where an escape takes the whole app down: typing a goal on
     * a phone with no task app would have crashed Do-day, which is the one thing the spec says
     * must never happen. A refused write is a write that did not happen, and the screen Olda is
     * looking at already says why.
     */
    private suspend fun write(call: ContentResolver.() -> Unit) {
        withContext(Dispatchers.IO) { runCatching { context.contentResolver.call() } }
    }

    /**
     * The same, for a call that addresses one row.
     *
     * An id that is not a number belongs to no row the task app has — a stand-in from before the
     * switch, or one of the local Inbox's — and there is nothing to write. That is Do-day's bug
     * to fix if it ever happens, not Olda's screen to break, so it passes in silence. A row that
     * is already gone, because the task app deleted it a moment ago, is no error either: the
     * count comes back 0 and nobody is told off.
     */
    private suspend fun write(id: String, call: ContentResolver.(Long) -> Unit) {
        val row = id.toLongOrNull() ?: return
        withContext(Dispatchers.IO) { runCatching { context.contentResolver.call(row) } }
    }

    private fun InboxItem.values(): ContentValues = ContentValues().apply {
        put(InboxContract.COL_TITLE, title)
        // Left out where nobody said how long, so it comes back the same way it went: the task
        // app stores no duration and `itemOf` reads that absence as zero again. Sending a zero
        // would be a stored claim that the thing takes no time.
        if (lengthMinutes > 0) put(InboxContract.COL_DURATION_MINUTES, lengthMinutes)
        // Left out entirely rather than sent as null, so a task app that stores a wish and one
        // that does not both see the same thing: a line with no day attached.
        wishedFor?.let {
            put(InboxContract.COL_WISHED_FOR_DATE, it.toLocalDate().toEpochDay())
            put(InboxContract.COL_WISHED_FOR_MINUTE, it.toLocalTime().toSecondOfDay() / 60)
        }
    }

    private fun Goal.values(): ContentValues = ContentValues().apply {
        put(InboxContract.COL_TITLE, title)
        put(InboxContract.COL_LENGTH_MINUTES, lengthMinutes)
        put(InboxContract.COL_TIMES_PER_PERIOD, timesPerPeriod)
        put(InboxContract.COL_PERIOD, period.name)
    }

    /**
     * Which of the four states the task app is in, asked of its `version` row.
     *
     * A null cursor means nothing answers that authority: no task app, or one too old to have a
     * provider at all. A `SecurityException` means it is there and Android refused us — the one
     * permission the two apps share is `signature` level, so this is two different signing keys
     * and nothing Olda can grant. A cursor that comes back without a version to read is a
     * provider that exists but will not say what it speaks, and is treated as the oldest thing
     * it could be: tasks, no goals.
     */
    private fun readAvailability(): InboxAvailability = try {
        context.contentResolver.query(
            InboxContract.version(authority),
            arrayOf(InboxContract.COL_VERSION),
            null,
            null,
            null,
        )?.use { cursor ->
            val version = if (cursor.moveToFirst()) cursor.int(InboxContract.COL_VERSION) else null
            if (version == null || version < InboxContract.GOALS_FROM_VERSION) {
                InboxAvailability.NO_GOALS_YET
            } else {
                InboxAvailability.READY
            }
        } ?: InboxAvailability.NOT_INSTALLED
    } catch (refused: SecurityException) {
        InboxAvailability.NOT_PERMITTED
    } catch (wentWrong: RuntimeException) {
        // Anything else the other app throws at us — a `UriMatcher` that has never heard of
        // `version` answers with `IllegalArgumentException`, which is exactly what a task app
        // older than this contract would do. Treated as the oldest thing it could be rather
        // than allowed out of the flow the Inbox screen is collecting, where it would take the
        // screen down instead of explaining itself.
        InboxAvailability.NO_GOALS_YET
    }

    private fun readItems(): List<InboxItem> = keeping(lastItems) {
        read(
            InboxContract.items(authority),
            arrayOf(
                InboxContract.COL_ID,
                InboxContract.COL_TITLE,
                InboxContract.COL_DURATION_MINUTES,
                InboxContract.COL_WISHED_FOR_DATE,
                InboxContract.COL_WISHED_FOR_MINUTE,
            ),
            ::itemOf,
        ).also { lastItems = it }
    }

    /**
     * No goals at all unless the task app says it speaks them.
     *
     * Asking anyway would mean learning by exception on every read, and a task app that has not
     * shipped goals answers that URI with whatever it does with an address it has never heard
     * of.
     */
    private fun readGoals(): List<Goal> = keeping(lastGoals) {
        if (readAvailability() != InboxAvailability.READY) {
            emptyList()
        } else {
            readGoalRows().also { lastGoals = it }
        }
    }

    /**
     * A read that went wrong leaves the screen as it was.
     *
     * Not `SecurityException`, which [availability] answers with a line of its own, and not a
     * row Do-day could not make sense of, which [goalOf] and [itemOf] drop one at a time: this
     * is the provider dying mid-cursor or the task app being updated underneath us. One bad
     * refresh is not a broken Inbox, and an Inbox that blinks empty and comes back looks like
     * lost work.
     */
    private fun <T> keeping(lastGood: List<T>, read: () -> List<T>): List<T> = try {
        read()
    } catch (wentWrong: RuntimeException) {
        lastGood
    }

    private fun readGoalRows(): List<Goal> = read(
        InboxContract.goals(authority),
        arrayOf(
            InboxContract.COL_ID,
            InboxContract.COL_TITLE,
            InboxContract.COL_LENGTH_MINUTES,
            InboxContract.COL_TIMES_PER_PERIOD,
            InboxContract.COL_PERIOD,
        ),
        ::goalOf,
    )

    private fun <T> read(
        uri: Uri,
        columns: Array<String>,
        of: (Cursor) -> T?,
    ): List<T> =
        context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
            buildList { while (cursor.moveToNext()) of(cursor)?.let { add(it) } }
        } ?: emptyList()

    private fun itemOf(cursor: Cursor): InboxItem? {
        val id = cursor.long(InboxContract.COL_ID) ?: return null
        val title = cursor.text(InboxContract.COL_TITLE) ?: return null
        val day = cursor.long(InboxContract.COL_WISHED_FOR_DATE)
        val minute = cursor.int(InboxContract.COL_WISHED_FOR_MINUTE)
        return InboxItem(
            id = id.toString(),
            title = title,
            lengthMinutes = cursor.int(InboxContract.COL_DURATION_MINUTES) ?: 0,
            wishedFor = if (day != null && minute != null) {
                LocalDate.ofEpochDay(day).atStartOfDay().plusMinutes(minute.toLong())
            } else {
                null
            },
        )
    }

    private fun goalOf(cursor: Cursor): Goal? {
        val id = cursor.long(InboxContract.COL_ID) ?: return null
        val title = cursor.text(InboxContract.COL_TITLE)?.trim()
        if (title.isNullOrEmpty()) return null
        val period = GoalPeriod.entries.firstOrNull { it.name == cursor.text(InboxContract.COL_PERIOD) }
            ?: return null
        return Goal(
            id = id.toString(),
            title = title,
            lengthMinutes = cursor.int(InboxContract.COL_LENGTH_MINUTES) ?: 0,
            timesPerPeriod = cursor.int(InboxContract.COL_TIMES_PER_PERIOD) ?: 1,
            period = period,
        )
    }
}

/**
 * Which column to read, or null when there is nothing to read there.
 *
 * Null both when the column holds SQL null and when the cursor has no such column at all: a task
 * app older or newer than this build may answer with fewer columns than were asked for, and
 * `getColumnIndexOrThrow` would turn that into a crash in the middle of drawing a screen.
 */
private fun Cursor.at(column: String): Int? =
    getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }

private fun Cursor.text(column: String): String? = at(column)?.let { getString(it) }

private fun Cursor.int(column: String): Int? = at(column)?.let { getInt(it) }

private fun Cursor.long(column: String): Long? = at(column)?.let { getLong(it) }
