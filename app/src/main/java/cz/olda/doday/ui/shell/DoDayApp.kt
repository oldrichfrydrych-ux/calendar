package cz.olda.doday.ui.shell

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.day.HourHeight
import kotlin.math.roundToInt
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.CompositionLocalProvider
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.EventWriter
import cz.olda.doday.notify.ReminderEvent
import cz.olda.doday.ui.calendar.rememberCalendarWriter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.task.opener
import cz.olda.doday.task.taskAppDoor
import cz.olda.doday.ui.theme.DoDayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import cz.olda.doday.R
import cz.olda.doday.data.EditScope
import cz.olda.doday.data.InboxAvailability
import cz.olda.doday.data.InboxItem
import cz.olda.doday.data.EventDraft
import cz.olda.doday.data.Goal
import cz.olda.doday.data.InboxSource
import cz.olda.doday.ui.calendar.rememberInbox
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.inbox.GoalSheet
import cz.olda.doday.ui.inbox.InboxScreen
import cz.olda.doday.ui.inbox.counted
import cz.olda.doday.ui.inbox.inboxWeek
import cz.olda.doday.ui.inbox.periodOf
import cz.olda.doday.ui.inbox.offersFor
import cz.olda.doday.ui.plan.PlanScreen
import cz.olda.doday.ui.plan.PlanCalendarSheet
import cz.olda.doday.ui.plan.Plannable
import cz.olda.doday.ui.plan.plannedDraft
import cz.olda.doday.ui.editor.DeleteRequest
import cz.olda.doday.ui.editor.EditorSheet
import cz.olda.doday.ui.editor.HeldDelete
import cz.olda.doday.ui.editor.ScopeDialog
import cz.olda.doday.ui.editor.NO_REMINDER
import cz.olda.doday.ui.editor.movedStart
import cz.olda.doday.ui.editor.onOccurrence
import cz.olda.doday.ui.editor.prefillFor
import cz.olda.doday.ui.agenda.AgendaScreen
import cz.olda.doday.ui.event.EventDetailScreen
import cz.olda.doday.ui.motion.EventSurface
import cz.olda.doday.ui.motion.Feel
import cz.olda.doday.ui.motion.LocalAnimatedVisibilityScope
import cz.olda.doday.ui.motion.LocalLevelVisibilityScope
import cz.olda.doday.ui.motion.LocalSharedTransitionScope
import cz.olda.doday.ui.day.DayScreen
import cz.olda.doday.ui.day.Ghost
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import cz.olda.doday.data.CalendarChoices
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import cz.olda.doday.ui.calendar.CalendarLevel
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.calendar.LevelSwitch
import cz.olda.doday.data.SettingsSource
import cz.olda.doday.ui.calendar.rememberCalendarChoices
import cz.olda.doday.ui.calendar.rememberSettings
import cz.olda.doday.ui.calendar.rememberCalendarStore
import cz.olda.doday.ui.motion.LocalClicks
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.motion.feel
import cz.olda.doday.ui.motion.step
import androidx.activity.compose.BackHandler
import cz.olda.doday.ui.permission.CalendarPermissionScreen
import cz.olda.doday.ui.settings.SettingsSheet
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.permission.NotificationPermissionState
import cz.olda.doday.ui.permission.rememberCalendarPermission
import cz.olda.doday.ui.permission.rememberNotificationPermission
import cz.olda.doday.ui.theme.LocalDoDayColors
import cz.olda.doday.ui.holiday.rememberHolidays
import cz.olda.doday.ui.holiday.rememberHolidaysIn
import cz.olda.doday.ui.time.rememberNow
import cz.olda.doday.ui.month.MonthScreen
import cz.olda.doday.ui.week.WeekScreen

private val BarInset = 16.dp

/**
 * How much room every screen leaves at its foot for the floating bar.
 *
 * The bar is opaque and floats over whichever tab is open, so anything drawn under it is drawn
 * where Olda cannot see it or touch it. One value for all of them: Plán asked for forty dp less
 * than the bar takes and spent them on the last hour of his day, which was measured, drawn,
 * droppable — and behind the bar. A node behind the bar is still "displayed" to a test, so that
 * one stayed quiet for three phases.
 */
private val BarClearance = BarInset * 2 + BarHeight

/** The ghost the dragged + carries: an hour tall, as a new event is an hour long. */
private val GhostHeight = HourHeight

/** How long Olda has to take a planned thing back. The same five seconds a delete gives him. */
private const val UNDO_MILLIS = 5_000L
private val GhostWidth = 220.dp

/** How far a finger has to travel in one direction before the bar believes it. */
private val SlimAfter = 24.dp

/**
 * The whole app below the status bar: whichever top-level screen is current, with the floating
 * bar over it.
 *
 * The bar floats above the content rather than sitting under it, as the Option 2 mockups have it,
 * so the content scrolls on behind the bar's shadow.
 */
