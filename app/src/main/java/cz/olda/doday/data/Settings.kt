package cz.olda.doday.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.FontChoice
import cz.olda.doday.ui.free.freeWindowOf
import cz.olda.doday.widget.MonthWidgetProvider
import cz.olda.doday.widget.widgetNeedsRefresh
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

/** Every preference the app has, in one tree. */
data class CalendarSettings(
    val theme: ThemeSettings = ThemeSettings(),
    /** The hours of a day Do-day counts, the same pair for every day. */
    val freeWindow: FreeWindow = FreeWindow.Default,
    /**
     * Minutes before the start of an event Olda creates from now on; -1 means none at all.
     *
     * None by default, and none is a real answer rather than an absent one: Do-day is not his
     * only calendar app, so a reminder it adds by itself would arrive twice.
     */
    val defaultReminderMinutes: Int = -1,
    /** ISO 3166-1 alpha-2 codes; empty to follow the device locale. */
    val holidayCountries: Set<String> = emptySet(),
    val calendarChoices: CalendarChoices = CalendarChoices.none,
    /**
     * Where Plán writes what Olda drags into a free hour; null until he has been asked once.
     *
     * One calendar rather than a question per drop: choosing a calendar is the deliberate act
     * that turns something into a commitment, and asking it seven times in a row is not
     * planning. The act happens; it happens once.
     */
    val planCalendarId: Long? = null,
    /** False until the Settings sheet has been used once; separates "never set up" from "set up as nothing". */
    val calendarsConfigured: Boolean = false,
    /** Show reminder notifications ourselves; null = automatic (on unless another calendar app does). */
    val eventNotifications: Boolean? = null,
) {
    /** The countries to show holidays for, alphabetical by display name. */
    val effectiveCountries: List<String>
        get() = holidayCountries.sortedBy { countryName(it) }.ifEmpty { listOf(Locale.getDefault().country.ifBlank { "US" }) }
}

data class ThemeSettings(
    val darkMode: DarkMode = DarkMode.SYSTEM,
    /**
     * The face the app is drawn in.
     *
     * Stored while Olda lives with Manrope and Nunito side by side; when he has settled on one it
     * stops being a preference and goes back to being a fixed choice in the design.
     */
    val face: FontChoice = FontChoice.MANROPE,
)

enum class DarkMode { SYSTEM, LIGHT, DARK }

/**
 * Internal rather than private so the instrumentation tests can be a phone that stored
 * something else: absent keys, or a pair that cannot be counted with. Nothing in the app reads
 * preferences this way — [SettingsStore] is the only door.
 */
internal val Context.store: DataStore<Preferences> by preferencesDataStore("calendar_settings")

