package cz.olda.doday.widget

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
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Dnes, read off the views a launcher would inflate.
 *
 * Every number it shows is decided in `todayContent` and checked there without a phone. What is
 * left for a device is the part that needs resources and a Canvas: the Czech words, the two
 * drawn bitmaps and their descriptions, and where a tap lands.
 */
@RunWith(AndroidJUnit4::class)
class TodayWidgetTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.of(2026, 12, 3)
    private val now: LocalDateTime = today.atTime(10, 0)
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(from: LocalDateTime, to: LocalDateTime, title: String) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = from,
        end = to,
        color = 0,
        recurring = false,
        beginMillis = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun content(vararg events: EventInstance) = todayContent(
        WidgetData(events.toList(), choices, emptyList(), FreeWindow.Default, dark = false),
        now,
    )

    private fun inflate(content: TodayContent?): View =
        todayViews(context, appWidgetId = 7, content = content, today = today, dark = false)
            .apply(context, FrameLayout(context))

    private fun text(view: View, id: Int) = view.findViewById<TextView>(id).text.toString()

    @Test fun itNamesTheDayAndCountsTheEvents() {
        val view = inflate(
            content(
                event(now.plusHours(1), now.plusHours(2), "Porada"),
                event(now.plusHours(4), now.plusHours(5), "Revize"),
            ),
        )

        assertEquals("3", text(view, R.id.today_day))
        assertEquals("Čtvrtek", text(view, R.id.today_weekday))
        assertTrue(
            "the subtitle does not count the day: " + text(view, R.id.today_subtitle),
            text(view, R.id.today_subtitle).contains(context.getString(R.string.widget_today_events_few, 2)),
        )
        assertTrue(
            "the month is missing: " + text(view, R.id.today_subtitle),
            text(view, R.id.today_subtitle).contains("prosinec"),
        )
    }

    @Test fun theFreePillSaysHowManyHours() {
        val one = content(event(now.plusHours(1), now.plusHours(2), "Porada"))

        assertEquals(
            context.getString(R.string.widget_today_free, one.freeHours),
            text(inflate(one), R.id.today_free),
        )
    }

    @Test fun aCapsuleOpensItsEvent() {
        val porada = event(now.plusHours(1), now.plusHours(2), "Porada")
        val one = content(porada)

        assertEquals("Porada", text(inflate(one), R.id.today_first_title))
        assertTrue(
            "the capsule was not tappable",
            inflate(one).findViewById<View>(R.id.today_first_box).hasOnClickListeners(),
        )
        assertEquals(
            porada.eventId,
            capsuleIntent(context, one.capsules.first()).getLongExtra("cz.olda.doday.extra.EVENT_ID", -1),
        )
    }

    @Test fun anywhereElseOpensAgenda() {
        assertTrue(
            "the card was not tappable",
            inflate(content()).findViewById<View>(R.id.today_card).hasOnClickListeners(),
        )
        assertEquals(
            Destination.AGENDA.name,
            agendaIntent(context).getStringExtra(EXTRA_OPEN_TAB),
        )
    }

    @Test fun withoutCalendarAccessItAsksForIt() {
        val view = inflate(null)

        assertEquals(context.getString(R.string.widget_no_access), text(view, R.id.today_first_empty))
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.today_first_empty).visibility)
    }

    /** With nothing left today and nothing tomorrow, the empty half says the day is free. */
    @Test fun anEmptyHalfSaysTheRestOfTheDayIsFree() {
        val view = inflate(content())

        assertEquals(context.getString(R.string.widget_today_empty), text(view, R.id.today_first_empty))
    }

    @Test fun theDrawnPartsAreDescribedForTalkBack() {
        val view = inflate(content(event(now.plusHours(1), now.plusHours(2), "Porada")))

        assertEquals(
            "Čtvrtek 3. prosince",
            view.findViewById<ImageView>(R.id.today_cookie).contentDescription.toString(),
        )
        val bar = view.findViewById<ImageView>(R.id.today_bar)
        assertNotNull("the bar was not drawn", bar.drawable)
        assertEquals(
            context.getString(
                R.string.widget_today_bar, 6, 22,
                context.getString(R.string.widget_today_free, content(event(now.plusHours(1), now.plusHours(2), "Porada")).freeHours),
            ),
            bar.contentDescription.toString(),
        )
    }
}
