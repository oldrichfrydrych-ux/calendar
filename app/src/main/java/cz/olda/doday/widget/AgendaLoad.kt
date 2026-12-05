package cz.olda.doday.widget

import cz.olda.doday.ui.inbox.inboxWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

// Where Agenda's data comes from: which days are read, and the one read two readers share. No
// Android here either. The card draws seven days but cannot be read from seven days: a goal is
// counted over its whole period and offered at the hour it usually has, and both look backwards.

/**
 * The first day the card's data is read from.
 *
 * The Inbox screen's own window, so the app and the home screen cannot offer two different
 * Tuesdays — it reaches back to the first of the month and four weeks before this week,
 * whichever is further, which is what a month goal's count and a preferred hour need.
 */
internal fun agendaFrom(today: LocalDate): LocalDate = inboxWeek(today).from

/** The last day, inclusive: today and the six after it, which is what the card shows. */
internal fun agendaTo(today: LocalDate): LocalDate =
    today.plusDays((AGENDA_DAYS - 1).toLong())

/** The broadcasts the manifest asks for, and the ones the provider has to answer itself. */
private val REDRAW_ACTIONS = setOf(
    "android.intent.action.DATE_CHANGED",
    "android.intent.action.TIME_SET",
    "android.intent.action.TIMEZONE_CHANGED",
)

/**
 * Whether this broadcast changes what the card says.
 *
 * `AppWidgetProvider.onReceive` handles the `APPWIDGET_*` actions and ignores everything else,
 * so the three the manifest asks for are only answered because `onReceive` is overridden and
 * asks this. Agenda is the widget that needs them most: at midnight every header moves down a
 * day and "Zítra" becomes today, and until the next wake alarm the card would say otherwise.
 */
internal fun agendaRedrawOn(action: String?): Boolean = action in REDRAW_ACTIONS

/** How long the provider's read is good enough for the rows service to use. */
private const val SNAPSHOT_FRESH_SECONDS = 30L

/**
 * The provider's read, held for the rows service that is asked a moment later.
 *
 * One refresh of the card is two reads otherwise — the provider's, for the header, and the rows
 * service's, when the launcher asks it for the list — each a calendar query and each a trip to
 * the task app's content provider, which starts that app up. Part two took exactly that cost
 * out of Dnes and Další; a widget drawn from two reads also lets the header and the list
 * disagree about the same Tuesday.
 *
 * Deliberately not a cache with ids in it: both cards on a home screen are drawn from one read
 * in one pass, and a read older than half a minute is loaded again rather than drawn.
 */
internal object AgendaSnapshot {

    @Volatile
    private var read: WidgetData? = null

    @Volatile
    private var readAt: LocalDateTime? = null

    fun put(data: WidgetData?, at: LocalDateTime) {
        read = data
        readAt = at
    }

    fun clear() {
        read = null
        readAt = null
    }

    /**
     * The held read, if it is recent enough to stand for [now].
     *
     * A read from the future is no read: the clock can go backwards — a timezone change, a
     * corrected phone — and "within half a minute" has to mean behind us, not either side.
     * That one is refused and kept, because the clock coming forward again makes it a read of
     * this moment after all.
     *
     * A read that has gone stale is let go. Refusing it would be enough for the card, but this
     * object is a static field in whichever process the launcher binds the row service in, and
     * the five weeks of instances behind a refused read would sit there for as long as that
     * process lives.
     */
    fun take(now: LocalDateTime, freshSeconds: Long = SNAPSHOT_FRESH_SECONDS): WidgetData? {
        val at = readAt ?: return null
        val data = read ?: return null
        if (at.isAfter(now)) return null
        if (Duration.between(at, now).seconds > freshSeconds) {
            clear()
            return null
        }
        return data
    }
}
