package cz.olda.doday.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.InboxContract
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Inside this many minutes of a start, a countdown is on screen and has to keep moving. */
private const val COUNTDOWN_MINUTES = 60L

/** How often the widgets redraw while a countdown is running. */
private const val CLOSE_STEP = 5L

/** How often they redraw otherwise, which is what the free-hours figure needs. */
private const val FAR_STEP = 15L

/** The job id the calendar watch holds. Append only: changing it orphans a scheduled job. */
private const val WATCH_JOB_ID = 4311

/** How long the job waits for the calendar to settle before it runs. */
private val SETTLE: Duration = Duration.ofSeconds(10)

/** And how long it will wait at most, however much more keeps arriving. */
private val SETTLE_AT_MOST: Duration = Duration.ofSeconds(60)

/** One alarm for all the widgets, so three providers arming it do not make three alarms. */
private const val WAKE_REQUEST = 43_110

/** How wide a window the inexact alarm may land in. */
private val WAKE_SLACK: Duration = Duration.ofMinutes(2)

/**
 * When any widget's words next change.
 *
 * Pure, because the rule is the whole of the decision and a rule that needs a phone to check is
 * a rule nobody checks. Three things move: a countdown ("za 25 minut"), which has to tick while
 * it is on screen; an event starting or ending, which changes which two capsules Dnes shows;
 * and the free-hours figure, which shrinks all day whether or not anything happens.
 *
 * Never the same minute twice and never in the past: an alarm set for now fires at once and the
 * next render sets it again, which is a loop that empties the battery by lunchtime.
 */
internal fun nextWake(now: LocalDateTime, events: List<EventInstance>): LocalDateTime {
    val counting = events.any {
        it.start.isAfter(now) && Duration.between(now, it.start).toMinutes() < COUNTDOWN_MINUTES
    }
    val step = if (counting) CLOSE_STEP else FAR_STEP
    val from = now.truncatedTo(ChronoUnit.MINUTES)
    val tick = from.plusMinutes(step - from.minute % step)
    val edge = events
        .flatMap { listOf(it.start, it.end) }
        .filter { it.isAfter(now) }
        .minOrNull()
    return listOfNotNull(tick, edge).min()
}

/**
 * Watch the calendar itself, so an event added on the laptop reaches the home screen.
 *
 * A content trigger rather than a poll: `JobScheduler` wakes us when the calendar provider
 * changes and not otherwise, which is the difference between noticing a new event in a few
 * seconds and noticing it in half an hour. A content-trigger job runs once and has to be
 * scheduled again, which [CalendarWatchJob] does as its last act.
 */
internal fun scheduleCalendarWatch(context: Context) {
    val builder =
        JobInfo.Builder(WATCH_JOB_ID, ComponentName(context, CalendarWatchJob::class.java))
    // The calendar, and the shared Inbox beside it: a goal typed or ticked off in the task app
    // changes what Cíle counts, and a Někdy line captured there changes what is waiting.
    for (uri in watchedUris()) {
        builder.addTriggerContentUri(
            JobInfo.TriggerContentUri(uri, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS),
        )
    }
    val job = builder
        // A sync writes a hundred rows one after another; waiting for it to settle turns a
        // hundred wake-ups into one.
        .setTriggerContentUpdateDelay(SETTLE.toMillis())
        .setTriggerContentMaxDelay(SETTLE_AT_MOST.toMillis())
        .build()
    runCatching { context.getSystemService(JobScheduler::class.java)?.schedule(job) }
}

/**
 * Everything a change in which gives the cards something new to say.
 *
 * A function and not a top-level `val`: `nextWake` above is a pure rule with unit tests, and on
 * the JVM `android.net.Uri` is a stub that throws. A list built when this file is first touched
 * took all five of those tests down with `ExceptionInInitializerError`.
 */
private fun watchedUris(): List<Uri> = listOf(
    CalendarContract.CONTENT_URI,
    InboxContract.items(InboxContract.DEFAULT_AUTHORITY),
    InboxContract.goals(InboxContract.DEFAULT_AUTHORITY),
    InboxContract.tasks(InboxContract.DEFAULT_AUTHORITY),
)

/** What the pending watch is listening to — for the test, which has nothing else to look at. */
internal fun scheduledTriggerUris(context: Context): List<Uri> =
    context.getSystemService(JobScheduler::class.java)
        ?.getPendingJob(WATCH_JOB_ID)
        ?.triggerContentUris
        ?.mapNotNull { it?.uri }
        .orEmpty()

/** The last widget has gone: stop watching. */
internal fun cancelCalendarWatch(context: Context) {
    runCatching { context.getSystemService(JobScheduler::class.java)?.cancel(WATCH_JOB_ID) }
}

