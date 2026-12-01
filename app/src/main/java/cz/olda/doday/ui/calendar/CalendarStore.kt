package cz.olda.doday.ui.calendar

import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.EventSource
import cz.olda.doday.data.nearestColor
import cz.olda.doday.data.reseedIfStale
import cz.olda.doday.data.seedChoices
import cz.olda.doday.ui.free.collapsed
import cz.olda.doday.ui.theme.CalendarColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate

/**
 * The one place Agenda, Day and the event detail get their events.
 *
 * It does three things: fetch a range, drop the calendars Olda has not ticked, and decide an
 * event's colour. The choices are passed in rather than read here, so this class never touches
 * DataStore or a `Context` and can be tested against a list in memory.
 */
class CalendarStore(private val source: EventSource) {

    /**
     * What has been read, a day at a time.
     *
     * The screens ask in windows and no two of them ask for the same one: Měsíc's header, its
     * grid and its day list, and Den's two, are five windows over largely the same days, and a
     * cache keyed on the window itself shared nothing between them. Keyed on the day, a window
     * already covered is answered without a word to the provider, and a window half covered
     * asks only for the half it has not seen.
     *
     * A day with nothing on it is held as an empty list, not as a gap. Otherwise every quiet
     * day would be a day with no answer, and a month of them a provider query per frame.
     *
     * Bounded, because this is a bridge across a navigation and not a copy of the calendar:
     * half a year of days, oldest use dropped first.
     */
    private val days = object : LinkedHashMap<LocalDate, List<EventInstance>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<LocalDate, List<EventInstance>>) =
            size > HELD_DAYS
    }

    /** The ticks those days were read under; another set of ticks is a different question. */
    private var heldFor: CalendarChoices? = null

    /** Forget every day held. The provider has moved, or the question has. */
    private fun forget() {
        days.clear()
        heldFor = null
    }

    /** The days of a window, from the first to the one before [toExclusive]. */
    private fun daysOf(from: LocalDate, toExclusive: LocalDate): List<LocalDate> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { it.isBefore(toExclusive) }.toList()

    /**
     * The window assembled out of the days in hand, or null when any of them is missing.
     *
     * An event over three days sits in three of them and must still come back once, which is
     * what the distinct is for; the order is the days' own, which is the order the provider
     * would have answered in.
     */
    private fun assemble(wanted: List<LocalDate>): List<EventInstance>? {
        if (wanted.any { it !in days }) return null
        return wanted.flatMap { days[it].orEmpty() }.distinctBy { it.eventId to it.beginMillis }
    }

    /** The phone's calendars by id, as last read. */
    private var names: Map<Long, String> = emptyMap()

    /**
     * What a held delete is hiding, until it is written or taken back.
     *
     * A delete waits five seconds so Undo has something to undo, and nothing would feel more
     * broken than tapping Smazat and watching the event sit there. So the store stops handing
     * it out at once, and every screen inherits that for free, because they all read here.
     *
     * [from] is how much: null hides the whole event, otherwise it hides the occurrence at that
     * instant and — for "this and all following" — everything later.
     */
    private data class Hidden(val eventId: Long, val from: Long?, val andLater: Boolean)

    private var hidden: Hidden? = null

    /**
     * Changes this store makes itself, as opposed to the ones the provider reports.
     *
     * Hiding and showing again are invisible to the provider — nothing has been written yet —
     * so the screens have to be told some other way, and [changes] is the way they already
     * listen. Without it, Undo puts the event back and nobody reloads.
     */
    private val ours = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Hide one occurrence, an occurrence and everything after it, or a whole event. */
    fun hide(eventId: Long, from: Long?, andLater: Boolean = false) {
        hidden = Hidden(eventId, from, andLater)
        ours.tryEmit(Unit)
    }

    /** Show it again, because the delete was taken back or has now actually happened. */
    fun unhide() {
        hidden = null
        ours.tryEmit(Unit)
    }

    private fun List<EventInstance>.withoutHidden(): List<EventInstance> {
        val gone = hidden ?: return this
        return filterNot { instance ->
            instance.eventId == gone.eventId && when {
                gone.from == null -> true
                gone.andLater -> instance.beginMillis >= gone.from
                else -> instance.beginMillis == gone.from
            }
        }
    }

    /** Fires whenever something edits a calendar, or this store hides something; screens
     * reload rather than poll. */
    fun changes(): Flow<Unit> = merge(source.changes().onEach { forget() }, ours)

    /**
     * The events to draw between two dates, already filtered to the calendars that show.
     *
     * Asks the provider only for the days it does not already hold, and for those in one span
     * rather than one query each: the gap in the middle of a span costs a few rows to fetch
     * and saves a round trip per day.
     */
    suspend fun load(
        from: LocalDate,
        toExclusive: LocalDate,
        choices: CalendarChoices,
    ): List<EventInstance> {
        if (choices != heldFor) {
            days.clear()
            heldFor = choices
        }
        val wanted = daysOf(from, toExclusive)
        // Read out of the index before writing anything back into it. Agenda asks for a hundred
        // and eighty days at once, and an index that is a bounded LRU can drop the front of a
        // window while the back of it is still being written — which answered an empty day for
        // a day that had events on it. What this call returns comes from here, not from what
        // happens to have survived in the index by the end of it.
        val answer = LinkedHashMap<LocalDate, List<EventInstance>>()
        for (day in wanted) days[day]?.let { answer[day] = it }

        val missing = wanted.filter { it !in answer }
        if (missing.isNotEmpty()) {
            val fetchFrom = missing.first()
            val fetchTo = missing.last().plusDays(1)
            val fetched = source.instances(fetchFrom, fetchTo)
                .filter { choices.shows(it.calendarId) }
            for (day in daysOf(fetchFrom, fetchTo)) {
                val onThatDay = fetched.filter { it.occursOn(day) }
                days[day] = onThatDay
                if (day in answer || wanted.contains(day)) answer[day] = onThatDay
            }
        }
        // Collapsed and filtered on the way out, not on the way in: what is hidden is a passing
        // state of this minute, and the days are what the next screen draws from.
        val all = wanted.flatMap { answer[it].orEmpty() }.distinctBy { it.eventId to it.beginMillis }
        return collapsed(all).withoutHidden()
    }

    /**
     * What the calendar an event belongs to is called, once the sheet or the seeding has read
     * the phone's list; null before that or for a calendar that has gone.
     *
     * The detail screen shows it because the colour alone does not say it: Google Contacts
     * writes every birthday onto both of Olda's accounts, so two identical rows sit together
     * and the calendar name is the only thing that tells them apart.
     */
    suspend fun calendarName(calendarId: Long): String? {
        // Fetched on demand: a reminder tapped at a cold start opens the detail before any
        // screen has had a reason to read the phone's calendar list.
        if (names.isEmpty()) {
            names = runCatching { source.calendars() }.getOrDefault(emptyList())
                .associate { it.id to it.name }
        }
        return names[calendarId]
    }

    /**
     * The same answer as [load] without the asking, or null when a day of it is missing.
     *
     * This is what lets a screen rebuilt by navigation draw at once rather than waiting for the
     * provider: coming back from an event detail used to build Agenda from nothing, and while
     * it waited there was no row for the detail to shrink into.
     */
    fun cached(
        from: LocalDate,
        toExclusive: LocalDate,
        choices: CalendarChoices,
    ): List<EventInstance>? {
        if (choices != heldFor) return null
        return assemble(daysOf(from, toExclusive))?.let { collapsed(it) }?.withoutHidden()
    }

    /** One occurrence, for a detail screen opened from a notification with no list behind it. */
    suspend fun instance(eventId: Long, beginMillis: Long, around: LocalDate): EventInstance? =
        source.instances(around.minusDays(2), around.plusDays(3))
            .firstOrNull { it.eventId == eventId && it.beginMillis == beginMillis }

    /**
     * The Settings sheet's data: every calendar on the phone, and the choices to show against
     * them, re-seeded when the stored ones have gone stale.
     */
    /**
     * The phone's calendars, for a screen that only needs the list — the editor's picker.
     *
     * Also remembers their names, as the fuller read below does, since that is what the detail
     * screen asks for later.
     */
    suspend fun calendars(): List<DeviceCalendar> = source.calendars()
        .also { list -> names = list.associate { it.id to it.name } }

    suspend fun calendarsWithChoices(
        stored: CalendarChoices,
        configured: Boolean,
    ): Pair<List<DeviceCalendar>, CalendarChoices> {
        val calendars = source.calendars()
        names = calendars.associate { it.id to it.name }
        // `configured` separates "never set up" from "set up as nothing". Without it an empty
        // allow-list would look like a first run, and unticking every calendar would quietly
        // undo itself on the next launch.
        val choices = if (!configured) seedChoices(calendars) else reseedIfStale(stored, calendars)
        return calendars to choices
    }

    /**
     * The colour an event draws in: its calendar's, or the nearest of the seven to whatever
     * colour the provider gave it when no choice has been made.
     */
    fun colorFor(instance: EventInstance, choices: CalendarChoices): CalendarColor =
        choices.colorFor(instance.calendarId) ?: nearestColor(instance.color)
}

/**
 * Days held at once: Agenda asks for 180, Měsíc for 42 a page and Den for 3, so this is room
 * for all of them side by side with a margin. A bridge across a navigation, not a copy of the
 * calendar — and `load` never depends on what survives in it anyway.
 */
private const val HELD_DAYS = 500