class SettingsStore(
    private val context: Context,
    /**
     * What to poke when a change is one the home screen draws.
     *
     * A parameter rather than a straight call so a test can watch it fire: the thing that was
     * missing before Phase 7 was not the predicate but *the call*, and a call nothing can see is
     * a call nobody notices has stopped happening.
     */
    private val refreshWidget: (Context) -> Unit = MonthWidgetProvider::refresh,
) : SettingsSource {
    private object K {
        val dark = stringPreferencesKey("dark_mode")
        /** Which of the two remaining faces the app is drawn in, while the trial lasts. */
        val face = stringPreferencesKey("font_face")
        /** Minutes from midnight, so the stored pair cannot carry a half-hour the picker refuses. */
        val windowStart = intPreferencesKey("free_window_start")
        val windowEnd = intPreferencesKey("free_window_end")
        /**
         * A key of its own, because the old one holds a number Olda never chose.
         *
         * Until the Settings sheet had this row, `defaultReminderMinutes` was read by nothing,
         * defaulted to ten minutes, and was written on every single save — so every phone that
         * has ever ticked a calendar has a 10 in the old key. Reading it now would put a
         * reminder on every event he creates, which is the one thing that must not happen by
         * itself: Do-day is not his only calendar app.
         */
        val reminder = intPreferencesKey("default_reminder_v2")
        /** Pre-0.2.0 single-country setting; read once as a fallback, then replaced. */
        val legacyCountry = stringPreferencesKey("holiday_country")
        /** Keys of settings Do-day no longer has, cleared the next time anything is saved. */
        val carriedOut = listOf(
            intPreferencesKey("default_reminder"),
            stringPreferencesKey("week_start"),
            stringPreferencesKey("default_view"),
            booleanPreferencesKey("show_holidays"),
            booleanPreferencesKey("week_numbers"),
            booleanPreferencesKey("dynamic_color"),
            booleanPreferencesKey("amoled"),
        )
        val countries = stringSetPreferencesKey("holiday_countries")
        val choices = stringPreferencesKey("calendar_choices")
        val configured = booleanPreferencesKey("calendars_configured")
        val notifications = booleanPreferencesKey("event_notifications")
        /** Absent rather than a sentinel: "never asked" and "a calendar with id 0" differ. */
        val planCalendar = longPreferencesKey("plan_calendar")
    }

    override val settings: Flow<CalendarSettings> = context.store.data.map { it.toSettings() }

    private fun Preferences.toSettings(): CalendarSettings {
        val p = this
        return CalendarSettings(
            theme = ThemeSettings(
                darkMode = p[K.dark].enumOr(DarkMode.SYSTEM),
                face = p[K.face].enumOr(FontChoice.MANROPE),
            ),
            freeWindow = storedWindow(p[K.windowStart], p[K.windowEnd]),
            defaultReminderMinutes = p[K.reminder] ?: -1,
            holidayCountries = p[K.countries] ?: p[K.legacyCountry]?.let { setOf(it) } ?: emptySet(),
            calendarChoices = parseChoices(p[K.choices].orEmpty()),
            calendarsConfigured = p[K.configured] ?: false,
            eventNotifications = p[K.notifications],
            planCalendarId = p[K.planCalendar],
        )
    }

    override suspend fun save(s: CalendarSettings) {
        var before: CalendarSettings? = null
        context.store.edit {
            before = it.toSettings()
            it.write(s)
        }
        pokeTheWidget(before, s)
    }

    /**
     * Read, change and write inside one edit, so two changes in quick succession cannot lose
     * one of them.
     *
     * `save(current.copy(...))` reads from the last value the flow happened to emit, and a
     * second tick before the flow catches up computes from the state before the first. Ticking
     * a run of calendars in the Settings sheet is exactly that, and these are the only
     * preferences Olda has authored.
     */
    override suspend fun update(transform: (CalendarSettings) -> CalendarSettings) {
        var before: CalendarSettings? = null
        var after: CalendarSettings? = null
        context.store.edit {
            before = it.toSettings()
            after = transform(before)
            it.write(after)
        }
        pokeTheWidget(before, after)
    }

    /**
     * Tell the home screen, when the change is one it draws.
     *
     * Here rather than in the Settings sheet because this is the one place every settings change
     * passes through — the sheet, the plan-calendar question, and whatever comes next. A poke the
     * sheet has to remember is a poke that gets forgotten, and the symptom is a widget quietly
     * showing yesterday's answer until midnight.
     */
    private fun pokeTheWidget(before: CalendarSettings?, after: CalendarSettings?) {
        if (before == null || after == null) return
        if (widgetNeedsRefresh(before, after)) refreshWidget(context)
    }

    private fun MutablePreferences.write(s: CalendarSettings) {
        val p = this
        run {
            p[K.dark] = s.theme.darkMode.name
            p[K.face] = s.theme.face.name
            p[K.windowStart] = s.freeWindow.startMinute
            p[K.windowEnd] = s.freeWindow.endMinute
            p[K.reminder] = s.defaultReminderMinutes
            p[K.countries] = s.holidayCountries
            p.remove(K.legacyCountry)
            for (gone in K.carriedOut) p.remove(gone)
            p[K.choices] = serializeChoices(s.calendarChoices)
            p[K.configured] = s.calendarsConfigured
            if (s.eventNotifications != null) p[K.notifications] = s.eventNotifications else p.remove(K.notifications)
            if (s.planCalendarId != null) p[K.planCalendar] = s.planCalendarId else p.remove(K.planCalendar)
        }
    }
}

/**
 * The stored pair as a window that can be counted with.
 *
 * Absent keys are a phone set up before the window existed, so it gets the default. A stored
 * pair is repaired rather than trusted: it may have been written by a version that allowed
 * something this one does not, and every free figure in the app would then be nonsense.
 */
private fun storedWindow(startMinutes: Int?, endMinutes: Int?): FreeWindow {
    if (startMinutes == null || endMinutes == null) return FreeWindow.Default
    return freeWindowOf(startMinutes / 60, endMinutes / 60)
}

private inline fun <reified T : Enum<T>> String?.enumOr(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
