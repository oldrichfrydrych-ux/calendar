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
import java.time.LocalDate

/**
 * The one place Agenda, Day and the event detail get their events.
 *
 * It does three things: fetch a range, drop the calendars Olda has not ticked, and decide an
 * event's colour. The choices are passed in rather than read here, so this class never touches
 * DataStore or a `Context` and can be tested against a list in memory.
 */
class CalendarStore(private val source: EventSource) {

    private data class Window(
        val from: LocalDate,
        val toExclusive: LocalDate,
        val choices: CalendarChoices,
    )

    /**
     * The last few windows fetched, so a screen built again has something to draw at once.
     *
     * Navigation disposes a screen when it leaves: opening an event and coming back builds
     * Agenda from nothing, and while it waits for the provider there is no row for the detail
     * to shrink into — which is what made the back transition stutter. Small on purpose: this
     * is a bridge across one navigation, not a copy of the calendar.
     */
    private val recent = object : LinkedHashMap<Window, List<EventInstance>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Window, List<EventInstance>>) = size > 8
    }

    /** The phone's calendars by id, as last read. */
    private var names: Map<Long, String> = emptyMap()

    /** Fires whenever something edits a calendar; screens reload rather than poll. */
    fun changes(): Flow<Unit> = source.changes()

    /** The events to draw between two dates, already filtered to the calendars that show. */
    suspend fun load(
        from: LocalDate,
        toExclusive: LocalDate,
        choices: CalendarChoices,
    ): List<EventInstance> =
        collapsed(source.instances(from, toExclusive).filter { choices.shows(it.calendarId) })
            .also { recent[Window(from, toExclusive, choices)] = it }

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

    /** What [load] last returned for exactly this window, or null if it has not been asked. */
    fun cached(
        from: LocalDate,
        toExclusive: LocalDate,
        choices: CalendarChoices,
    ): List<EventInstance>? = recent[Window(from, toExclusive, choices)]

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