@Composable
fun DoDayApp(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    permission: CalendarPermissionState = rememberCalendarPermission(),
    store: CalendarStore = rememberCalendarStore(),
    writer: EventWriter = rememberCalendarWriter(),
    settings: SettingsSource = rememberSettings(),
    choices: CalendarChoices? = rememberCalendarChoices(store, permission.granted, settings).value,
    notifications: NotificationPermissionState = rememberNotificationPermission(),
    inbox: InboxSource = rememberInbox(),
    openEvent: ReminderEvent? = null,
    onEventOpened: () -> Unit = {},
    /**
     * A widget asked for the editor, with the quick-add line focused.
     *
     * Cleared by [onEditorOpened] once the shell has opened it, the same way [openEvent] is, so
     * coming back from the editor does not reopen it and neither does a rotation.
     */
    openEditor: Boolean = false,
    onEditorOpened: () -> Unit = {},
    /** A widget asked for one of the tabs. Cleared by [onTabOpened] for the same reason. */
    openTab: Destination? = null,
    onTabOpened: () -> Unit = {},
    /**
     * The shell's clock, handed in like every other source above it.
     *
     * The app always passes the real one. A test passes a fixed moment, because where the
     * suggester puts a goal depends on the hour: the free window ends at 22:00, so a 90-minute
     * goal stops fitting into today at 20:30 and the suggestion moves to tomorrow. Tests that
     * read the wall clock therefore passed all afternoon and failed all evening.
     */
    clock: State<LocalDateTime> = rememberNow(),
) {
    val colors = LocalDoDayColors.current

    // One clock for the whole shell, so the now line moves and "Dnes" is still today after
    // midnight on a phone that was left running.
    val now by clock

    // The door into the task app. Null when this phone has no task app — every phone but Olda's
    // — and then Agenda draws no button rather than a dead one.
    //
    // Asked once per Activity, not per composition: `isOpen` is a synchronous PackageManager
    // call, and this sits in DoDayApp's own restart scope, which recomposes on every pointer
    // move while the + is being dragged. A binder call in that frame path is exactly what the
    // smoothness rule in CLAUDE.md is about. The cost of asking once is that an install while
    // Do-day is backgrounded is not noticed until the next launch — and asking per composition
    // never bought that anyway, since a background install triggers no recomposition.
    val context = LocalContext.current
    val taskApp = remember(context) { taskAppDoor(context) }
    val openTasks: (() -> Unit)? = remember(taskApp) { opener(taskApp) }
    val today = now.toLocalDate()

    // A window wide enough for Agenda's list and Day's pager, fetched once for both. Měsíc
    // pages a year either way, so it takes the source itself and asks per month.
    val holidaySource = rememberHolidays()
    val holidays by rememberHolidaysIn(holidaySource, today.minusMonths(2), today.plusMonths(14))

    // Day remembers where Olda left it; tapping Kalendář again brings it home.
    var selectedDay by remember { mutableStateOf(LocalDate.now()) }
    // The sheet belongs to the shell, not to Agenda: it covers the floating bar too.
    var settingsOpen by remember { mutableStateOf(false) }
    // So does the editor, for the same reason and because + lives in the bar.
    var editorOpen by remember { mutableStateOf(false) }
    // Set only by the widget door: its pill looks like a text field, so the keyboard belongs on
    // the line already. The app's own + leaves it alone, because he is already in the app and
    // may be reaching for a picker rather than the words.
    var editorFocusLine by remember { mutableStateOf(false) }
    // Bumped by every widget ask, so the sheet rebuilds even when it was already open.
    var editorFreshFor by remember { mutableIntStateOf(0) }
    // The phone's calendars for the editor's picker, read when it opens rather than held all
    // the time, as the Settings sheet does it: calendars come and go.
    var calendars by remember { mutableStateOf(emptyList<DeviceCalendar>()) }
    LaunchedEffect(editorOpen) {
        if (editorOpen) calendars = runCatching { store.calendars() }.getOrDefault(calendars)
    }

    // Every feeling the app has goes through one hand, declared before the first thing that
    // asks for one: a delete happens well above the drag that ticks.
    val haptics = LocalHapticFeedback.current
    val clicks = LocalClicks.current

    // Deleting: held for five seconds so Undo has something to undo, with the event hidden
    // from every screen in the meantime. `deleting` is a series waiting to be asked about.
    val heldDelete = remember { HeldDelete() }
    var deleting by remember { mutableStateOf<DeleteRequest?>(null) }
    // The one thing that can still be taken back. One piece of state and not three, because
    // there is one bar in one place: three of them drew on top of each other, the newest took
    // the tap, and the ones underneath ran out of their five seconds in silence.
    var undoable by remember { mutableStateOf<Undoable?>(null) }
    val deleteScope = rememberCoroutineScope()

    fun writeDelete(request: DeleteRequest) {
        deleteScope.launch {
            runCatching { writer.delete(request.eventId, request.scope, request.occurrenceStart) }
        }
    }

    fun startDelete(request: DeleteRequest) {
        deleting = null
        // On the tap, not when the five-second window runs out: the event is hidden everywhere
        // and the screen pops back now, so now is when it has left his day. The window is the
        // provider's problem, and an unexplained buzz five seconds later would be noise.
        haptics.feel(Feel.Gone)
        undoable = Undoable.Deleted
        // A second delete takes the Undo bar, so the first one can no longer be taken back —
        // which means writing it now rather than leaving its wait to find itself superseded and
        // write nothing at all. That left an event he had deleted in the calendar.
        heldDelete.hold(request)?.let { superseded -> writeDelete(superseded) }
        store.hide(
            eventId = request.eventId,
            from = request.occurrenceStart.takeIf { request.scope != EditScope.ALL },
            andLater = request.scope == EditScope.THIS_AND_FOLLOWING,
        )
        navController.popBackStack()
        deleteScope.launch {
            heldDelete.run { held ->
                runCatching { writer.delete(held.eventId, held.scope, held.occurrenceStart) }
                // Either way the hiding has done its job: written, the provider agrees; failed,
                // the next read brings the event back, which is the honest outcome.
                store.unhide()
            }
        }
    }

    // The hours Olda counts, read once here and handed down: the three levels must not each
    // read it for themselves, or two of them will disagree about the same week.
    val stored by remember(settings) { settings.settings }.collectAsState(initial = null)
    val window = stored?.freeWindow ?: FreeWindow.Default

    // A time Olda pointed at - a long press on the grid, or the + dropped on it - which the
    // sheet opens on. Null when he came in by the button, where the day is the whole guess.
    var droppedAt by remember { mutableStateOf<LocalDateTime?>(null) }

    // The + being carried: where the finger is, in root coordinates, and the one object that
    // knows what a point on the screen means. The screens write themselves into it; the shell
    // only asks. See `DropTarget`.
    var dragging by remember { mutableStateOf<Offset?>(null) }
    // Where the + is, and where the ghost was let go: the two places the sheet can grow from.
    var plusCentre by remember { mutableStateOf<Offset?>(null) }

    /** Where a ghost was let go, while it is on its way back to the + and until it arrives. */
    var flyingHome by remember { mutableStateOf<Offset?>(null) }
    var grownFrom by remember { mutableStateOf<Offset?>(null) }
    // The last time the ghost was told about, so a tick is one per step and not one per frame.
    var ticked by remember { mutableStateOf<LocalDateTime?>(null) }
    // Whether the finger ever moved after picking the + up.
    var carried by remember { mutableStateOf(false) }
    val dropTarget = remember { DropTarget() }

    // What has been captured without a calendar, and the one being opened back into the sheet.
    // With the lifecycle, not without: the Inbox lives in another app now, and the moment that
    // changes most is while Do-day is in the background — the task app installed, updated, or
    // given the same signing key. Re-collected on resume, so coming back is the retry.
    val captured by inbox.items.collectAsStateWithLifecycle(emptyList())
    var capturedItem by remember { mutableStateOf<InboxItem?>(null) }
    // A suggested slot he has tapped, as a draft with no id: saving it writes a new event.
    var acceptedSlot by remember { mutableStateOf<EventDraft?>(null) }
    // The day Plán is showing. Its own, not Kalendář's: planning walks forward through a week
    // while Den stays where he was reading.
    var planDay by remember { mutableStateOf(LocalDate.now()) }
    // What has been lifted out of the store, where the finger is, whether it ever moved, and
    // the last time it was told about — the same four the + already needs, kept apart from it
    // because both could in principle be in the air on different tabs.
    var carrying by remember { mutableStateOf<Plannable?>(null) }
    var carriedAt by remember { mutableStateOf<Offset?>(null) }
    var carriedMoved by remember { mutableStateOf(false) }
    var carriedTick by remember { mutableStateOf<LocalDateTime?>(null) }
    // A drop waiting on the one question. Null once he has answered it, for good.
    var askingWhere by remember { mutableStateOf<Pair<Plannable, LocalDateTime>?>(null) }
    // What has just been written, before the provider has told anyone. The grid draws it and the
    // next drop's free stretches close around it: the change notice arrives long after the
    // finger has moved on, and two drops a second apart must not land on each other.
    var justPlanned by remember { mutableStateOf<List<EventInstance>>(emptyList()) }

    // A dragged edge, waiting for its answer: the event, and the end the finger left it at.
    var resizing by remember { mutableStateOf<Resizing?>(null) }
    // An event carried to another hour, waiting for the scope question; and the draft that
    // would put a one-off back where it was.
    var moving by remember { mutableStateOf<Pair<EventInstance, LocalDateTime>?>(null) }

    /**
     * Moves an event to another hour, keeping its length.
     *
     * A one-off is written at once and can be put back, which is all an undo of a move is. A
     * repeating one asks first and then stands: `OCCURRENCE` leaves an exception row behind and
     * `THIS_AND_FOLLOWING` splits the series in two, and neither is reversed by writing the old
     * time back. An Undo bar that left a mangled series would be worse than no bar at all, and
     * the scope question is already a deliberate question with a cancel.
     */
    fun writeMove(instance: EventInstance, to: LocalDateTime, editScope: EditScope?) {
        moving = null
        deleteScope.launch {
            val series = runCatching { writer.loadDraft(instance.eventId) }.getOrNull()
                ?: return@launch
            val here = series.onOccurrence(instance.start)
            val (start, end) = movedStart(here.start, here.end, to)
            val scope = editScope ?: EditScope.ALL
            runCatching {
                writer.save(here.copy(start = start, end = end), scope, instance.beginMillis)
            }.onSuccess { haptics.feel(Feel.Done) }
            undoable = if (editScope == null) {
                Undoable.Moved(here, instance.beginMillis)
            } else {
                // A scoped move stands: see above.
                null
            }
        }
    }

    fun writeResize(request: Resizing, editScope: EditScope) {
        resizing = null
        deleteScope.launch {
            val series = runCatching { writer.loadDraft(request.instance.eventId) }.getOrNull()
                ?: return@launch
            val moved = series.onOccurrence(request.instance.start).copy(end = request.end)
            runCatching {
                writer.save(moved, editScope, request.instance.beginMillis)
            }.onSuccess { haptics.feel(Feel.Done) }
        }
    }

    // Editing: which occurrence was asked for, and the series moved onto it. `loadDraft`
    // answers with the series, whose start may be months back, so the shift is what makes the
    // sheet show the Tuesday that was tapped.
    var editing by remember { mutableStateOf<Editing?>(null) }

    /**
     * Shuts the editor and forgets everything it was opened for.
     *
     * One place, because forgetting is the part that matters and there are two ways out —
     * dismissing it and pressing back. Back used to leave `capturedItem` behind: the next event
     * saved anywhere then took that untouched Inbox line with it, and + reopened it instead of
     * a blank sheet. Olda lost a capture to exactly that.
     */
    fun closeEditor() {
        editorOpen = false
        editing = null
        capturedItem = null
        // Cleared with the rest, or the next + would open on a time he pointed at once and
        // left behind - which is how a captured Inbox line was lost in Phase 3.
        droppedAt = null
        grownFrom = null
        acceptedSlot = null
        editorFocusLine = false
    }
    LaunchedEffect(editing?.eventId, editing?.beginMillis) {
        val wanted = editing ?: return@LaunchedEffect
        if (wanted.draft != null) return@LaunchedEffect
        val series = runCatching { writer.loadDraft(wanted.eventId) }.getOrNull()
        if (series == null) {
            editing = null
            return@LaunchedEffect
        }
        val at = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(wanted.beginMillis),
            ZoneId.systemDefault(),
        )
        editing = wanted.copy(draft = series.onOccurrence(at))
        editorOpen = true
    }

    // Which of Den, Týden and Měsíc the Kalendář tab is showing. Saveable, so it survives a
    // rotation and a trip to another tab, as `docs/design.md` asks.
    var level by rememberSaveable { mutableStateOf(CalendarLevel.DEN) }
    // Set when a Měsíc cell or a Týden band opens a day, so back can unwind to where it came
    // from rather than leaving the tab.
    var zoomedFrom by rememberSaveable { mutableStateOf<CalendarLevel?>(null) }

    // The bar listens to whatever is scrolling under it and gives its labels back to the day.
    val density = LocalDensity.current
    val slimming = remember(density) { BarSlimming(thresholdPx = with(density) { SlimAfter.toPx() }) }

    // A tapped reminder opens its event. It waits for access, because the detail screen reads
    // the calendar too: without it Olda would land on an empty screen rather than on the gate.
    LaunchedEffect(openEvent, permission.granted) {
        val wanted = openEvent ?: return@LaunchedEffect
        if (!permission.granted) return@LaunchedEffect
        settingsOpen = false
        navController.navigate(eventRoute(wanted.eventId, wanted.beginMillis, wanted.day)) {
            // One detail screen at a time: a second reminder replaces the first rather than
            // stacking, so back always returns to the list.
            popUpTo(Destination.start.route)
        }
        onEventOpened()
    }

    // A widget asked for the editor. Gated on permission for the same reason the reminder is:
    // without calendar access the shell shows the permission screen, and an editor floating
    // over it would be a sheet he cannot save from. The flag survives until access is granted,
    // and the effect runs again then.
    LaunchedEffect(openEditor, permission.granted) {
        if (!openEditor || !permission.granted) return@LaunchedEffect
        settingsOpen = false
        // Through closeEditor, not straight at the flag. A sheet that is already open is holding
        // something — an event being edited, a captured Inbox line, the place it grew from —
        // and setting a flag that is already true would hand him that sheet instead of the
        // blank one the widget promised. With a captured line in it, saving over it deletes the
        // line; closeEditor's own comment records that happening once already. Every other door
        // into the editor is safe only because the editor was shut when it was used.
        closeEditor()
        editorFreshFor++
        editorFocusLine = true
        editorOpen = true
        onEditorOpened()
    }

    // A widget asked for a tab.
    LaunchedEffect(openTab, permission.granted) {
        val wanted = openTab ?: return@LaunchedEffect
        if (!permission.granted) return@LaunchedEffect
        settingsOpen = false
        // The same switch the bar itself uses. Hand-rolling it stacked a second Agenda on top
        // of the first whenever a widget asked for the start destination, because popUpTo is
        // exclusive — three taps, three presses of back before the app would close.
        navController.switchTab(wanted)
        onTabOpened()
    }
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val selected = Destination.ofRoute(currentRoute) ?: Destination.start

    // Built once per captured item, not per clock tick: an item with no wished-for day falls
    // back to a prefill derived from `now`, which turns with the hour - and a draft that changes
    // re-keys the editor's whole state, which is the bug Task 3 fixed surviving on one path.
    val capturedDraft = remember(capturedItem, selected) {
        capturedItem?.asDraft(prefillFor(selectedDay.takeIf { selected == Destination.CALENDAR }, now))
    }

    // The one wide window, read once the permission is granted.
    //
    // It was gated on the Inbox tab when only the Inbox read it. Now four screens do — the
    // Inbox's counts, Plán's free stretches, and the ghost capsules in Agenda and Den — so the
    // gate would only mean loading it again on every tab change. What the gate still has to do
    // is wait for the permission: a query without READ_CALENDAR throws, and this sits above the
    // screen that asks for it.
    val onInbox = permission.granted

    // The Inbox's own clock, frozen while he reads the tab, for the same reason `EditorSheet`
    // freezes its own: every number on the screen — the week, the counts, where a day is still
    // free — has to be about one moment, or the bars and the counts describe different Tuesdays.
    //
    // Re-read when he comes back to the tab and, failing that, at the top of every hour. A clock
    // frozen once and never again described yesterday's week after a night asleep, and offered
    // an hour that had already gone after an evening's reading.
    val inboxNow = remember(selected, now.hour, now.toLocalDate()) { now }
    // One window of events for the whole screen: the week for the bars, the month for a month
    // goal, four weeks back for a preferred hour. Read once here, counted per goal below.
    val inboxWindow = remember(inboxNow.toLocalDate()) { inboxWeek(inboxNow.toLocalDate()) }
    val inboxReach by inbox.availability.collectAsStateWithLifecycle(InboxAvailability.READY)
    val goals by inbox.goals.collectAsStateWithLifecycle(emptyList())
    // Typing a goal: the sheet belongs to the shell, like the editor and Nastavení, because it
    // covers the floating bar too. Null while editing means a new one.
    var goalSheetOpen by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var goalEvents by remember(inboxWindow, choices) {
        mutableStateOf(
            choices?.let { store.cached(inboxWindow.from, inboxWindow.toExclusive, it) }.orEmpty(),
        )
    }
    // Nothing asks the provider anything before Olda has allowed it: a query without
    // READ_CALENDAR throws, and this sits above the permission screen, so the app used to die on
    // the one screen that could have granted it.
    LaunchedEffect(inboxWindow, choices, permission.granted, onInbox) {
        if (choices != null && permission.granted && onInbox) {
            goalEvents = store.load(inboxWindow.from, inboxWindow.toExclusive, choices)
        }
    }
    // The same watch Týden keeps. Without it a count would go on describing the week as it was
    // when the tab was opened, while the event he just saved sat beside it uncounted.
    LaunchedEffect(inboxWindow, choices, permission.granted, onInbox) {
        if (choices == null || !permission.granted || !onInbox) return@LaunchedEffect
        store.changes().collect {
            goalEvents = store.load(inboxWindow.from, inboxWindow.toExclusive, choices)
        }
    }
    // The window plus whatever was planned a moment ago and the provider has not reported yet.
    // Deduplicated by id, so a reload that has caught up does not draw a thing twice.
    val planEvents = remember(goalEvents, justPlanned) {
        goalEvents + justPlanned.filterNot { fresh ->
            goalEvents.any { it.eventId == fresh.eventId }
        }
    }
    // Which calendar Plán writes to, or null while he has not been asked. A calendar that is no
    // longer on the phone, or that he has since unticked, counts as not chosen: a thing written
    // there would vanish from the grid he dropped it onto.
    val planCalendar = stored?.planCalendarId?.takeIf { wanted ->
        choices?.shows(wanted) == true
    }

    /**
     * Writes a planned thing, and gives him five seconds to take it back.
     *
     * The event goes in at once — unlike a delete, which is held, because the provider has no
     * undelete and a create has no such problem. It is also kept in `justPlanned` until the
     * store catches up, so the grid shows it and the next drop's free stretches close around it.
     */
    fun plan(row: Plannable, at: LocalDateTime, calendarId: Long, goalId: String? = null) {
        val item = captured.firstOrNull { it.id == row.id }
        deleteScope.launch {
            val draft = plannedDraft(
                title = row.title,
                start = at,
                lengthMinutes = row.lengthMinutes,
                calendarId = calendarId,
                reminderMinutes = stored?.defaultReminderMinutes ?: NO_REMINDER,
            )
            val id = runCatching { writer.save(draft, EditScope.ALL, null) }.getOrNull()
                ?: return@launch
            justPlanned = justPlanned + EventInstance(
                eventId = id,
                calendarId = calendarId,
                title = draft.title,
                location = null,
                description = null,
                allDay = false,
                start = draft.start,
                end = draft.end,
                color = 0,
                recurring = false,
                beginMillis = draft.start.atZone(ZoneId.systemDefault()).toInstant()
                    .toEpochMilli(),
            )
            // A Někdy item has been given its time and leaves the store; a goal comes round
            // again, so it stays and the new event simply counts towards it.
            item?.let { inbox.remove(it.id) }
            haptics.feel(Feel.Done)
            undoable = Undoable.Planned(id, item, goalId)
        }
    }

    // Suggestions he has waved away this session. Not stored: dismissing a ghost is "not now",
    // not a decision about the goal, and tomorrow it may be the right offer again.
    var dismissed by remember { mutableStateOf(emptySet<String>()) }

    /** Taking a suggestion writes exactly what a drop writes, through the same one function. */
    fun acceptGhost(ghost: Ghost) {
        val goal = goals.firstOrNull { it.id == ghost.goalId } ?: return
        // Off the screen at once. The offer would otherwise stand until the provider reported
        // the event, which is long enough to accept it twice — and Agenda's row has no latch.
        dismissed = dismissed + ghost.goalId
        val where = planCalendar
        val row = Plannable(goal.id, goal.title, goal.lengthMinutes, null, null)
        if (where != null) plan(row, ghost.at, where, goalId = ghost.goalId)
        else askingWhere = row to ghost.at
    }

    // Counted once per goal and reused by the row and by the suggester, rather than inside the
    // row where recomposition would recount every event in the window on every frame.
    val goalCounts = remember(goals, goalEvents, inboxNow) {
        goals.associate { goal ->
            goal.id to counted(goal, goalEvents, periodOf(goal, inboxNow.toLocalDate()))
        }
    }
    // One pass for every goal at once, because the order between them — and not sending two
    // goals to the same minute — is a decision about the whole set.
    // Every suggestion Do-day would offer, over the same `slots` the widgets reach through
    // `ghostsFor`, so the app and the home screen can never offer him two different Tuesdays.
    // An offer carries the second day Týden's section draws beside the first.
    val allOffers = remember(goals, goalCounts, goalEvents, choices, inboxNow, window) {
        if (choices == null) {
            emptyList()
        } else {
            offersFor(
                goals = goals,
                counted = { goal -> goalCounts[goal.id]?.size ?: 0 },
                instances = goalEvents,
                // Null until DataStore and the provider have both answered; no answer is the
            // same as no colour for the calendar row's circle.
            choices = choices ?: CalendarChoices.none,
                now = inboxNow,
                window = window,
            )
        }
    }

    // The ghosts are the first half of those offers, and not a second run of the suggester:
    // computed twice they could drift apart, which is the one thing this is here to stop.
    val allGhosts = remember(allOffers) {
        allOffers.map { Ghost(it.goal.id, it.goal.title, it.at, it.goal.lengthMinutes) }
    }

    // The ones he has not waved away. Dismissals are the shell's own memory, written nowhere —
    // which is why they are filtered here and not inside `ghostsFor`, and why the Inbox below
    // still reads a dismissed goal's time from the unfiltered list, exactly as it did before.
    val ghosts = remember(allGhosts, dismissed) {
        allGhosts.filterNot { it.goalId in dismissed }
    }

    val offers = remember(allOffers, dismissed) {
        allOffers.filterNot { it.goal.id in dismissed }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.paper)) {
      // The window is edge to edge so the background runs under the system bars, but nothing
      // the app writes may sit under the clock. The bar below keeps its own inset.
      Box(modifier = Modifier.fillMaxSize().statusBarsPadding().nestedScroll(slimming)) {
        if (!permission.granted) {
            // The bar stays below this, so the app still looks like itself while it waits.
            CalendarPermissionScreen(
                onRequest = permission.request,
                throughSettings = permission.throughSettings,
            )
        } else {
            // The outer layout a shared element needs: a row tapped in Agenda and the detail
            // screen it opens are the same thing to Compose, so one grows into the other.
            SharedTransitionLayout {
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this,
                    // Provided here rather than around the whole shell: the screens inside the
                    // NavHost are the only things that register a drop target, and wrapping the
                    // shell put three hundred lines one indent out of step with their braces.
                    LocalDropTarget provides dropTarget,
                ) {
            NavHost(
                navController = navController,
                startDestination = Destination.start.route,
                // Tab to tab is a sideways move, the way the pill in the bar moves: the tabs
                // are a row, and two of these screens list the same day, so fading one into
                // the other drew both days' words on top of each other. Everything else — the
                // event detail, and coming back from it — keeps the fade it grew out of.
                enterTransition = {
                    tabSlideIn() ?: (fadeIn(move()) + scaleIn(move(), initialScale = 0.98f))
                },
                exitTransition = { tabSlideOut() ?: fadeOut(quick()) },
                popEnterTransition = {
                    tabSlideIn() ?: (fadeIn(move()) + scaleIn(move(), initialScale = 0.98f))
                },
                popExitTransition = { tabSlideOut() ?: fadeOut(quick()) },
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(Destination.AGENDA.route) {
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        AgendaScreen(
                            store = store,
                            choices = choices,
                            today = today,
                            onOpenEvent = { event, day ->
                                navController.openEvent(event, day, EventSurface.AGENDA)
                            },
                            onOpenSettings = { settingsOpen = true },
                            onOpenTasks = openTasks,
                            slim = slimming.slim,
                            // For the card over today: the clock it counts the rest of the day
                            // from, and the window it draws the day's shape across.
                            now = now,
                            window = window,
                            holidays = holidays,
                            ghostsOn = { day -> ghosts.filter { it.at.toLocalDate() == day } },
                            onAcceptGhost = { ghost -> acceptGhost(ghost) },
                            onDismissGhost = { ghost -> dismissed = dismissed + ghost.goalId },
                            // The bar floats over the list, so the last row has to clear it.
                            contentPadding = PaddingValues(bottom = BarClearance),
                        )
                    }
                }
                composable(Destination.CALENDAR.route) {
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                      // Opaque, like every tab: one slides over another and must hide what it
                      // covers, or Agenda's dates read through Den's hour labels.
                      Column(modifier = Modifier.fillMaxSize().background(colors.paper)) {
                        LevelSwitch(
                            level = level,
                            onPick = { picked ->
                                level = picked
                                zoomedFrom = null
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        // The level change is its own transition, inside the one navigation
                        // destination the three levels share: that is what lets a Měsíc cell
                        // grow into the day it opens.
                        AnimatedContent(
                            targetState = level,
                            transitionSpec = { fadeIn(move()) togetherWith fadeOut(quick()) },
                            modifier = Modifier.fillMaxSize(),
                            label = "level",
                        ) { shown ->
                          CompositionLocalProvider(LocalLevelVisibilityScope provides this) {
                            when (shown) {
                            CalendarLevel.TYDEN -> WeekScreen(
                                store = store,
                                choices = choices,
                                today = today,
                                now = now,
                                selectedWeek = selectedDay,
                                onOpenDay = { day ->
                                    selectedDay = day
                                    zoomedFrom = CalendarLevel.TYDEN
                                    level = CalendarLevel.DEN
                                    // Den is arriving, not being scrolled: it keeps its header.
                                    slimming.reset()
                                },
                                window = window,
                                contentPadding = PaddingValues(bottom = BarClearance),
                                offers = offers,
                                ghosts = ghosts,
                                // Through the same one function a dropped + and an accepted
                                // ghost go through, so a time taken here is written exactly
                                // like a time taken anywhere else.
                                onAccept = { offer, at ->
                                    acceptGhost(
                                        Ghost(
                                            goalId = offer.goal.id,
                                            title = offer.goal.title,
                                            at = at,
                                            lengthMinutes = offer.goal.lengthMinutes,
                                        ),
                                    )
                                },
                            )
                            CalendarLevel.MESIC -> MonthScreen(
                                store = store,
                                choices = choices,
                                today = today,
                                now = now,
                                holidays = holidaySource,
                                selectedMonth = selectedDay,
                                onOpenDay = { day ->
                                    selectedDay = day
                                    zoomedFrom = CalendarLevel.MESIC
                                    level = CalendarLevel.DEN
                                    slimming.reset()
                                },
                                onOpenEvent = { event, day ->
                                    navController.openEvent(event, day, EventSurface.MONTH)
                                },
                                window = window,
                                contentPadding = PaddingValues(bottom = BarClearance),
                            )
                            CalendarLevel.DEN ->
                        DayScreen(
                            store = store,
                            choices = choices,
                            today = today,
                            now = now.toLocalTime(),
                            onOpenEvent = { event, day ->
                                navController.openEvent(event, day, EventSurface.DAY)
                            },
                            selectedDay = selectedDay,
                            onDayChange = { selectedDay = it },
                            slim = slimming.slim,
                            holidays = holidays,
                            window = window,
                            contentPadding = PaddingValues(bottom = BarClearance),
                            // A long press on the grid: the sheet opens on that time, with
                            // nothing written until he saves.
                            onPickTime = { at ->
                                droppedAt = at
                                grownFrom = null
                                editorOpen = true
                            },
                            onResize = { instance, end ->
                                val request = Resizing(instance, end)
                                // A series asks which occurrences, after the finger has
                                // lifted; a one-off event just takes its new length.
                                if (instance.recurring) resizing = request
                                else writeResize(request, EditScope.ALL)
                            },
                            onMove = { instance, to ->
                                // Same shape as a resize: a series asks which occurrences once
                                // the finger has lifted, a one-off simply moves.
                                if (instance.recurring) moving = instance to to
                                else writeMove(instance, to, editScope = null)
                            },
                            ghostsOn = { day -> ghosts.filter { it.at.toLocalDate() == day } },
                            onAcceptGhost = { ghost -> acceptGhost(ghost) },
                            onDismissGhost = { ghost -> dismissed = dismissed + ghost.goalId },
                        )
                            }
                          }
                        }
                      }
                    }
                }
                composable(
                    EVENT_ROUTE,
                    // The shared element carries this one: the row grows into the screen. A
                    // fade over the top of it would only cost a full-screen layer per frame.
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None },
                ) { entry ->
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        EventDetailScreen(
                            eventId = entry.arguments?.getString("eventId")?.toLongOrNull() ?: -1L,
                            beginMillis = entry.arguments?.getString("beginMillis")?.toLongOrNull() ?: 0L,
                            day = LocalDate.ofEpochDay(
                                entry.arguments?.getString("epochDay")?.toLongOrNull() ?: 0L,
                            ),
                            surface = EventSurface.entries
                                .firstOrNull { it.tag == entry.arguments?.getString("surface") }
                                ?: EventSurface.NONE,
                            store = store,
                            choices = choices,
                            onBack = { navController.popBackStack() },
                            onEdit = {
                                editing = Editing(
                                    eventId = entry.arguments?.getString("eventId")?.toLongOrNull() ?: -1L,
                                    beginMillis = entry.arguments?.getString("beginMillis")?.toLongOrNull() ?: 0L,
                                )
                            },
                            onDelete = { repeating ->
                                val request = DeleteRequest(
                                    eventId = entry.arguments?.getString("eventId")?.toLongOrNull() ?: -1L,
                                    scope = EditScope.ALL,
                                    occurrenceStart = entry.arguments?.getString("beginMillis")?.toLongOrNull(),
                                )
                                // A series asks which occurrences; a one-off event has only
                                // the one, so there is nothing to ask and it goes at once.
                                if (repeating) deleting = request else startDelete(request)
                            },
                        )
                    }
                }
                composable(Destination.INBOX.route) {
                    InboxScreen(
                        items = captured,
                        goals = goals,
                        availability = inboxReach,
                        week = inboxWindow.days,
                        today = inboxNow.toLocalDate(),
                        freeMinutesOf = { day ->
                            freeMinutesOn(day, goalEvents, choices ?: CalendarChoices.none, inboxNow, window)
                        },
                        countedFor = { goal -> goalCounts[goal.id].orEmpty() },
                        slotFor = { goal -> allGhosts.firstOrNull { it.goalId == goal.id }?.at },
                        onOpen = { item ->
                            capturedItem = item
                            editorOpen = true
                        },
                        onDelete = { item -> deleteScope.launch { inbox.remove(item.id) } },
                        onNewGoal = {
                            editingGoal = null
                            goalSheetOpen = true
                        },
                        onEditGoal = { goal ->
                            editingGoal = goal
                            goalSheetOpen = true
                        },
                        onDeleteGoal = { goal ->
                            deleteScope.launch { inbox.removeGoal(goal.id) }
                        },
                        onAcceptSlot = { goal, at ->
                            // An offer, not a commitment: the editor opens on it and choosing a
                            // calendar is still the act that makes it an event.
                            acceptedSlot = EventDraft(
                                title = goal.title,
                                start = at,
                                end = at.plusMinutes(goal.lengthMinutes.toLong()),
                            )
                            editorOpen = true
                        },
                        contentPadding = PaddingValues(bottom = BarClearance),
                    )
                }
                composable(Destination.PLAN.route) {
                    PlanScreen(
                        day = planDay,
                        instances = planEvents,
                        choices = choices ?: CalendarChoices.none,
                        goals = goals,
                        items = captured,
                        now = inboxNow,
                        window = window,
                        // Never before the loaded window, and never more than a month ahead.
                        // A month from today rather than the end of this one: the last days of
                        // a month are exactly when a week needs planning, and a hard month
                        // edge left the arrow doing nothing at all on the thirtieth.
                        onDayChange = { wanted ->
                            planDay = wanted.coerceIn(inboxWindow.from, today.plusMonths(1))
                        },
                        colorOf = { store.colorFor(it, choices ?: CalendarChoices.none) },
                        carrying = carrying,
                        onCarry = { row, centre ->
                            carrying = row
                            carriedAt = centre
                            carriedMoved = false
                            carriedTick = dropTarget.drop(centre)?.at
                            // The lift is felt as well as seen, which the Motion table has
                            // asked for since it was written -- but felt only. The sound
                            // belongs to a step, and a lift is not one.
                            haptics.feel(Feel.Tick)
                        },
                        onCarryMove = { moved ->
                            if (carriedAt == null) return@PlanScreen
                            carriedAt = moved
                            carriedMoved = true
                            // One tick per snapped step: the ghost has arrived somewhere new.
                            val at = dropTarget.drop(moved)?.at
                            if (at != null && at != carriedTick) step(haptics, clicks)
                            carriedTick = at
                        },
                        // A tap is the drag's twin and ends in the same one writer: the Někdy
                        // item leaves the store, the Undo bar appears, and the one calendar
                        // question is asked if it has never been answered.
                        onTapRow = { row, at ->
                            val where = planCalendar
                            if (where != null) plan(row, at, where) else askingWhere = row to at
                        },
                        onCarryEnd = {
                            // Only a chip that was actually carried somewhere. A long press
                            // released in place is him changing his mind, which Compose reports
                            // as an ordinary end on this phone — Phase 3 learned it twice.
                            val row = carrying
                            val landed = carriedAt?.let { dropTarget.drop(it) }
                            if (carriedMoved && row != null && landed != null) {
                                val where = planCalendar
                                if (where != null) plan(row, landed.at, where)
                                else askingWhere = row to landed.at
                            }
                            carrying = null
                            carriedAt = null
                            carriedMoved = false
                            carriedTick = null
                        },
                        contentPadding = PaddingValues(bottom = BarClearance),
                    )
                }
                for (destination in Destination.entries - Destination.AGENDA -
                    Destination.CALENDAR - Destination.INBOX - Destination.PLAN) {
                    composable(destination.route) { PlaceholderScreen(destination) }
                }
            }
                }
            }
        }
      }

        FloatingBar(
            selected = selected,
            slim = slimming.slim,
            onSelect = { destination ->
                // A second tap on the tab you are already on brings Day back to today, which
                // matters because the shell restores whichever day was last shown.
                if (destination == selected && destination == Destination.CALENDAR) {
                    selectedDay = LocalDate.now()
                }
                navController.switchTab(destination)
            },
            // Live at last: it has been dimmed and inert since Phase 0, waiting for this sheet.
            onAdd = {
                grownFrom = plusCentre
                editorOpen = true
            },
            addEnabled = true,
            onPlaced = { centre -> plusCentre = centre },
            onDragStart = { at ->
                dragging = at
                carried = false
                ticked = dropTarget.drop(at)?.at
            },
            onDrag = { delta ->
                val moved = dragging?.plus(delta) ?: return@FloatingBar
                dragging = moved
                carried = true
                // One tick per snapped step, as `docs/design.md` has asked since Phase 2 and
                // nothing has ever done: the ghost has arrived somewhere new, so the thumb is
                // told. Silent while the finger moves inside the same quarter of an hour.
                val at = dropTarget.drop(moved)?.at
                if (at != null && at != ticked) step(haptics, clicks)
                ticked = at
            },
            onDragEnd = {
                // Whatever is on screen decides what the point meant; nothing registered means
                // nothing accepts it, and the ghost simply goes.
                // Only if the + was actually carried somewhere. A long press that never moved
                // is him changing his mind, and Compose reports that as an ordinary end on this
                // phone - so asking what was under the + itself gave him an event at whatever
                // hour the floating bar happened to be over.
                if (carried) {
                    dragging?.let { at ->
                        val drop = dropTarget.drop(at)
                        if (drop != null) {
                            droppedAt = drop.at
                            grownFrom = at
                            editorOpen = true
                        } else {
                            // Carried somewhere that is not a time: it goes back where it came
                            // from rather than being deleted in mid-air, which is the spring
                            // `docs/design.md` → Motion has been owed since Phase 3.
                            flyingHome = at
                        }
                    }
                }
                dragging = null
                ticked = null
            },
            // Picked up and put down without moving: he changed his mind. The ghost goes and
            // nothing is committed — asking what was under the + itself gave him an event at
            // whatever hour the bar happened to be floating over.
            onDragCancel = {
                dragging = null
                ticked = null
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = BarInset, vertical = BarInset),
        )

        // A zoom into Den is unwound by back rather than leaving the tab, as the spec asks.
        // Only while Kalendář is the screen in front: the level is still set behind another
        // tab, and back there has to leave the app as Phase 1 pinned it.
        BackHandler(enabled = zoomedFrom != null && selected == Destination.CALENDAR && !settingsOpen) {
            level = zoomedFrom ?: CalendarLevel.DEN
            zoomedFrom = null
        }

        // The + being carried, drawn in the shell's own overlay because it travels across
        // screens the bar knows nothing about. On Quick, which at 1500 stiffness is under the
        // finger rather than chasing it, and which is what makes the fifteen-minute snap a
        // movement instead of a jump — `docs/design.md` → Motion asks for exactly that.
        dragging?.let { at ->
            val ghost = dropTarget.drop(at)
            val density = LocalDensity.current
            val wanted = remember(at, ghost) {
                with(density) {
                    IntOffset(
                        (ghost?.bounds?.left ?: (at.x - GhostWidth.toPx() / 2f)).roundToInt(),
                        (ghost?.bounds?.top ?: (at.y - GhostHeight.toPx() / 2f)).roundToInt(),
                    )
                }
            }
            val placed by animateIntOffsetAsState(
                targetValue = wanted,
                animationSpec = Motion.quick(IntOffset.VisibilityThreshold),
                label = "ghost",
            )
            Box(
                modifier = Modifier
                    .testTag("drag-ghost")
                    .offset { placed }
                    .size(
                        width = ghost?.let { with(LocalDensity.current) { it.bounds.width.toDp() } }
                            ?: GhostWidth,
                        height = ghost?.let { with(LocalDensity.current) { it.bounds.height.toDp() } }
                            ?: GhostHeight,
                    )
                    .clip(DoDayShape.capsule(GhostHeight))
                    .background(colors.accent.copy(alpha = if (ghost == null) 0.25f else 0.45f)),
            )
        }

        // On its way back to the +. Playful, because this is something landing rather than
        // something merely moving, and it is the one overshoot the + ever gets.
        flyingHome?.let { from ->
            val density = LocalDensity.current
            val home = plusCentre
            val corner = { at: Offset ->
                with(density) {
                    IntOffset(
                        (at.x - GhostWidth.toPx() / 2f).roundToInt(),
                        (at.y - GhostHeight.toPx() / 2f).roundToInt(),
                    )
                }
            }
            val placed = remember(from) { Animatable(corner(from), IntOffset.VectorConverter) }
            LaunchedEffect(from, home) {
                // With nowhere to fly to it simply goes; the button has always been measured
                // by the time a drag can start, so this is the empty case and not a wait.
                if (home != null) {
                    placed.animateTo(corner(home), Motion.playful(IntOffset.VisibilityThreshold))
                }
                flyingHome = null
            }
            Box(
                modifier = Modifier
                    .testTag("drag-ghost")
                    .offset { placed.value }
                    .size(width = GhostWidth, height = GhostHeight)
                    .clip(DoDayShape.capsule(GhostHeight))
                    .background(colors.accent.copy(alpha = 0.25f)),
            )
        }

        // The chip being carried out of the store, in the same overlay and on the same spring:
        // the strip clips its own children, so a ghost drawn there would be cut off the moment
        // it left the strip.
        carriedAt?.let { at ->
            val ghost = dropTarget.drop(at)
            val density = LocalDensity.current
            val wanted = remember(at, ghost) {
                with(density) {
                    IntOffset(
                        (ghost?.bounds?.left ?: (at.x - GhostWidth.toPx() / 2f)).roundToInt(),
                        (ghost?.bounds?.top ?: (at.y - GhostHeight.toPx() / 2f)).roundToInt(),
                    )
                }
            }
            val placed by animateIntOffsetAsState(
                targetValue = wanted,
                animationSpec = Motion.quick(IntOffset.VisibilityThreshold),
                label = "plan-ghost",
            )
            Box(
                modifier = Modifier
                    .testTag("plan-ghost")
                    .offset { placed }
                    .size(
                        width = ghost?.let { with(density) { it.bounds.width.toDp() } }
                            ?: GhostWidth,
                        height = ghost?.let { with(density) { it.bounds.height.toDp() } }
                            ?: GhostHeight,
                    )
                    .clip(DoDayShape.capsule(GhostHeight))
                    .background(colors.accent.copy(alpha = if (ghost == null) 0.25f else 0.45f)),
            )
        }

        // Over the bar, like the Settings sheet, and fed the day Olda was looking at: the +
        // button on Den means "something on this day", not "something today".
        EditorSheet(
            visible = editorOpen,
            focusLine = editorFocusLine,
            freshFor = editorFreshFor,
            writer = writer,
            calendars = calendars,
            // Null until DataStore and the provider have both answered, and no answer is the
            // same as no colour for the calendar row's circle.
            choices = choices ?: CalendarChoices.none,
            // The day Olda was looking at, or today when he was in Agenda.
            prefill = editing?.draft?.start
                ?: droppedAt
                ?: acceptedSlot?.start
                ?: capturedItem?.wishedFor
                ?: prefillFor(selectedDay.takeIf { selected == Destination.CALENDAR }, now),
            onDismiss = { closeEditor() },
            now = now,
            // A captured line opens as a draft with no id, so saving it writes a new event —
            // and its row leaves the Inbox once that has happened.
            //
            // Built once per item, not per clock tick: an item with no wished-for day falls back
            // to a prefill derived from `now`, which turns with the hour — and a draft that
            // changes re-keys the editor's whole state, which is the bug Task 3 fixed surviving
            // on this one path.
            editing = editing?.draft ?: capturedDraft ?: acceptedSlot,
            occurrenceStart = editing?.beginMillis,
            onCapture = { item -> inbox.add(item) },
            onSaved = {
                haptics.feel(Feel.Done)
                capturedItem?.let { item -> deleteScope.launch { inbox.remove(item.id) } }
            },
            defaultReminderMinutes = stored?.defaultReminderMinutes ?: NO_REMINDER,
            anchor = grownFrom,
        )
        BackHandler(enabled = editorOpen) { closeEditor() }

        // Which occurrences a dragged edge changes, asked once the finger has lifted rather
        // than in the middle of the gesture.
        ScopeDialog(
            visible = resizing != null,
            onPick = { scope -> resizing?.let { writeResize(it, scope) } },
            onDismiss = { resizing = null },
        )

        // Which occurrences of a repeating event a delete takes, asked before anything goes.
        ScopeDialog(
            visible = deleting != null,
            onPick = { scope -> deleting?.let { startDelete(it.copy(scope = scope)) } },
            onDismiss = { deleting = null },
            title = stringResource(R.string.scope_title_delete),
        )

        // The one question, asked on the first drop and never again. Only calendars Do-day
        // shows and can write to: a thing written anywhere else would not be on the grid he
        // dropped it onto.
        PlanCalendarSheet(
            visible = askingWhere != null,
            calendars = calendars.filter { it.writable && choices?.shows(it.id) == true },
            onPick = { picked ->
                val (row, at) = askingWhere ?: return@PlanCalendarSheet
                askingWhere = null
                deleteScope.launch { settings.update { it.copy(planCalendarId = picked) } }
                plan(row, at, picked)
            },
            onDismiss = { askingWhere = null },
        )
        BackHandler(enabled = askingWhere != null) { askingWhere = null }
        // The phone's calendars are read when the editor opens; Plán needs them too.
        LaunchedEffect(askingWhere != null) {
            if (askingWhere != null) {
                calendars = runCatching { store.calendars() }.getOrDefault(calendars)
            }
        }

        // Which occurrences a carried event changes, asked once the finger has lifted.
        ScopeDialog(
            visible = moving != null,
            onPick = { scope -> moving?.let { (instance, to) -> writeMove(instance, to, scope) } },
            onDismiss = { moving = null },
        )

        // One bar, for whatever he has just done. Five seconds, and then it is his.
        undoable?.let { undo ->
            LaunchedEffect(undo) {
                delay(UNDO_MILLIS)
                undoable = null
            }
            UndoBar(
                text = stringResource(
                    when (undo) {
                        is Undoable.Planned -> R.string.plan_done
                        is Undoable.Moved -> R.string.move_done
                        Undoable.Deleted -> R.string.delete_done
                    },
                ),
                onUndo = {
                    haptics.feel(Feel.Undone)
                    undoable = null
                    when (undo) {
                        is Undoable.Planned -> {
                            justPlanned = justPlanned.filterNot { it.eventId == undo.eventId }
                            undo.goalId?.let { dismissed = dismissed - it }
                            store.hide(undo.eventId, from = null)
                            deleteScope.launch {
                                runCatching { writer.delete(undo.eventId, EditScope.ALL, null) }
                                store.unhide()
                                undo.item?.let { inbox.add(it) }
                            }
                        }

                        is Undoable.Moved -> deleteScope.launch {
                            runCatching {
                                writer.save(undo.before, EditScope.ALL, undo.occurrenceStart)
                            }
                        }

                        Undoable.Deleted -> {
                            heldDelete.undo()
                            store.unhide()
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = BarInset, vertical = BarClearance),
            )
        }

        // Last in the box, so it covers the bar as well as the list.
        SettingsSheet(
            visible = settingsOpen,
            store = store,
            settings = settings,
            onDismiss = { settingsOpen = false },
            notifications = notifications,
        )
        BackHandler(enabled = settingsOpen) { settingsOpen = false }

        GoalSheet(
            visible = goalSheetOpen,
            editing = editingGoal,
            onSave = { goal ->
                goalSheetOpen = false
                deleteScope.launch {
                    if (editingGoal == null) inbox.addGoal(goal) else inbox.updateGoal(goal)
                }
            },
            onDismiss = { goalSheetOpen = false },
        )
        BackHandler(enabled = goalSheetOpen) { goalSheetOpen = false }
    }
}

