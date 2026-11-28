package cz.olda.doday.data

import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract.Events
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * A one-off tidy for the duplicates Do-day's own old "this and following" left behind.
 *
 * Until 28 November, cutting a series wrote `UNTIL` into its rule and said nothing about its
 * exception rows — the single occurrences Olda had moved. Those rows are events in their own
 * right, so the provider went on handing them out beside whatever replaced the rest of the
 * series: two Gyms on one Tuesday, for ever.
 *
 * The fix stops new ones. This finds the ones already in his calendars, and it is deliberately
 * the narrowest thing that finds them: an exception whose own series says, in its own rule, that
 * it had already stopped by then. Nothing else can be in that state — an app that shortens a
 * series properly takes its exceptions with it — and nothing that is still part of a running
 * series is ever looked at.
 *
 * Not a screen and not automatic: [orphans] says what it would take, and [remove] takes exactly
 * what it is handed. Deleting from Olda's calendar on a guess is not something to do quietly.
 */
class CalendarTidy(private val context: Context) {

    /** One occurrence that outlived its series: enough of it to recognise before removing it. */
    data class Orphan(
        val eventId: Long,
        val calendarId: Long,
        val title: String,
        /** Where it is now, which is where it shows on screen. */
        val start: LocalDateTime,
        /** The occurrence it replaced, which is the day it doubles up on. */
        val originalStart: LocalDateTime,
        /** The series it belongs to, and that rule's own end. */
        val seriesId: Long,
        val seriesEnded: LocalDateTime,
    )

    private val resolver get() = context.contentResolver

    /** Every exception row whose series had already ended before the occurrence it stands for. */
    suspend fun orphans(): List<Orphan> = withContext(Dispatchers.IO) {
        val found = mutableListOf<Orphan>()
        resolver.query(
            Events.CONTENT_URI,
            arrayOf(
                Events._ID, Events.CALENDAR_ID, Events.TITLE, Events.DTSTART,
                Events.ORIGINAL_ID, Events.ORIGINAL_INSTANCE_TIME, Events.ALL_DAY,
            ),
            "${Events.ORIGINAL_ID} IS NOT NULL AND ${Events.ORIGINAL_INSTANCE_TIME} IS NOT NULL",
            null,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val seriesId = c.getLong(4)
                val originalMs = c.getLong(5)
                val ended = seriesEnd(seriesId) ?: continue
                if (originalMs <= ended) continue
                val zone = if (c.getInt(6) == 1) ZoneOffset.UTC else ZoneId.systemDefault()
                found += Orphan(
                    eventId = c.getLong(0),
                    calendarId = c.getLong(1),
                    title = c.getString(2).orEmpty(),
                    start = LocalDateTime.ofInstant(Instant.ofEpochMilli(c.getLong(3)), zone),
                    originalStart = LocalDateTime.ofInstant(Instant.ofEpochMilli(originalMs), zone),
                    seriesId = seriesId,
                    seriesEnded = LocalDateTime.ofInstant(Instant.ofEpochMilli(ended), zone),
                )
            }
        }
        found.sortedBy { it.originalStart }
    }

    /** Removes exactly what it is handed, and says how many rows went. */
    suspend fun remove(orphans: List<Orphan>): Int = withContext(Dispatchers.IO) {
        orphans.count { orphan ->
            resolver.delete(
                ContentUris.withAppendedId(Events.CONTENT_URI, orphan.eventId),
                null,
                null,
            ) > 0
        }
    }

    /**
     * When this series' rule says it stops, or null when it does not say.
     *
     * Only `UNTIL` is read. A `COUNT` would need the rule expanding to know where it ends, and a
     * rule with no end at all cannot have left anything behind — both answer "leave it alone",
     * which is the safe answer for a tool that deletes.
     */
    private fun seriesEnd(seriesId: Long): Long? = resolver.query(
        ContentUris.withAppendedId(Events.CONTENT_URI, seriesId),
        arrayOf(Events.RRULE),
        null,
        null,
        null,
    )?.use { c ->
        if (!c.moveToFirst()) return@use null
        val until = c.getString(0)
            ?.split(';')
            ?.firstOrNull { it.startsWith("UNTIL=") }
            ?.removePrefix("UNTIL=")
            ?: return@use null
        runCatching {
            LocalDateTime.parse(until, UNTIL).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
    }

    private companion object {
        /** RFC 5545's UTC basic format, which is what Do-day writes. */
        val UNTIL: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    }
}
