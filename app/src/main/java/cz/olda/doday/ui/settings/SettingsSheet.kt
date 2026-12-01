package cz.olda.doday.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DarkMode
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.SettingsSource
import cz.olda.doday.data.nearestColor
import cz.olda.doday.data.reseedIfStale
import cz.olda.doday.data.seedChoices
import cz.olda.doday.notify.ReminderNotifications
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.common.Choice
import cz.olda.doday.ui.common.Picked
import cz.olda.doday.ui.editor.NO_REMINDER
import cz.olda.doday.ui.editor.reminderOffsets
import cz.olda.doday.ui.editor.reminderWording
import cz.olda.doday.ui.editor.say
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.permission.NotificationPermissionState
import cz.olda.doday.ui.permission.rememberNotificationPermission
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.FontChoice
import cz.olda.doday.ui.theme.LocalDoDayColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Where Olda says which calendars Do-day shows and what colour each one wears.
 *
 * Every calendar on the phone is listed, the ones Do-day ignores included, because the only way
 * to turn one on is to see it. Until he opens this sheet the list is Do-day's own guess at his
 * calendars; the first tick in here makes it his, and the guessing stops.
 *
 * Built by hand rather than from `ModalBottomSheet` so it rises on the Move spring like
 * everything else that changes place, and not on a duration of its own.
 */
