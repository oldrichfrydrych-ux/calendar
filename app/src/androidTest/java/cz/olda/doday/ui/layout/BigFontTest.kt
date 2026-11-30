package cz.olda.doday.ui.layout

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.ui.agenda.EventRow
import cz.olda.doday.ui.motion.EventSurface
import cz.olda.doday.ui.inbox.GoalRow
import cz.olda.doday.ui.week.DayBand
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.shell.FloatingBar
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The rest of the app with the phone's text size turned all the way up.
 *
 * Two shapes, and the app is made of them. A **list row** must grow: Agenda's rows, the Inbox's,
 * Týden's bands are as tall as what they hold, and at twice the text size what they hold is twice
 * as tall. The **floating bar** must not: it is a pill over the top of a screen, and a bar that
 * doubled would be a bar covering the evening — so above a font scale of 1.5 it drops its words
 * instead, which it has done since Phase 0 (`barShowsLabels`, covered in `BarGeometryTest`).
 *
 * What this cannot test is an ellipsis: Compose keeps the whole string in the semantics of a
 * truncated Text, so a cut word reads back identical to a whole one. What it can test is whether
 * a row made room for its words, and whether the chrome stayed the size it has to be.
 *
 * Every one of these passed the first time it was run, which is the finding: Agenda's rows, the
 * Inbox's goal rows and Týden's bands were already as tall as what they hold, and the bar already
 * drops its words rather than cutting them. Nothing was repaired here; these are here so the next
 * change to either shape has to keep it that way. The editor sheet is the one surface still
 * unaudited — it scrolls and its rows are the same growing shape, so the risk is the lowest of
 * the five, and rendering it needs a writer, a calendar list and a draft.
 */
@RunWith(AndroidJUnit4::class)
class BigFontTest {

    @get:Rule
    val rule = createComposeRule()

    private val day: LocalDate = LocalDate.of(2026, 12, 1)

    /** Long enough to need two lines at twice the size, and Czech, as his days are. */
    private val title = "Schůzka s pojišťovnou kvůli pojistné smlouvě"

    private val event = EventInstance(
        eventId = 1,
        calendarId = 2,
        title = title,
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, LocalTime.of(9, 0)),
        end = LocalDateTime.of(day, LocalTime.of(10, 30)),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, LocalTime.of(9, 0))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun atDoubleTheFont(content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            DoDayTheme {
                val real = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(real.density, 2f),
                    content = content,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test fun anEventRowGrowsToFitItsTitle() {
        atDoubleTheFont {
            EventRow(
                instance = event,
                color = CalendarColor.WORK,
                day = day,
                onClick = {},
                surface = EventSurface.AGENDA,
                modifier = Modifier.testTag("row").width(360.dp),
            )
        }

        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val words = rule.onNodeWithText(title, substring = true).getUnclippedBoundsInRoot()
        assertTrue(
            "the row is " + (row.bottom - row.top) + " and its title " + (words.bottom - words.top),
            words.bottom <= row.bottom + 1.dp && words.top >= row.top - 1.dp,
        )
    }

    /** The Inbox's goal rows, which hold three lines and a chip. */
    @Test fun aGoalRowGrowsToFitItsWords() {
        atDoubleTheFont {
            GoalRow(
                goal = Goal("g1", "Gym a plavání v Lužinách", 90, 2, GoalPeriod.WEEK),
                done = emptyList(),
                slot = LocalDateTime.of(day, LocalTime.of(18, 0)),
                expanded = false,
                onExpand = {},
                onAccept = {},
                onEdit = {},
                onDelete = {},
                modifier = Modifier.testTag("row").width(360.dp),
            )
        }

        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val words = rule.onNodeWithText("Gym a plavání", substring = true).getUnclippedBoundsInRoot()
        assertTrue(
            "the row is " + (row.bottom - row.top) + " and its title " + (words.bottom - words.top),
            words.bottom <= row.bottom + 1.dp,
        )
    }

    /**
     * Týden's bands, which have a fixed height in dp and text inside it.
     *
     * They have taken `scaledWidth` since Phase 2, so this is a guard rather than a repair: seven
     * stacked bands is the one screen where a row that did not grow would cut the date off.
     */
    @Test fun aWeekBandGrowsWithTheFont() {
        var scale by mutableStateOf(1f)
        rule.setContent {
            DoDayTheme {
                val real = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(real.density, scale)) {
                    DayBand(
                        day = day,
                        blocks = emptyList(),
                        marks = emptyList(),
                        colorOf = { CalendarColor.WORK },
                        onOpenDay = {},
                        modifier = Modifier.testTag("band").width(360.dp),
                    )
                }
            }
        }
        rule.waitForIdle()
        val normal = rule.onNodeWithTag("band").getUnclippedBoundsInRoot().let { it.bottom - it.top }

        scale = 2f
        rule.waitForIdle()

        val big = rule.onNodeWithTag("band").getUnclippedBoundsInRoot().let { it.bottom - it.top }
        assertTrue("the band was $normal and is $big", big > normal)
    }

    /**
     * The bar keeps its height, whatever his text size.
     *
     * Sixty-four dp of pill with a 48 dp touch target inside it, by design since Phase 0. At
     * twice the text size the selected tab's word alone is 34 dp, which with the icon beside it
     * is a bar that would grow over the day it floats above — so the words cap instead.
     */
    @Test fun theBarKeepsItsHeight() {
        atDoubleTheFont {
            FloatingBar(
                selected = Destination.AGENDA,
                onSelect = {},
                onAdd = {},
                addEnabled = true,
            )
        }

        val tab = rule.onNodeWithTag("tab-AGENDA").getUnclippedBoundsInRoot()
        assertTrue(
            "the bar's tab is " + (tab.bottom - tab.top) + " tall",
            (tab.bottom - tab.top - 48.dp).value.let { it > -1f && it < 1f },
        )
    }
}
