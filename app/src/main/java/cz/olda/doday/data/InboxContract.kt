package cz.olda.doday.data

import android.net.Uri
import cz.olda.doday.BuildConfig

/**
 * Where the task app's Inbox lives, and what its rows are called.
 *
 * One document describes both halves of this —
 * `docs/superpowers/specs/2026-12-04-inbox-sharing-design.md` — and the task app's provider is
 * the other half. Nothing here may drift from it without that document changing first.
 *
 * Every builder takes the authority rather than reading [DEFAULT_AUTHORITY] itself. That is not
 * ceremony: the task app's debug build has a different application id from its release build, so
 * the authority is never a literal, and a test needs to point these at a provider of its own.
 */
object InboxContract {

    /**
     * The task app's own, declared identically in both manifests.
     *
     * `signature` level, so Android grants it only to an app carrying the same signing
     * certificate — which is why both apps are signed with one key.
     */
    const val PERMISSION: String = "cz.olda.tasks.permission.SHARE_INBOX"

    /** The first version of the contract, and the one that first answers goals. */
    const val GOALS_FROM_VERSION: Int = 1

    const val COL_ID: String = "_id"
    const val COL_TITLE: String = "title"
    const val COL_LENGTH_MINUTES: String = "length_minutes"
    const val COL_TIMES_PER_PERIOD: String = "times_per_period"
    const val COL_PERIOD: String = "period"
    const val COL_DURATION_MINUTES: String = "duration_minutes"
    const val COL_WISHED_FOR_DATE: String = "wished_for_date"
    const val COL_WISHED_FOR_MINUTE: String = "wished_for_minute"
    const val COL_UPDATED_AT: String = "updated_at"
    const val COL_VERSION: String = "version"

    /** The task app on this build: its debug build in debug, its release build in release. */
    val DEFAULT_AUTHORITY: String = BuildConfig.TASK_APP_ID + ".provider"

    /**
     * Tasks with a date, inside a window of local epoch days.
     *
     * [from] and [to] are inclusive and only travel when both are given. Without them this means
     * every dated task ever written, which a backup would want and no screen does: a provider
     * query crosses a process boundary, and Agenda asks on every scroll.
     */
    fun tasks(authority: String, from: Long? = null, to: Long? = null): Uri {
        val all = base(authority, "tasks")
        if (from == null || to == null) return all
        return all.buildUpon()
            .appendQueryParameter("from", from.toString())
            .appendQueryParameter("to", to.toString())
            .build()
    }

    /** Someday lines: no date of their own, and not goals. */
    fun items(authority: String): Uri = base(authority, "items")

    fun item(authority: String, id: Long): Uri = Uri.withAppendedPath(items(authority), id.toString())

    fun goals(authority: String): Uri = base(authority, "goals")

    fun goal(authority: String, id: Long): Uri = Uri.withAppendedPath(goals(authority), id.toString())

    /** One row, one [COL_VERSION] Int, so a half-shipped task app is read rather than guessed at. */
    fun version(authority: String): Uri = base(authority, "version")

    private fun base(authority: String, path: String): Uri =
        Uri.Builder().scheme("content").authority(authority).appendPath(path).build()
}
