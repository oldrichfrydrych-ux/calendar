package cz.olda.doday.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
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
) : InboxSource {

    // Off the main thread: every one of these crosses into another app's process, and a screen
    // collecting it is being drawn.
    override val items: Flow<List<InboxItem>> = flow { emit(readItems()) }.flowOn(Dispatchers.IO)

    override val goals: Flow<List<Goal>> = flow { emit(readGoals()) }.flowOn(Dispatchers.IO)

    override suspend fun add(item: InboxItem) = write {
        // No `_id`: which row this becomes is the task app's to decide, and the id Do-day is
        // holding is either one of its own or a placeholder from the screen that captured it.
        insert(InboxContract.items(authority), item.values())
    }

    override suspend fun remove(id: String) = write(id) { row ->
        delete(InboxContract.item(authority, row), null, null)
    }

    override suspend fun addGoal(goal: Goal) = write {
        insert(InboxContract.goals(authority), goal.values())
    }

    override suspend fun updateGoal(goal: Goal) = write(goal.id) { row ->
        update(InboxContract.goal(authority, row), goal.values(), null, null)
    }

    override suspend fun removeGoal(id: String) = write(id) { row ->
        delete(InboxContract.goal(authority, row), null, null)
    }

    private suspend fun write(call: ContentResolver.() -> Unit) =
        withContext(Dispatchers.IO) { context.contentResolver.call() }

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
        withContext(Dispatchers.IO) { context.contentResolver.call(row) }
    }

    private fun InboxItem.values(): ContentValues = ContentValues().apply {
        put(InboxContract.COL_TITLE, title)
        put(InboxContract.COL_DURATION_MINUTES, lengthMinutes)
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

    private fun readItems(): List<InboxItem> = read(
        InboxContract.items(authority),
        arrayOf(
            InboxContract.COL_ID,
            InboxContract.COL_TITLE,
            InboxContract.COL_DURATION_MINUTES,
            InboxContract.COL_WISHED_FOR_DATE,
            InboxContract.COL_WISHED_FOR_MINUTE,
        ),
        ::itemOf,
    )

    private fun readGoals(): List<Goal> = read(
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
