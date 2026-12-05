package cz.olda.doday.widget

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.MainActivity
import cz.olda.doday.R
import cz.olda.doday.notify.ReminderNotifications
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Agenda's card, read off the views a launcher would inflate.
 *
 * The rows themselves are `AgendaRowsTest`'s, and where they go is `AgendaContentTest`'s. What is
 * left here is the header, the two lines that stand in for a list nobody can draw, and the three
 * taps that must not land on each other.
 */
@RunWith(AndroidJUnit4::class)
class AgendaWidgetTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.of(2026, 12, 3)   // a Thursday

    private fun content(
        freeHours: Int = 8,
        rows: List<AgendaRow> = listOf(AgendaDayRow(today.plusDays(1), tomorrow = true)),
        emptyLabel: String = "$NOTHING_AHEAD:2026-12-09",
    ) = AgendaContent(date = today, freeHours = freeHours, rows = rows, emptyLabel = emptyLabel)

    private fun inflate(
        content: AgendaContent?,
        dark: Boolean = false,
        noAccess: Boolean = false,
    ): ViewGroup {
        val parent = FrameLayout(context)
        val views = agendaViews(context, appWidgetId = 1, content = content, dark = dark, noAccess = noAccess)
        parent.addView(views.apply(context, parent))
        return parent
    }

    private fun textOf(parent: ViewGroup, id: Int): String =
        parent.findViewById<TextView>(id).text.toString()

    @Test fun theHeaderNamesTheDayAndWhatIsFreeOfIt() {
        val parent = inflate(content(freeHours = 8))

        assertEquals(context.getString(R.string.widget_today_label), textOf(parent, R.id.agenda_title))
        assertEquals("čtvrtek 3. prosince · 8 h volna", textOf(parent, R.id.agenda_date))
    }

    @Test fun aDayWithNothingFreeSaysSoRatherThanZeroHours() {
        val parent = inflate(content(freeHours = 0))

        assertEquals("čtvrtek 3. prosince · nic volného", textOf(parent, R.id.agenda_date))
    }

    @Test fun withNothingAheadTheCardSaysSoNamingTheDay() {
        // 9 December 2026 is a Wednesday, and Czech wants the genitive after "do".
        val parent = inflate(content(rows = emptyList(), emptyLabel = "$NOTHING_AHEAD:2026-12-09"))

        assertEquals("Do středy nic", textOf(parent, R.id.agenda_empty))
    }

    @Test fun withoutCalendarAccessTheCardAsksForIt() {
        val parent = inflate(content = null, noAccess = true)

        assertEquals(context.getString(R.string.widget_no_access), textOf(parent, R.id.agenda_empty))
    }

    @Test fun withTheCalendarUnreadableItSaysThatInstead() {
        val parent = inflate(content = null, noAccess = false)

        assertEquals(context.getString(R.string.widget_not_read), textOf(parent, R.id.agenda_empty))
    }

    @Test fun theHeadersPlusIsLabelledForAThumb() {
        val parent = inflate(content())

        assertEquals(
            context.getString(R.string.widget_add_plus_label),
            parent.findViewById<android.view.View>(R.id.agenda_plus).contentDescription.toString(),
        )
    }

    @Test fun theCardsThreeTapsCannotCollide() {
        val codes = listOf(
            agendaRequestCode(1, AGENDA_SLOT_TEMPLATE),
            agendaRequestCode(1, AGENDA_SLOT_PLUS),
            agendaRequestCode(1, AGENDA_SLOT_HEADER),
        )

        assertEquals("the three must be three", 3, codes.toSet().size)
        for (kind in WidgetKind.entries) {
            assertTrue(
                "slot codes must not land on another widget's",
                widgetRequestCode(kind, 1) !in codes,
            )
        }
    }

    /**
     * A tapped row opens that row's thing, and asks for nothing else.
     *
     * The gap this closes: a `PendingIntent`'s contents cannot be read back, so the first cut of
     * these tests checked no intent at all — and the template was the Agenda tab's intent. The
     * launcher merges a row's extras *into* the template, never over it, so every event row
     * arrived at the shell carrying its event and a demand for the Agenda tab; the detail opened
     * and the tab switch behind it popped the detail off again. The intent is testable even
     * where the PendingIntent is not.
     */
    @Test fun aRowsTapOpensTheAppWithoutAskingForATab() {
        val template = agendaRowTemplateIntent(context)

        assertEquals(
            "the template must name the app itself",
            MainActivity::class.java.name,
            template.component?.className,
        )
        assertNull(
            "a template that asks for a tab pops the event detail off again",
            template.getStringExtra(EXTRA_OPEN_TAB),
        )
        // The row knows what it wants: an event carries its event, a ghost carries the tab.
        val event = agendaRowFillIn(
            AgendaEventRow(
                title = "porada",
                start = today.atTime(9, 0),
                end = today.atTime(10, 0),
                allDay = false,
                startsBefore = false,
                endsAfter = false,
                place = null,
                calendar = "WORK",
                eventId = 7,
                beginMillis = 1,
            ),
        )
        assertNull("a row's fill-in must not ask for a tab either", event?.getStringExtra(EXTRA_OPEN_TAB))
        assertEquals(7L, event?.getLongExtra(ReminderNotifications.EXTRA_EVENT_ID, -1L))
    }

    @Test fun aCardWithNoRowsStillDrawsRatherThanThrowing() {
        val parent = inflate(content(rows = emptyList(), emptyLabel = "$NOTHING_AHEAD:2026-12-09"))

        assertNotNull(parent.findViewById<android.view.View>(R.id.agenda_list))
    }
}
