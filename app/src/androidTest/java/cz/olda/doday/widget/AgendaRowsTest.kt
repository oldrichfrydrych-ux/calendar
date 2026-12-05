package cz.olda.doday.widget

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.notify.ReminderNotifications
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * One Agenda row, read off the views a launcher would inflate.
 *
 * Where a row belongs and what order rows come in is settled in `AgendaContentTest` without a
 * phone. What is left for a device is the Czech wording, the colours, and what a tap carries.
 */
@RunWith(AndroidJUnit4::class)
class AgendaRowsTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val light = WidgetPalette.of(dark = false)
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(LocalDate.of(2026, 12, day), LocalTime.of(hour, minute))

    private fun eventRow(
        title: String = "Porada",
        from: LocalDateTime = at(4, 9),
        to: LocalDateTime = at(4, 11, 30),
        allDay: Boolean = false,
        place: String? = null,
    ) = AgendaEventRow(
        title = title,
        start = from,
        end = to,
        allDay = allDay,
        place = place,
        calendar = CalendarColor.WORK.name,
        eventId = ++ids,
        beginMillis = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun instance(title: String, from: LocalDateTime) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = from,
        end = from.plusHours(1),
        color = 0,
        recurring = false,
        beginMillis = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    /** The row, inflated into a real parent, so its texts can be read as the launcher sees them. */
    private fun inflate(row: AgendaRow, palette: WidgetPalette = light): ViewGroup {
        val parent = FrameLayout(context)
        val views = agendaRowViews(context, row, palette)
        parent.addView(views.apply(context, parent))
        return parent
    }

    private fun textOf(parent: ViewGroup, id: Int): String =
        (parent.findViewById<TextView>(id)).text.toString()

    @Test fun anEventRowShowsItsTimeTitleEndAndPlace() {
        val parent = inflate(eventRow(place = "Brno"))

        assertEquals("09:00", textOf(parent, R.id.agenda_event_time))
        assertEquals("Porada", textOf(parent, R.id.agenda_event_title))
        assertEquals("do 11:30 · Brno", textOf(parent, R.id.agenda_event_meta))
    }

    @Test fun anEventWithNoPlaceSaysOnlyWhenItEnds() {
        val parent = inflate(eventRow(place = null))

        assertEquals("do 11:30", textOf(parent, R.id.agenda_event_meta))
    }

    @Test fun anEventWithABlankPlaceIsTreatedAsHavingNone() {
        val parent = inflate(eventRow(place = "   "))

        assertEquals("do 11:30", textOf(parent, R.id.agenda_event_meta))
    }

    @Test fun anAllDayRowSaysCelyDenInsteadOfATime() {
        val parent = inflate(eventRow(from = at(4, 0), to = at(5, 0), allDay = true))

        assertEquals(context.getString(R.string.widget_agenda_all_day), textOf(parent, R.id.agenda_event_time))
    }

    @Test fun aSuggestionRowShowsTheSlotTheGoalAndItsLength() {
        val parent = inflate(AgendaSuggestionRow("g", "Běh", at(4, 18), 90))

        assertEquals("Volno 18:00 – 19:30 · cíl", textOf(parent, R.id.agenda_suggestion_slot))
        assertEquals("Běh · 90 min", textOf(parent, R.id.agenda_suggestion_goal))
    }

    @Test fun aSuggestionsPlusIsLabelledWithItsGoal() {
        val parent = inflate(AgendaSuggestionRow("g", "Běh", at(4, 18), 45))

        assertEquals(
            context.getString(R.string.widget_agenda_plan, "Běh"),
            parent.findViewById<android.view.View>(R.id.agenda_suggestion_plus)
                .contentDescription.toString(),
        )
    }

    @Test fun tomorrowsHeaderSaysZitraAndALaterDaySaysItsWeekday() {
        val soon = inflate(AgendaDayRow(LocalDate.of(2026, 12, 4), tomorrow = true))
        assertEquals(context.getString(R.string.tomorrow), textOf(soon, R.id.agenda_day_word))
        assertEquals("pátek 4. prosince", textOf(soon, R.id.agenda_day_date))

        val later = inflate(AgendaDayRow(LocalDate.of(2026, 12, 5), tomorrow = false))
        assertEquals("Sobota", textOf(later, R.id.agenda_day_word))
        assertEquals("sobota 5. prosince", textOf(later, R.id.agenda_day_date))
    }

    @Test fun anEventRowCarriesTheExtrasThatOpenItsDetail() {
        val row = eventRow()
        val fill = agendaRowFillIn(row)

        assertNotNull(fill)
        assertEquals(row.eventId, fill!!.getLongExtra(ReminderNotifications.EXTRA_EVENT_ID, -1L))
        assertEquals(row.beginMillis, fill.getLongExtra(ReminderNotifications.EXTRA_BEGIN, 0L))
        assertEquals(false, fill.getBooleanExtra(ReminderNotifications.EXTRA_ALL_DAY, true))
        assertNull("a fill-in names no component of its own", fill.component)
    }

    @Test fun aSuggestionsFillInAsksForTheAgendaTab() {
        val fill = agendaRowFillIn(AgendaSuggestionRow("g", "Běh", at(4, 18), 45))

        assertEquals(Destination.AGENDA.name, fill?.getStringExtra(EXTRA_OPEN_TAB))
    }

    @Test fun aDayHeaderIsNotClickable() {
        assertNull(agendaRowFillIn(AgendaDayRow(LocalDate.of(2026, 12, 4), tomorrow = true)))
    }

    @Test fun everyRowTypeDrawsInDarkAsWellAsLight() {
        val dark = WidgetPalette.of(dark = true)

        assertTrue(textOf(inflate(eventRow(), dark), R.id.agenda_event_title).isNotEmpty())
        assertTrue(textOf(inflate(AgendaSuggestionRow("g", "Běh", at(4, 18), 45), dark), R.id.agenda_suggestion_goal).isNotEmpty())
        assertTrue(textOf(inflate(AgendaDayRow(LocalDate.of(2026, 12, 4), true), dark), R.id.agenda_day_word).isNotEmpty())
    }

    /**
     * The factory reads the real clock, as it does on the home screen, so its events are dated
     * from today rather than from a day this test picked.
     */
    private fun soon(days: Long, hour: Int, minute: Int = 0) = LocalDateTime.of(
        LocalDate.now().plusDays(days),
        LocalTime.of(hour, minute),
    )

    @Test fun theFactoryStopsAtTheRowCap() {
        val many = (0 until 200).map { i -> instance("věc $i", soon((i % 7).toLong(), 8 + i % 10, i % 60)) }
        val factory = AgendaRowsFactory(context, 1) {
            WidgetData(many, choices, emptyList(), FreeWindow.Default, dark = false)
        }
        factory.onDataSetChanged()

        // The cap is a Binder limit, so what matters is that it holds and that it bit. A cut can
        // cost one trailing day header, and never more than that.
        assertTrue("the cap must hold", factory.getCount() <= AGENDA_MAX_ROWS)
        assertTrue("and it must have bitten", factory.getCount() >= AGENDA_MAX_ROWS - 1)
        assertEquals(AGENDA_VIEW_TYPES, factory.getViewTypeCount())
    }

    @Test fun theFactoryWithNothingToReadCountsNothing() {
        val factory = AgendaRowsFactory(context, 1) { null }
        factory.onDataSetChanged()

        assertEquals(0, factory.getCount())
    }

    @Test fun theFactoryHandsOutARowForEveryPositionItCountsTo() {
        val factory = AgendaRowsFactory(context, 1) {
            WidgetData(
                listOf(instance("zítra", soon(1, 10)), instance("pozítří", soon(2, 11))),
                choices,
                emptyList(),
                FreeWindow.Default,
                dark = false,
            )
        }
        factory.onDataSetChanged()

        assertTrue("the factory found nothing to hand out", factory.getCount() > 0)
        for (i in 0 until factory.getCount()) assertNotNull(factory.getViewAt(i))
    }
}