/**
 * Switch to a top-level tab the way a bottom bar should: one entry per tab at most, the tab's own
 * scroll position restored, and Agenda always underneath.
 *
 * Keeping Agenda on the stack is what makes back from any other tab return to Agenda, and back
 * on Agenda leave the app — which is also what the system's back-to-home preview animates.
 */
private fun NavHostController.switchTab(destination: Destination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun <T> move(): FiniteAnimationSpec<T> = Motion.move()

private fun <T> quick(): FiniteAnimationSpec<T> = Motion.quick()

/**
 * The detail route. The day travels with the event so a multi-day one knows which day was
 * tapped, and the surface travels so the screen grows out of the drawing that was tapped and
 * not out of some other drawing of the same hour on a screen that happens to be on stage.
 */
internal const val EVENT_ROUTE = "event/{surface}/{eventId}/{beginMillis}/{epochDay}"

/** One drawing of one event on one day, as the detail route spells it. */
internal fun eventRoute(
    eventId: Long,
    beginMillis: Long,
    day: LocalDate,
    surface: EventSurface = EventSurface.NONE,
): String = "event/${surface.tag}/$eventId/$beginMillis/${day.toEpochDay()}"

private fun NavHostController.openEvent(
    instance: EventInstance,
    day: LocalDate,
    surface: EventSurface,
) {
    navigate(eventRoute(instance.eventId, instance.beginMillis, day, surface))
}

/**
 * An event the editor has been asked to open, and the occurrence it was asked about.
 *
 * [draft] is filled in once the series has been read and moved onto that occurrence; until then
 * the sheet has nothing to show, which is why it opens only when the draft arrives.
 */
private data class Editing(
    val eventId: Long,
    val beginMillis: Long,
    val draft: cz.olda.doday.data.EventDraft? = null,
)

/**
 * The bar that says an event has gone and offers it back.
 *
 * Tapping anywhere on it undoes, rather than hunting a small word: the whole bar is the button,
 * because the five seconds are short and the mistake it covers is not.
 */
@Composable
private fun UndoBar(text: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("undo-bar")
            .clip(DoDayShape.card)
            .background(colors.card)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onUndo)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = DoDayType.bodySoft,
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.delete_undo),
            style = DoDayType.body,
            color = colors.accentText,
        )
    }
}

/** An edge dragged in Den: which occurrence it was, and where the finger left its end. */
private data class Resizing(
    val instance: cz.olda.doday.data.EventInstance,
    val end: java.time.LocalDateTime,
)

/**
 * A captured line as the editor sees it: an event with no id and no calendar yet.
 *
 * No id, so saving writes a new event rather than changing one; no calendar, because choosing
 * one is exactly the act that turns a captured thought into something on a day.
 */
private fun InboxItem.asDraft(fallback: java.time.LocalDateTime): cz.olda.doday.data.EventDraft {
    val start = wishedFor ?: fallback
    return cz.olda.doday.data.EventDraft(
        title = title,
        start = start,
        end = start.plusMinutes(lengthMinutes.toLong()),
    )
}
