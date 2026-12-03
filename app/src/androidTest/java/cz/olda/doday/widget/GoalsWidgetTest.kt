package cz.olda.doday.widget

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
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
import java.time.LocalTime
import java.time.ZoneId

/**
 * Cíle, read off the views a launcher would inflate.
 *
 * The counts are decided in `goalsContent` and checked there without a phone. What is left for
 * a device is the Czech wording, the drawn rings and their descriptions, and where a tap lands.
 */
@RunWith(AndroidJUnit4::class)
class GoalsWidgetTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today: LocalDate = LocalDate.of(2026, 12, 3)
    private val choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK)))

    private var ids = 0L

    private fun event(title: String): EventInstance {
        val start = LocalDateTime.of(today, LocalTime.of(18, 0))
        return EventInstance(
            eventId = ++ids,
            calendarId = 2,
            title = title,
            location = null,
            description = null,
            allDay = false,
            start = start,
            end = start.plusHours(1),
            color = 0,
            recurring = false,
            beginMillis = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
    }

    private fun goal(title: String, times: Int, period: GoalPeriod = GoalPeriod.WEEK) =
        Goal(id = title, title = title, lengthMinutes = 60, timesPerPeriod = times, period = period)

    private fun content(goals: List<Goal>, events: List<EventInstance> = emptyList(), rows: Int = 3) =
        goalsContent(WidgetData(events, choices, goals, FreeWindow.Default, dark = false), today, rows)

    private fun inflate(content: GoalsContent?, noAccess: Boolean = true): View =
        goalsViews(context, 9, content, today, dark = false, noAccess = noAccess)
            .apply(context, FrameLayout(context))

    private fun allTextViews(view: View): List<TextView> = when (view) {
        is TextView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { allTextViews(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun text(view: View, id: Int) = view.findViewById<TextView>(id).text.toString()

    @Test fun itListsTheGoalsWithTheirProgress() {
        val view = inflate(content(listOf(goal("Běh", 2), goal("Kino", 3, GoalPeriod.MONTH)), listOf(event("Běh"))))

        assertEquals(context.getString(R.string.widget_goals_title), text(view, R.id.goals_title))
        assertEquals(context.getString(R.string.widget_goals_week, 49), text(view, R.id.goals_period))
        assertEquals("Kino", text(view, R.id.goals_name_0))
        assertEquals("Běh", text(view, R.id.goals_name_1))
        assertEquals(
            context.getString(R.string.inbox_goal_count_few, 1, 2, context.getString(R.string.inbox_this_week)),
            text(view, R.id.goals_count_1),
        )
        assertEquals(View.GONE, view.findViewById<View>(R.id.goals_row_2).visibility)
    }

    /** Every row monthly, and the header names the month rather than the week. */
    @Test fun aMonthlyCardNamesTheMonth() {
        val view = inflate(content(listOf(goal("Kino", 1, GoalPeriod.MONTH))))

        assertEquals("prosinec", text(view, R.id.goals_period))
    }

    @Test fun itSaysSoWhenThereAreNoGoals() {
        val view = inflate(content(emptyList()))

        assertEquals(context.getString(R.string.widget_goals_empty), text(view, R.id.goals_empty))
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.goals_empty).visibility)
        assertEquals(View.GONE, view.findViewById<View>(R.id.goals_row_0).visibility)
    }

    @Test fun aRingIsDescribedForTalkBack() {
        val view = inflate(content(listOf(goal("Běh", 2)), listOf(event("Běh"))))
        val ring = view.findViewById<ImageView>(R.id.goals_ring_0)

        assertNotNull("the ring was not drawn", ring.drawable)
        assertEquals(
            context.getString(R.string.widget_goals_ring, "Běh", 1, 2),
            ring.contentDescription.toString(),
        )
    }

    @Test fun itOpensTheInboxTab() {
        assertTrue(
            "the card was not tappable",
            inflate(content(listOf(goal("Běh", 2)))).findViewById<View>(R.id.goals_card).hasOnClickListeners(),
        )
        assertEquals(Destination.INBOX.name, inboxIntent(context).getStringExtra(EXTRA_OPEN_TAB))
    }

    @Test fun withoutCalendarAccessItAsksForIt() {
        val view = inflate(null)

        assertEquals(context.getString(R.string.widget_no_access), text(view, R.id.goals_empty))
        assertEquals(View.GONE, view.findViewById<View>(R.id.goals_row_0).visibility)
    }
    /** Access granted, but the read failed: that is not his permission's fault. */
    @Test fun whenTheReadFailedItDoesNotBlameThePermission() {
        val view = inflate(null, noAccess = false)

        assertEquals(context.getString(R.string.widget_not_read), text(view, R.id.goals_empty))
    }

    /** More rows than the card has slots must not throw: a widget that throws vanishes. */
    @Test fun moreGoalsThanSlotsDoesNotThrow() {
        val many = content((1..8).map { goal("Cil $it", it) }, rows = 8)

        assertEquals(View.VISIBLE, inflate(many).findViewById<View>(R.id.goals_row_4).visibility)
    }

    /** The launcher's cell does the clipping, not the layout: every string must survive it. */
    @Test fun everyWordOnTheCardCanBeTruncated() {
        allTextViews(inflate(content(listOf(goal("Beh", 2))))).forEach {
            val id = context.resources.getResourceEntryName(it.id)
            assertTrue("$id has no maxLines", it.maxLines in 1..4)
            assertNotNull("$id cannot be truncated", it.ellipsize)
        }
    }

}
