package cz.olda.doday.ui.quickadd

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * What kind of thing a recognised piece of the line turned out to be.
 *
 * The sheet colours these and lets Olda tap one to take it back, so the kinds are the ones a
 * person would point at, not the parser's internal steps.
 */
enum class SpanKind { DAY, TIME, RANGE, LENGTH }

/** A piece of the line the parser claimed, and what it read it as. */
data class QuickAddSpan(val range: IntRange, val kind: SpanKind)

/**
 * A line of quick-add, read.
 *
 * [title] is whatever was left once the recognised pieces were lifted out — which is the only
 * rule that fits Olda's own typing, where the title lands first as often as last.
 */
data class QuickAdd(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val spans: List<QuickAddSpan>,
)

/** How long an event is when the line says nothing about it. */
private const val DEFAULT_MINUTES = 60L

/**
 * Reads one line of Czech into an event.
 *
 * Czech only, and deliberately small: it knows the patterns Olda's own three example lines
 * needed and nothing else. A line it cannot read at all is not an error — the whole line becomes
 * the title at the prefilled time — because a capture box that rejects what you typed is worse
 * than one that files it imperfectly.
 *
 * @param now the clock, passed in rather than read, so every rule is testable at a fixed instant.
 * @param prefill the day and time the + button offered, used for whatever the line leaves out.
 * @param ignore spans Olda has tapped back into plain text; they are read as title, not as data.
 */
fun parseQuickAdd(
    text: String,
    now: LocalDateTime,
    prefill: LocalDateTime,
    ignore: List<IntRange> = emptyList(),
): QuickAdd {
    val folded = text.fold()
    val claimed = mutableListOf<Claim>()

    // Order matters where two patterns could read the same characters: a date's "3.12." must be
    // claimed before anything looks for a lone number in it, and a range before a single time.
    for (finder in finders) {
        for (match in finder.pattern.findAll(folded)) {
            val range = match.range
            if (claimed.any { it.span.range.overlaps(range) }) continue
            if (ignore.any { it.overlaps(range) }) continue
            val read = finder.read(match) ?: continue
            claimed += Claim(QuickAddSpan(range, finder.kind), read, finder.weak)
        }
    }
    // A bare number is only an hour when nothing said the time properly. "gym v pondělí 18" is
    // a time; the 2 in "Blok 2 zítra v 15" is part of a title, and the "v 15" is what proves it.
    if (claimed.any { !it.weak && (it.read is Read.Range || it.read is Read.Time) }) {
        claimed.removeAll { it.weak }
    }

    val date = claimed.firstOrNull { it.read is Read.Day }?.read as Read.Day?
    val range = claimed.firstOrNull { it.read is Read.Range }?.read as Read.Range?
    val time = claimed.firstOrNull { it.read is Read.Time }?.read as Read.Time?
    val length = claimed.firstOrNull { it.read is Read.Length }?.read as Read.Length?

    val startTime = range?.from ?: time?.at ?: prefill.toLocalTime()
    val startDate = when {
        date != null -> date.on(now.toLocalDate(), startTime, now)
        // A time with no day means today while that hour is still ahead of us, and tomorrow once
        // it has gone. Never a time in the past: that is never what anybody means.
        range != null || time != null ->
            now.toLocalDate().let { if (LocalDateTime.of(it, startTime) < now) it.plusDays(1) else it }
        else -> prefill.toLocalDate()
    }

    val start = LocalDateTime.of(startDate, startTime)
    val end = when {
        // A range is more specific than a length, so where a line has both the range wins.
        range != null -> LocalDateTime.of(startDate, range.to)
            .let { if (it <= start) it.plusDays(1) else it }
        length != null -> start.plusMinutes(length.minutes)
        else -> start.plusMinutes(DEFAULT_MINUTES)
    }

    val spans = claimed.map { it.span }.sortedBy { it.range.first }
    return QuickAdd(title = text.without(spans), start = start, end = end, spans = spans)
}

private class Claim(val span: QuickAddSpan, val read: Read, val weak: Boolean = false)

private sealed interface Read {

    /** A day, which still needs a time before it knows which week it is in. */
    class Day(private val resolve: (LocalDate, LocalTime, LocalDateTime) -> LocalDate) : Read {
        fun on(today: LocalDate, at: LocalTime, now: LocalDateTime) = resolve(today, at, now)
    }

    class Time(val at: LocalTime) : Read

    class Range(val from: LocalTime, val to: LocalTime) : Read

    class Length(val minutes: Long) : Read
}

private class Finder(
    val kind: SpanKind,
    val pattern: Regex,
    /** True for a reading so easily mistaken that anything firmer beats it. */
    val weak: Boolean = false,
    val read: (MatchResult) -> Read?,
)

/**
 * The weekday words, in the forms Czech actually uses: the nominative, and the accusative it
 * takes after "v" or "ve".
 *
 * Written out rather than matched by a stem. A stem followed by "anything" made every word that
 * merely begins like a weekday into one — "čtvrtletí" was Thursday, "ve středisku" Wednesday,
 * "nedělat" Sunday — and each of those also took a word out of the title.
 */