@Composable
fun SettingsSheet(
    visible: Boolean,
    store: CalendarStore,
    settings: SettingsSource,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    notifications: NotificationPermissionState = rememberNotificationPermission(),
) {
    val colors = LocalDoDayColors.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    /** What reminders do when Olda has never said: quiet if another calendar app shows them. */
    val automatic = remember(context) { ReminderNotifications.enabled(context, null) }
    val stored by remember(settings) { settings.settings }.collectAsState(initial = null)

    var calendars by remember { mutableStateOf(emptyList<DeviceCalendar>()) }
    var expanded by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf<Picking?>(null) }

    // The phone's list is read when the sheet opens, not held all the time: calendars come and
    // go with accounts, and this is the one screen where that matters.
    //
    // The order is taken once, here, rather than recomputed as he ticks: the ones Do-day shows
    // come first, because they are the ones he came to change, and a row that jumped to the
    // bottom the moment it was unticked would be a row he could not tick back.
    LaunchedEffect(visible) {
        if (!visible) {
            expanded = null
            picking = null
            return@LaunchedEffect
        }
        val now = settings.settings.first()
        val (list, resolved) = store.calendarsWithChoices(now.calendarChoices, now.calendarsConfigured)
        calendars = list.sortedWith(
            compareBy({ !resolved.shows(it.id) }, { it.account }, { it.name }),
        )
    }

    val current = stored
    // Resolved exactly as the day behind the sheet resolves it, re-seeding included. Reading
    // the stored list raw meant that after a phone restore the day showed the re-seeded six
    // while this sheet showed every row unticked, and the first tick wrote the dead ids back.
    val choices = remember(current, calendars) {
        val c = current ?: return@remember CalendarChoices.none
        resolve(c, calendars)
    }

    /**
     * Change the ticks from whatever is stored at the moment of writing, not from the copy this
     * composition happens to hold: two quick taps used to compute from the same stale list and
     * the first one was lost.
     */
    fun changeChoices(change: (CalendarChoices) -> CalendarChoices) {
        scope.launch {
            settings.update { stored ->
                stored.copy(
                    calendarChoices = change(resolve(stored, calendars)),
                    calendarsConfigured = true,
                )
            }
        }
    }

    /** The same read-change-write as [changeChoices]: two taps in a row must not lose one. */
    fun changeWindow(change: (FreeWindow) -> FreeWindow) {
        scope.launch {
            settings.update { stored -> stored.copy(freeWindow = change(stored.freeWindow)) }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("sheet-scrim")
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } + fadeIn(Motion.quick()),
            exit = slideOutVertically(Motion.move(IntOffset.VisibilityThreshold)) { it } + fadeOut(Motion.quick()),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet-settings")
                    .clip(DoDayShape.sheet)
                    .background(colors.surface)
                    .navigationBarsPadding()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = DoDayType.title,
                    color = colors.text,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                )

                SectionLabel(stringResource(R.string.settings_calendars))
                for (calendar in calendars) {
                    CalendarRow(
                        calendar = calendar,
                        color = choices.colorFor(calendar.id),
                        expanded = expanded == calendar.id,
                        onToggle = {
                            changeChoices { it.toggling(calendar) }
                            expanded = null
                        },
                        onExpand = { expanded = if (expanded == calendar.id) null else calendar.id },
                        onPickColor = { picked ->
                            changeChoices { it.painting(calendar.id, picked) }
                            expanded = null
                        },
                        routine = choices.isRoutineCalendar(calendar.id),
                        onToggleRoutine = {
                            changeChoices { it.settingRoutine(calendar.id, !it.isRoutineCalendar(calendar.id)) }
                        },
                    )
                }

                // Once, under the list rather than on every row: "Rutina" is a word that
                // changes a number on two other screens, and it is the control Olda is meant
                // to reach for when the free-day count reads wrong.
                Text(
                    text = stringResource(R.string.settings_routine_hint),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )

                // Where Plán writes. Only calendars Do-day shows and can write to: a thing
                // planned into one the app cannot read would never appear on the grid he
                // dropped it onto, and no goal's ring would move.
                val plannable = calendars.filter { it.writable && choices.shows(it.id) }
                Picked(
                    label = stringResource(R.string.settings_plan_calendar),
                    value = plannable.firstOrNull { it.id == stored?.planCalendarId }?.name
                        ?: stringResource(R.string.settings_plan_calendar_none),
                    tag = "settings-plan-calendar",
                    open = picking == Picking.PLAN,
                    onOpen = { picking = if (picking == Picking.PLAN) null else Picking.PLAN },
                ) {
                    for (calendar in plannable) {
                        Choice(
                            text = calendar.name,
                            tag = "settings-plan-calendar-${calendar.id}",
                        ) {
                            scope.launch {
                                settings.update { it.copy(planCalendarId = calendar.id) }
                            }
                            picking = null
                        }
                    }
                }

                SectionLabel(stringResource(R.string.settings_free_time))
                // The one setting that can make every figure in the app nonsense, so the
                // hours on offer are only the ones that leave a day worth counting: whole
                // hours, and an end at least two of them after the start.
                val window = current?.freeWindow ?: FreeWindow.Default
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Picked(
                        label = stringResource(R.string.settings_window_from),
                        value = DayFormats.time(window.start),
                        tag = "settings-window-from",
                        open = picking == Picking.FROM,
                        onOpen = { picking = if (picking == Picking.FROM) null else Picking.FROM },
                    ) {
                        for (hour in 0..LAST_START_HOUR) {
                            Choice(DayFormats.time(LocalTime.of(hour, 0)), "window-from-$hour") {
                                changeWindow { freeWindowOf(hour, it.end.hour) }
                                picking = null
                            }
                        }
                    }
                    Picked(
                        label = stringResource(R.string.settings_window_to),
                        value = DayFormats.time(window.end),
                        tag = "settings-window-to",
                        open = picking == Picking.TO,
                        onOpen = { picking = if (picking == Picking.TO) null else Picking.TO },
                    ) {
                        for (hour in (window.start.hour + SHORTEST_DAY_HOURS)..LAST_END_HOUR) {
                            Choice(DayFormats.time(LocalTime.of(hour, 0)), "window-to-$hour") {
                                changeWindow { freeWindowOf(it.start.hour, hour) }
                                picking = null
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.settings_window_hint),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )

                SectionLabel(stringResource(R.string.settings_reminders))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_reminders_body),
                        style = DoDayType.small,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        // Not "on unless he said otherwise": with another calendar app
                        // installed, Do-day stays quiet by default so every alert does not
                        // arrive twice. The switch has to show what will actually happen.
                        checked = (current?.eventNotifications ?: automatic) && notifications.granted,
                        onCheckedChange = { on ->
                            val now = current ?: return@Switch
                            scope.launch { settings.save(now.copy(eventNotifications = on)) }
                            // Asked for here rather than on a screen of its own, so this sheet
                            // stays the only place Do-day asks Olda for anything. Saying no
                            // leaves the switch off: Android will not let us notify, and a
                            // switch that says we will would be a lie.
                            if (on && !notifications.granted) notifications.request()
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                        modifier = Modifier.testTag("reminders-switch"),
                    )
                }

                // What a new event starts with. It reaches nothing else: an event Olda opens to
                // edit keeps the reminder it already has, whatever is set here.
                val defaultReminder = current?.defaultReminderMinutes ?: NO_REMINDER
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Picked(
                        label = stringResource(R.string.settings_default_reminder),
                        value = reminderWording(defaultReminder).say(),
                        tag = "settings-default-reminder",
                        open = picking == Picking.REMINDER,
                        onOpen = { picking = if (picking == Picking.REMINDER) null else Picking.REMINDER },
                    ) {
                        for (minutes in reminderOffsets()) {
                            Choice(reminderWording(minutes).say(), "default-reminder-$minutes") {
                                scope.launch {
                                    settings.update { it.copy(defaultReminderMinutes = minutes) }
                                }
                                picking = null
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.settings_default_reminder_hint),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )

                SectionLabel(stringResource(R.string.settings_holidays))
                // Olda's neighbours rather than every country there is: this is a thing he sets
                // once, and a search screen for it would be a search screen he never opens.
                val ticked = current?.holidayCountries.orEmpty()
                for (country in HOLIDAY_COUNTRIES) {
                    CountryRow(
                        code = country.code,
                        name = stringResource(country.nameRes),
                        on = country.code in ticked,
                        onToggle = {
                            scope.launch {
                                settings.update { stored ->
                                    val now = stored.holidayCountries
                                    stored.copy(
                                        holidayCountries =
                                            if (country.code in now) now - country.code
                                            else now + country.code,
                                    )
                                }
                            }
                        },
                    )
                }
                Text(
                    text = stringResource(R.string.settings_holidays_hint),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )

                SectionLabel(stringResource(R.string.settings_appearance))
                val mode = current?.theme?.darkMode ?: DarkMode.SYSTEM
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Picked(
                        label = stringResource(R.string.settings_dark_mode),
                        value = stringResource(mode.wording()),
                        tag = "settings-dark-mode",
                        open = picking == Picking.DARK,
                        onOpen = { picking = if (picking == Picking.DARK) null else Picking.DARK },
                    ) {
                        for (choice in DarkMode.entries) {
                            Choice(stringResource(choice.wording()), "dark-mode-${choice.name}") {
                                scope.launch {
                                    settings.update { it.copy(theme = it.theme.copy(darkMode = choice)) }
                                }
                                picking = null
                            }
                        }
                    }

                    // The font trial. Here so Olda can judge the four candidates on his own
                    // day rather than in a specimen; it leaves with the three losers.
                    val face = current?.theme?.face ?: FontChoice.NUNITO
                    Picked(
                        label = stringResource(R.string.settings_font),
                        value = stringResource(face.wording()),
                        tag = "settings-font",
                        open = picking == Picking.FACE,
                        onOpen = { picking = if (picking == Picking.FACE) null else Picking.FACE },
                    ) {
                        for (choice in FontChoice.entries) {
                            Choice(stringResource(choice.wording()), "font-${choice.name}") {
                                scope.launch {
                                    settings.update { it.copy(theme = it.theme.copy(face = choice)) }
                                }
                                picking = null
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.settings_font_hint),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }
}

/**
 * The Czech for each choice.
 *
 * The enum is three identifiers; the words Olda reads live in `strings.xml`, as every other
 * user-facing word in Do-day does.
 */
@StringRes
private fun DarkMode.wording(): Int = when (this) {
    DarkMode.SYSTEM -> R.string.settings_dark_system
    DarkMode.LIGHT -> R.string.settings_dark_light
    DarkMode.DARK -> R.string.settings_dark_dark
}

/** The faces by name — the only place in the app where a font is named to Olda. */
@StringRes
private fun FontChoice.wording(): Int = when (this) {
    FontChoice.NUNITO -> R.string.settings_font_nunito
    FontChoice.INTER -> R.string.settings_font_inter
    FontChoice.PLEX -> R.string.settings_font_plex
    FontChoice.NOTO -> R.string.settings_font_noto
}

/** A country whose holidays Do-day can draw, by its ISO code and its Czech name. */
private data class HolidayCountry(val code: String, @param:StringRes val nameRes: Int)

/** Olda's own country and the four he might drive to; the rest is a search screen. */
private val HOLIDAY_COUNTRIES = listOf(
    HolidayCountry("CZ", R.string.country_cz),
    HolidayCountry("SK", R.string.country_sk),
    HolidayCountry("AT", R.string.country_at),
    HolidayCountry("DE", R.string.country_de),
    HolidayCountry("PL", R.string.country_pl),
)

/** One country, ticked or not: the same row shape as a calendar, minus the colour. */
@Composable
private fun CountryRow(code: String, name: String, on: Boolean, onToggle: () -> Unit) {
    val colors = LocalDoDayColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings-country-$code")
            .clip(DoDayShape.row)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Tick(on = on)
        Text(
            text = name,
            style = DoDayType.body,
            color = if (on) colors.text else colors.textSecondary,
        )
    }
}

