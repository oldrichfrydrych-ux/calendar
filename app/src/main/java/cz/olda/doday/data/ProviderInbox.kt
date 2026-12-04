package cz.olda.doday.data

import android.content.Context
import android.database.Cursor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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

    override val items: Flow<List<InboxItem>> = flow { emit(readItems()) }

    override val goals: Flow<List<Goal>> = flow { emit(readGoals()) }

    override suspend fun add(item: InboxItem): Unit = TODO("Task 3")

    override suspend fun remove(id: String): Unit = TODO("Task 3")

    override suspend fun addGoal(goal: Goal): Unit = TODO("Task 3")

    override suspend fun updateGoal(goal: Goal): Unit = TODO("Task 3")

    override suspend fun removeGoal(id: String): Unit = TODO("Task 3")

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
        uri: android.net.Uri,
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
