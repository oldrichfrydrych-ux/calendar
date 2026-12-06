package cz.olda.doday.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The gutter: an icon in a soft circle at the start of a row, or the room one would take.
 *
 * The editor is the one screen that was built from Material's defaults rather than from a
 * mockup, and the icon-in-a-circle is the shape the rest of Do-day already uses. `Picked` is
 * shared with the Settings sheet, which passes no icon and must not move.
 */
@RunWith(AndroidJUnit4::class)
class FieldIconTest {

    @get:Rule
    val rule = createComposeRule()

    @Test fun aRowWithAnIconIndentsItsLabelAndOneWithoutDoesNot() {
        rule.setContent {
            DoDayTheme {
                Column {
                    Picked(
                        label = "S ikonou", value = "a", tag = "with",
                        open = false, onOpen = {},
                        leading = { FieldIcon(Icons.Rounded.CalendarMonth) },
                    ) {}
                    Picked(
                        label = "Bez ikony", value = "b", tag = "without",
                        open = false, onOpen = {},
                    ) {}
                }
            }
        }

        val with = rule.onNodeWithText("S ikonou", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val without = rule.onNodeWithText("Bez ikony", useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("the gutter indents the label", with.left > without.left)
    }

    /** The Do row has nothing of its own to say, and still has to line up with Od above it. */
    @Test fun anEmptyGutterTakesTheSameWidthAsAFullOne() {
        rule.setContent {
            DoDayTheme {
                Column {
                    Picked(
                        label = "Plná", value = "a", tag = "full", open = false, onOpen = {},
                        leading = { FieldIcon(Icons.Rounded.Schedule) },
                    ) {}
                    Picked(
                        label = "Prázdná", value = "b", tag = "empty", open = false, onOpen = {},
                        leading = { FieldIcon(null) },
                    ) {}
                }
            }
        }

        val full = rule.onNodeWithText("Plná", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val empty = rule.onNodeWithText("Prázdná", useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertEquals(full.left, empty.left)
    }

    /**
     * The value is the right-hand end of the row, and has to look like it.
     *
     * Letting it shrink to its own width is what stopped a long calendar name from eating the
     * label — and it also let a short value float in the middle of the row, which is the one
     * thing Olda asked for when he said he wanted to find things in this sheet faster.
     */
    @Test fun theValueEndsAtTheRowsRightEdge() {
        rule.setContent {
            DoDayTheme {
                Box(modifier = Modifier.width(300.dp)) {
                    Picked(
                        label = "Kalendář", value = "Práce", tag = "picked",
                        open = false, onOpen = {},
                        leading = { FieldIcon(Icons.Rounded.CalendarMonth) },
                    ) {}
                }
            }
        }

        val row = rule.onNodeWithTag("picked").getUnclippedBoundsInRoot()
        val value = rule.onNodeWithText("Práce", useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue(
            "the value ends at ${value.right}, the row at ${row.right}",
            (row.right - value.right).value < 0.5f,
        )
    }

    @Test fun aRowWithAnIconStillOpensItsList() {
        var opened = 0
        rule.setContent {
            DoDayTheme {
                Picked(
                    label = "Kalendář", value = "Práce", tag = "picked",
                    open = false, onOpen = { opened++ },
                    leading = { FieldIcon(Icons.Rounded.CalendarMonth) },
                ) {}
            }
        }

        rule.onNodeWithTag("picked").performClick()

        assertEquals(1, opened)
    }
}