/** Which hour list is open; one at a time, so the sheet never grows two of them. */
private enum class Picking { FROM, TO, REMINDER, DARK, FACE, PLAN }

/** The latest hour a day may begin at and still leave [SHORTEST_DAY_HOURS] of itself. */
private const val LAST_START_HOUR = 21

/** The latest it may end at, so a window always sits inside one day. */
private const val LAST_END_HOUR = 23

/** A day shorter than this says nothing about free time. */
private const val SHORTEST_DAY_HOURS = 2

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalDoDayColors.current
    Text(
        text = text,
        style = DoDayType.small,
        color = colors.textSecondary,
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
    )
}

/** Turn a calendar on with a colour it has not had before, or off again. */
private fun CalendarChoices.toggling(calendar: DeviceCalendar): CalendarChoices =
    if (shows(calendar.id)) CalendarChoices(shown.filterNot { it.calendarId == calendar.id })
    else CalendarChoices(shown + CalendarChoice(calendar.id, nearestColor(calendar.color)))

/** Repaint a calendar, turning it on if it was off — picking a colour means wanting to see it. */
private fun CalendarChoices.painting(calendarId: Long, color: CalendarColor): CalendarChoices =
    CalendarChoices(shown.filterNot { it.calendarId == calendarId } + CalendarChoice(calendarId, color))

/**
 * The ticks to show and to change from: the stored ones, or Do-day's guess on a phone it has
 * not been set up on, or a fresh guess when the stored ids match nothing on the phone any more.
 *
 * The same rule as `CalendarStore.calendarsWithChoices`, which is what the day behind the sheet
 * uses. Two different answers to "which calendars are on" is how the sheet and the day came to
 * disagree.
 */
private fun resolve(stored: CalendarSettings, calendars: List<DeviceCalendar>): CalendarChoices =
    if (!stored.calendarsConfigured) seedChoices(calendars)
    else reseedIfStale(stored.calendarChoices, calendars)
