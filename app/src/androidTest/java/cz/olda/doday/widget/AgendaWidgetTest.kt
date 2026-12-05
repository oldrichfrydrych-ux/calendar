package cz.olda.doday.widget

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        emptyLabel: String? = null,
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

    @Test fun aCardWithNoRowsStillDrawsRatherThanThrowing() {
        val parent = inflate(content(rows = emptyList(), emptyLabel = "$NOTHING_AHEAD:2026-12-09"))

        assertNotNull(parent.findViewById<android.view.View>(R.id.agenda_list))
    }
}