/** Whether the watch is scheduled — for the test that would otherwise have nothing to look at. */
internal fun calendarWatchScheduled(context: Context): Boolean =
    context.getSystemService(JobScheduler::class.java)?.getPendingJob(WATCH_JOB_ID) != null

/**
 * Ask to be woken when the widgets next have something new to say.
 *
 * Inexact on purpose. The app holds `USE_EXACT_ALARM` for Olda's reminders, which are promises;
 * a widget being two minutes late with a countdown is not one, and spending an exact alarm on
 * it every five minutes would be spending his battery on a lie about how much it matters.
 *
 * Armed by each provider after it renders, so the chain heals itself: a missed alarm, a reboot,
 * a force-stop — the next `updatePeriodMillis` tick renders, and rendering arms the next wake.
 */
internal fun scheduleWakeAt(context: Context, at: LocalDateTime) {
    val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val pending = wakePending(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
    runCatching {
        context.getSystemService(AlarmManager::class.java)?.setWindow(
            AlarmManager.RTC,
            millis,
            WAKE_SLACK.toMillis(),
            pending,
        )
    }
}

/** The last widget has gone: nothing left to wake for. */
internal fun cancelWake(context: Context) {
    val pending = wakePending(context, PendingIntent.FLAG_NO_CREATE) ?: return
    runCatching { context.getSystemService(AlarmManager::class.java)?.cancel(pending) }
    pending.cancel()
}

/** Whether a wake is armed — for the test, and for [cancelWake] to find it. */
internal fun wakeArmed(context: Context): Boolean =
    wakePending(context, PendingIntent.FLAG_NO_CREATE) != null

private fun wakePending(context: Context, flags: Int): PendingIntent? = PendingIntent.getBroadcast(
    context,
    WAKE_REQUEST,
    Intent(context, WidgetWakeReceiver::class.java).setAction(ACTION_WIDGET_WAKE),
    flags or PendingIntent.FLAG_IMMUTABLE,
)

/** What the wake alarm sends. Its own action, so nothing else can be mistaken for it. */
internal const val ACTION_WIDGET_WAKE = "cz.olda.doday.action.WIDGET_WAKE"

/**
 * The alarm went off: redraw, which arms the next one.
 *
 * It does not arm the wake itself. Rendering is where the events are already in hand, so the
 * provider that knows what is coming decides when to look again.
 */
class WidgetWakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WIDGET_WAKE) return
        refreshWidgets(context)
    }
}

/**
 * The widgets that read the calendar, and so the ones the watch and the wake are for.
 *
 * Not `WIDGET_PROVIDERS`: that list is everything the app redraws when a setting changes, and
 * it holds Měsíc, which has a loader of its own, and Přidat, which reads nothing at all.
 * Counting those two would have had Přidat alone hold the calendar watch open for ever.
 */
internal val WATCHING_PROVIDERS: List<Class<out AppWidgetProvider>> = listOf(
    NextWidgetProvider::class.java,
    TodayWidgetProvider::class.java,
    GoalsWidgetProvider::class.java,
    AgendaWidgetProvider::class.java,
)

/**
 * The first of these widgets has been placed.
 *
 * The watch and the wake are shared, so the second widget placed finds them already there.
 */
internal fun startWatching(context: Context) {
    scheduleCalendarWatch(context)
}

/**
 * Make sure the watch is there, called from every render.
 *
 * `onEnabled` fires only when the *first* widget of a provider is placed, and the job is not
 * persisted — that would be a permission — so a reboot or a force-stop drops it and nothing
 * would ever have asked for it again. Rendering is the one thing that keeps happening, through
 * the half-hourly `updatePeriodMillis` floor, so rendering is where the watch is made sure of.
 *
 * Guarded rather than scheduled blindly: re-scheduling a job with the same id replaces the
 * pending one, and with it the content changes it has already recorded.
 */
internal fun ensureCalendarWatch(context: Context) {
    if (!calendarWatchScheduled(context)) scheduleCalendarWatch(context)
}

/**
 * One of these widgets has been taken away.
 *
 * The first removed must not take the watch from the others, so this counts the ones that are
 * left — and counts only [WATCHING_PROVIDERS], because a Přidat still on the home screen is no
 * reason to keep reading the calendar.
 */
internal fun stopWatching(context: Context) {
    val manager = android.appwidget.AppWidgetManager.getInstance(context)
    val anyLeft = WATCHING_PROVIDERS.any {
        manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty()
    }
    if (anyLeft) return
    cancelCalendarWatch(context)
    cancelWake(context)
}
