package cz.olda.doday.ui.layout

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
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
import cz.olda.doday.ui.agenda.EventRow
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
 * the editor's are as tall as what they hold, and at twice the text size what they hold is twice
 * as tall. The **floating bar** must not: it is a pill over the top of a screen, and a bar that
 * doubled would be a bar covering the evening. So its words are held to the house cap instead,
 * the same one Plán's hours take.
 *
 * What this cannot test is an ellipsis: Compose keeps the whole string in the semantics of a
 * truncated Text, so a cut word reads back identical to a whole one. What it can test is whether
 * a row made room for its words, and whether the chrome stayed the size it has to be.
 *
 * Both of them passed the first time they were run, which is the finding: Agenda's rows were
 * already as tall as what they hold, and the bar already drops its words above 1.5 (`barShowsLabels`,
 * covered in `BarGeometryTest`) rather than cutting them. Nothing was repaired here. These are
 * here so that the next change to either shape has to keep it that way.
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