private val weekdays = listOf(
    "pondeli" to DayOfWeek.MONDAY,
    "pondelek" to DayOfWeek.MONDAY,
    "pondelku" to DayOfWeek.MONDAY,
    "utery" to DayOfWeek.TUESDAY,
    "uterek" to DayOfWeek.TUESDAY,
    "streda" to DayOfWeek.WEDNESDAY,
    "stredu" to DayOfWeek.WEDNESDAY,
    "stredy" to DayOfWeek.WEDNESDAY,
    "ctvrtek" to DayOfWeek.THURSDAY,
    "ctvrtka" to DayOfWeek.THURSDAY,
    "ctvrtku" to DayOfWeek.THURSDAY,
    "patek" to DayOfWeek.FRIDAY,
    "patka" to DayOfWeek.FRIDAY,
    "patku" to DayOfWeek.FRIDAY,
    "sobota" to DayOfWeek.SATURDAY,
    "sobotu" to DayOfWeek.SATURDAY,
    "soboty" to DayOfWeek.SATURDAY,
    "nedele" to DayOfWeek.SUNDAY,
    "nedeli" to DayOfWeek.SUNDAY,
)

private val finders: List<Finder> = listOf(
    // 3.12., 3. 12., 3.12.2026
    Finder(SpanKind.DAY, Regex("""\b(\d{1,2})\.\s?(\d{1,2})\.(\d{4})?""")) { m ->
        val day = m.groupValues[1].toInt()
        val month = m.groupValues[2].toInt()
        val year = m.groupValues[3].toIntOrNull()
        if (month !in 1..12 || day !in 1..31) return@Finder null
        Read.Day { today, at, clock ->
            val thisYear = runCatching { LocalDate.of(year ?: today.year, month, day) }
                .getOrNull() ?: return@Day today
            // Without a year, the next one ahead: a date already past this year means next.
            if (year == null && LocalDateTime.of(thisYear, at) < clock) thisYear.plusYears(1)
            else thisYear
        }
    },
    Finder(SpanKind.DAY, Regex("""\b(dnes|zitra|pozitri)\b""")) { m ->
        val days = when (m.groupValues[1]) {
            "dnes" -> 0L
            "zitra" -> 1L
            else -> 2L
        }
        Read.Day { today, _, _ -> today.plusDays(days) }
    },
    Finder(
        SpanKind.DAY,
        // Longest first, so "pondelek" is not read as "pondeli" with a stray "ek" left in the
        // title, and the word has to end where the weekday ends.
        Regex(
            """\b(?:ve?\s)?(""" +
                weekdays.map { it.first }.sortedByDescending { it.length }.joinToString("|") +
                """)\b""",
        ),
    ) { m ->
        val wanted = weekdays.first { m.groupValues[1] == it.first }.second
        Read.Day { today, at, clock ->
            // The nearest such weekday whose start has not already gone: typed on Monday
            // morning "v pondělí 18" is today, typed on Monday evening it is next week.
            var day = today
            while (day.dayOfWeek != wanted || LocalDateTime.of(day, at) < clock) day = day.plusDays(1)
            day
        }
    },
    // 18-19:30, 9:00–10:30
    Finder(
        SpanKind.RANGE,
        Regex("""\b(\d{1,2})(?::(\d{2}))?\s?[-–]\s?(\d{1,2})(?::(\d{2}))?\b"""),
    ) { m ->
        val from = time(m.groupValues[1], m.groupValues[2]) ?: return@Finder null
        val to = time(m.groupValues[3], m.groupValues[4]) ?: return@Finder null
        Read.Range(from, to)
    },
    // v 15, ve 9, od 18:30, and a bare 15:30
    Finder(SpanKind.TIME, Regex("""\b(?:ve?|od)\s(\d{1,2})(?::(\d{2}))?\b""")) { m ->
        time(m.groupValues[1], m.groupValues[2])?.let { Read.Time(it) }
    },
    Finder(SpanKind.TIME, Regex("""\b(\d{1,2}):(\d{2})\b""")) { m ->
        time(m.groupValues[1], m.groupValues[2])?.let { Read.Time(it) }
    },
    // na 1 h, na 90 min. Claimed before the bare hour below, or "na 12 h" reads as noon.
    Finder(SpanKind.LENGTH, Regex("""\bna\s(\d{1,3})\s?(h|hod\w*|min\w*)\b""")) { m ->
        val count = m.groupValues[1].toLong()
        val minutes = if (m.groupValues[2].startsWith("h")) count * 60 else count
        if (minutes <= 0) null else Read.Length(minutes)
    },
    // A bare hour: "gym v pondělí 18", "oběd 12". Only from six in the morning, because a
    // smaller number in a line is far more likely to be part of a title — "Blok 2", "Audit 3" —
    // than an event at two in the morning, and six is where Olda's day starts anyway. Weak, so
    // any properly spelled time or range beats it.
    Finder(SpanKind.TIME, Regex("""\b(\d{1,2})\b"""), weak = true) { m ->
        val hour = m.groupValues[1].toIntOrNull() ?: return@Finder null
        if (hour in 6..23) Read.Time(LocalTime.of(hour, 0)) else null
    },
)

private fun time(hour: String, minute: String): LocalTime? {
    val h = hour.toIntOrNull() ?: return null
    val m = if (minute.isEmpty()) 0 else minute.toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return LocalTime.of(h, m)
}

private fun IntRange.overlaps(other: IntRange) = first <= other.last && other.first <= last

/** The line with the recognised pieces lifted out, which is the title. */
private fun String.without(spans: List<QuickAddSpan>): String {
    val kept = StringBuilder()
    forEachIndexed { index, c -> if (spans.none { index in it.range }) kept.append(c) }
    return kept.toString().replace(Regex("\\s+"), " ").trim()
}

/**
 * Accents stripped and folded to lower case, so "Zítra", "zitra" and "ZÍTRA" are one word.
 *
 * Folding keeps the string the same length — `Normalizer` with the combining marks removed only
 * drops characters that were not there before — so a span found in the folded text points at the
 * same characters in what Olda typed. `ui/icon/EventIcon.kt` folds the same way.
 */
private fun String.fold(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
