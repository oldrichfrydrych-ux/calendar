package cz.olda.doday.data

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * The arithmetic of cutting a repeating event in two.
 *
 * "This and all following" is not an operation a calendar provider has: it is the old series
 * told to stop just before the occurrence Olda changed, plus a new series starting at it. The
 * rules below are what keeps that from losing anything — the days of the week a rule names, the
 * number of times it was supposed to run, the end date it already had.
 *
 * Pure `java.time`, with the zone passed in: no `android.*`, so the one piece of this phase most
 * likely to be subtly wrong is testable without a phone.
 */

/** RFC 5545 wants `UNTIL` as a UTC instant in basic format. */
private val until: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

/**
 * [rawRrule] told to stop one second before [lastStart], which is the first occurrence that
 * belongs to the *new* series.
 *
 * Any `COUNT` goes: a count left in the head would be spent on occurrences the head no longer
 * has, and the same count in the tail would run the event more times than it ever promised. The
 * tail takes the remainder instead — see [withCount]. An `UNTIL` the rule already carried is
 * replaced, since this cut is always the earlier of the two ends.
 */
fun truncatedRrule(rawRrule: String, lastStart: LocalDateTime, zone: ZoneId): String {
    val stop = lastStart.atZone(zone).toInstant().minusSeconds(1).atZone(ZoneOffset.UTC)
    val parts = rawRrule.split(';')
        .filter { it.isNotBlank() }
        .filterNot { it.startsWith("COUNT=") || it.startsWith("UNTIL=") }
    return (parts + ("UNTIL=" + until.format(stop))).joinToString(";")
}

/** How many times [rawRrule] says it runs, or null when it runs until told otherwise. */
fun countOf(rawRrule: String): Int? = rawRrule.split(';')
    .firstOrNull { it.startsWith("COUNT=") }
    ?.removePrefix("COUNT=")
    ?.toIntOrNull()

/** [rawRrule] with its count set to [count], for the tail of a split series. */
fun withCount(rawRrule: String, count: Int): String {
    val parts = rawRrule.split(';').filter { it.isNotBlank() && !it.startsWith("COUNT=") }
    return (parts + "COUNT=$count").joinToString(";")
}

/**
 * Whether the occurrence being changed is the series' own first one.
 *
 * Then there is nothing in front of the cut, so it is not a split: it is an edit of the whole
 * series. Cutting anyway would set an end before the start and leave an empty series behind.
 */
fun occurrenceIsFirst(seriesStart: LocalDateTime, occurrenceStart: LocalDateTime): Boolean =
    seriesStart == occurrenceStart
