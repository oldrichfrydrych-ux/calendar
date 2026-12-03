package cz.olda.doday.widget

import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Další, read off the views a launcher would inflate.
 *
 * The numbers are decided in `nextContent` and tested there without a phone; this is about what
 * reaches the screen — the words, the colours, and where a tap goes.
 */
@RunWith(AndroidJUnit4::class)
class NextWidgetTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val now: LocalDateTime = LocalDateTime.of(2026, 12, 3, 10, 0)
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(from: LocalDateTime, to: LocalDateTime, title: String) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = title,
        location = "Zasedačka 3",
        description = null,
        allDay = false,
        start = from,
        end = to,
        color = 0,
        recurring = false,
        beginMillis = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun content(vararg events: EventInstance) = nextContent(
        WidgetData(events.toList(), choices, emptyList(), FreeWindow.Default, dark = false),
        now,
    )

    private fun inflate(content: NextContent?, tall: Boolean, wide: Boolean = true): View {
        val views = nextViews(context, appWidgetId = 11, content = content, dark = false, tall = tall, wide = wide)
        return views.apply(context, FrameLayout(context))
    }

    private fun text(view: View, id: Int) = view.findViewById<TextView>(id).text.toString()

    @Test fun theTwoByTwoShowsTheTimeTheTitleAndWhatIsAfter() {
        val first = event(now.plusMinutes(25), now.plusMinutes(90), "Porada")
        val second = event(now.plusHours(4), now.plusHours(5), "Revize")

        val view = inflate(content(first, second), tall = true)

        assertEquals("10:25", text(view, R.id.next_time))
        assertEquals("Porada", text(view, R.id.next_title))
        assertTrue("the countdown is missing", text(view, R.id.next_soon).contains("25"))
        assertTrue("the place is missing", text(view, R.id.next_detail).contains("Zasedačka 3"))
        assertTrue("what is after is missing", text(view, R.id.next_after).contains("Revize"))
    }

    /** At one row the whole card is the calendar's capsule colour, not white. */
    @Test fun theOneRowSizeIsTheWholeCardInTheCalendarsColour() {
        val view = inflate(content(event(now.plusMinutes(25), now.plusHours(1), "Porada")), tall = false)

        assertEquals(
            PorterDuffColorFilter(
                WidgetPalette.of(false).calendar(CalendarColor.WORK.name).capsule,
                PorterDuff.Mode.SRC_ATOP,
            ),
            view.findViewById<ImageView>(R.id.next_card).colorFilter,
        )
    }

    /** Narrow, and the trailing pill has nowhere to go. */
    @Test fun theNarrowOneRowSizeDropsThePill() {
        val one = content(event(now.plusMinutes(25), now.plusHours(1), "Porada"))

        assertEquals(View.GONE, inflate(one, tall = false, wide = false).findViewById<View>(R.id.next_soon_box).visibility)
        assertEquals(View.VISIBLE, inflate(one, tall = false, wide = true).findViewById<View>(R.id.next_soon_box).visibility)
    }

    @Test fun withNothingAheadItSaysSo() {
        val view = inflate(content(), tall = true)

        assertEquals(context.getString(R.string.widget_next_empty), text(view, R.id.next_title))
    }

    /** Review Focus: no access is a different card from an empty one. */
    @Test fun withoutCalendarAccessItAsksForIt() {
        val view = inflate(null, tall = true)

        assertEquals(context.getString(R.string.widget_no_access), text(view, R.id.next_title))
    }

    @Test fun theCardIsTappableInEveryState() {
        for (state in listOf(content(event(now.plusHours(1), now.plusHours(2), "Porada")), content(), null)) {
            for (tall in listOf(true, false)) {
                assertTrue(
                    "a card was not tappable",
                    inflate(state, tall).findViewById<View>(R.id.next_card).hasOnClickListeners(),
                )
            }
        }
    }

    /** The tap carries the reminder's own extras, so the shell opens the detail it already can. */
    @Test fun theIntentNamesTheEvent() {
        val one = event(now.plusHours(1), now.plusHours(2), "Porada")
        val intent = eventIntent(context, content(one))

        assertEquals(one.eventId, intent.getLongExtra("cz.olda.doday.extra.EVENT_ID", -1))
    }

    @Test fun anEventUnderWayReadsTeď() {
        val view = inflate(content(event(now.minusMinutes(5), now.plusHours(1), "Běží")), tall = true)

        assertEquals(context.getString(R.string.widget_next_now), text(view, R.id.next_soon))
    }

    /** Czech counts: one minute, two minutes, five minutes are three different words. */
    @Test fun theCountdownIsInCzech() {
        fun soonAt(minutes: Long) = text(
            inflate(content(event(now.plusMinutes(minutes), now.plusHours(3), "Porada")), tall = true),
            R.id.next_soon,
        )

        assertEquals(context.getString(R.string.widget_next_soon_one, 1), soonAt(1))
        assertEquals(context.getString(R.string.widget_next_soon_few, 2), soonAt(2))
        assertEquals(context.getString(R.string.widget_next_soon_many, 5), soonAt(5))
    }
}
