package cz.olda.doday.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/**
 * The task app's side of the Inbox contract, standing in until that app has it.
 *
 * It lives in the debug build and never in the release one, because instrumentation runs inside
 * the app's own process: a provider declared in the test APK is hosted in a second process, where
 * the rows a test has just set do not exist. Here, every test in this plan exercises the whole
 * crossing — projection, cursor, null columns, `SecurityException` — rather than a mapping
 * function called by hand. What it answers is whatever a test put in [itemRows], [goalRows] and
 * [version]; what Do-day writes lands in [writes].
 *
 * The rows are plain arrays in the contract's column order, because that is what a cursor is.
 */
class FakeInboxProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        if (throwSecurity) throw SecurityException("the fake provider was told to refuse")
        return when (matcher.match(uri)) {
            TASKS, ITEMS -> cursorOf(ITEM_COLUMNS, itemRows)
            // A task app that answers goals without a title column at all: Do-day must not read
            // a column that is not there. The rows a test sets are then one value short too.
            GOALS -> {
                goalReads++
                cursorOf(
                    if (omitGoalTitleColumn) {
                        GOAL_COLUMNS.filterNot { it == InboxContract.COL_TITLE }.toTypedArray()
                    } else {
                        GOAL_COLUMNS
                    },
                    goalRows,
                )
            }
            // A task app older than this contract, whose own UriMatcher has never heard of
            // `version` and says so the way providers do: with a throw, not a null.
            VERSION -> if (versionUriUnknown) {
                throw IllegalArgumentException("Unknown URI $uri")
            } else {
                version?.let {
                    MatrixCursor(arrayOf(InboxContract.COL_VERSION), 1).apply { addRow(listOf(it)) }
                }
            }
            else -> null
        }
    }

    /**
     * Keep what it is given, so a test can read back what Do-day wrote.
     *
     * [insertsThatLand] is how a test plays a provider that takes a row and keeps nothing —
     * which a real one does by answering null, and which must not let the goal move be
     * recorded as done.
     */
    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        if (throwSecurity) throw SecurityException("the fake provider was told to refuse")
        writes += Write(uri, values, "insert")
        val allowed = insertsThatLand
        if (allowed != null && landed >= allowed) return null
        landed++
        val id = nextId++
        val row: Array<Any?> = when (matcher.match(uri)) {
            GOALS -> arrayOf(
                id,
                values?.getAsString(InboxContract.COL_TITLE),
                values?.getAsInteger(InboxContract.COL_LENGTH_MINUTES),
                values?.getAsInteger(InboxContract.COL_TIMES_PER_PERIOD),
                values?.getAsString(InboxContract.COL_PERIOD),
                1L,
            )
            else -> arrayOf(
                id,
                values?.getAsString(InboxContract.COL_TITLE),
                values?.getAsInteger(InboxContract.COL_DURATION_MINUTES),
                values?.getAsLong(InboxContract.COL_WISHED_FOR_DATE),
                values?.getAsInteger(InboxContract.COL_WISHED_FOR_MINUTE),
                1L,
            )
        }
        if (matcher.match(uri) == GOALS) {
            goalRows = goalRows + listOf(row)
        } else {
            itemRows = itemRows + listOf(row)
        }
        return Uri.withAppendedPath(uri, id.toString())
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        if (throwSecurity) throw SecurityException("the fake provider was told to refuse")
        writes += Write(uri, values, "update")
        return deletedRows ?: 1
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        if (throwSecurity) throw SecurityException("the fake provider was told to refuse")
        writes += Write(uri, null, "delete")
        return deletedRows ?: 1
    }

    private fun cursorOf(columns: Array<String>, rows: List<Array<Any?>>): Cursor =
        MatrixCursor(columns, rows.size).apply { rows.forEach { addRow(it.asList()) } }

    /** One call Do-day made, kept so a test can say what it asked for. */
    data class Write(val uri: Uri, val values: ContentValues?, val method: String)

    companion object {

        const val AUTHORITY: String = "cz.olda.doday.test.inbox"

        var itemRows: List<Array<Any?>> = emptyList()
        var goalRows: List<Array<Any?>> = emptyList()
        var version: Int? = InboxContract.GOALS_FROM_VERSION
        var throwSecurity: Boolean = false
        var omitGoalTitleColumn: Boolean = false
        val writes: MutableList<Write> = mutableListOf()

        /** How many times a goals read reached this provider, so a test can prove one did not. */
        var goalReads: Int = 0

        /** How many rows an update or a delete says it touched; 1 unless a test says otherwise. */
        var deletedRows: Int? = null

        /** A provider too old to know the `version` address, which it reports with a throw. */
        var versionUriUnknown: Boolean = false

        /** How many inserts actually keep their row; null means all of them do. */
        var insertsThatLand: Int? = null

        private var landed: Int = 0

        private var nextId: Long = 100

        fun reset() {
            itemRows = emptyList()
            goalRows = emptyList()
            version = InboxContract.GOALS_FROM_VERSION
            throwSecurity = false
            omitGoalTitleColumn = false
            deletedRows = null
            versionUriUnknown = false
            insertsThatLand = null
            landed = 0
            goalReads = 0
            nextId = 100
            writes.clear()
        }

        private val ITEM_COLUMNS = arrayOf(
            InboxContract.COL_ID,
            InboxContract.COL_TITLE,
            InboxContract.COL_DURATION_MINUTES,
            InboxContract.COL_WISHED_FOR_DATE,
            InboxContract.COL_WISHED_FOR_MINUTE,
            InboxContract.COL_UPDATED_AT,
        )

        private val GOAL_COLUMNS = arrayOf(
            InboxContract.COL_ID,
            InboxContract.COL_TITLE,
            InboxContract.COL_LENGTH_MINUTES,
            InboxContract.COL_TIMES_PER_PERIOD,
            InboxContract.COL_PERIOD,
            InboxContract.COL_UPDATED_AT,
        )

        private const val TASKS = 1
        private const val ITEMS = 2
        private const val GOALS = 3
        private const val VERSION = 4

        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "tasks", TASKS)
            addURI(AUTHORITY, "items", ITEMS)
            addURI(AUTHORITY, "items/#", ITEMS)
            addURI(AUTHORITY, "goals", GOALS)
            addURI(AUTHORITY, "goals/#", GOALS)
            addURI(AUTHORITY, "version", VERSION)
        }
    }
}
