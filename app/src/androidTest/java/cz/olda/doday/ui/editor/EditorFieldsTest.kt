package cz.olda.doday.ui.editor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.layout.ThumbWide
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The editor's own pieces: the big name, the two rows you type into, and the switch.
 *
 * They live apart from the sheet because the sheet was 485 lines before any of this, and because
 * a field that can be shown on its own can be tested on its own.
 */
@RunWith(AndroidJUnit4::class)
class EditorFieldsTest {

    @get:Rule
    val rule = createComposeRule()

    @Test fun typingIntoAnInlineFieldReportsIt() {
        val typed = mutableStateOf("")
        rule.setContent {
            DoDayTheme {
                InlineField(
                    icon = Icons.Rounded.Place,
                    value = typed.value,
                    onValueChange = { typed.value = it },
                    placeholder = "Místo",
                    tag = "field",
                )
            }
        }

        rule.onNodeWithTag("field").performTextInput("Brno")

        assertEquals("Brno", typed.value)
    }

    @Test fun anEmptyInlineFieldShowsItsPlaceholder() {
        rule.setContent {
            DoDayTheme {
                InlineField(
                    icon = Icons.Rounded.Place,
                    value = "",
                    onValueChange = {},
                    placeholder = "Místo",
                    tag = "field",
                )
            }
        }

        rule.onNodeWithText("Místo").assertIsDisplayed()
    }

    /** A field with something in it has no business also showing the hint. */
    @Test fun aFilledInlineFieldDoesNotShowItsPlaceholder() {
        rule.setContent {
            DoDayTheme {
                InlineField(
                    icon = Icons.Rounded.Place,
                    value = "Brno",
                    onValueChange = {},
                    placeholder = "Místo",
                    tag = "field",
                )
            }
        }

        rule.onNodeWithText("Místo").assertDoesNotExist()
    }

    /**
     * A borderless field is still a thing you have to hit with a thumb.
     *
     * Material's outlined box these rows replaced was 56 dp tall on its own. A bare
     * `BasicTextField` is as tall as one line of text — about 21 dp — and `docs/design.md` →
     * Reach asks 48 of every control.
     */
    @Test fun anInlineFieldIsAThumbTall() {
        rule.setContent {
            DoDayTheme {
                InlineField(
                    icon = Icons.Rounded.Place,
                    value = "",
                    onValueChange = {},
                    placeholder = "Místo",
                    tag = "field",
                )
            }
        }

        val field = rule.onNodeWithTag("field", useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue(
            "the field is ${field.bottom - field.top} tall",
            (field.bottom - field.top) >= ThumbWide - 0.5.dp,
        )
    }

    /**
     * A filled field still has to say what it is for.
     *
     * The placeholder is the only label these rows have, and it disappears the moment there is
     * text in the field — so with "Brno" typed in, TalkBack had a word and no idea what the word
     * answered. The outlined box it replaced kept its label floating above for exactly this.
     */
    @Test fun aFilledInlineFieldStillSaysWhatItIsFor() {
        rule.setContent {
            DoDayTheme {
                InlineField(
                    icon = Icons.Rounded.Place,
                    value = "Brno",
                    onValueChange = {},
                    placeholder = "Místo",
                    tag = "field",
                )
            }
        }

        rule.onNodeWithTag("field", useUnmergedTree = true)
            .assert(hasContentDescription("Místo"))
    }

    /** The same for the name, which lost its label to the rule under it. */
    @Test fun theTitleFieldSaysWhatItIsFor() {
        rule.setContent {
            DoDayTheme {
                TitleField(
                    value = "Porada",
                    onValueChange = {},
                    modifier = Modifier.testTag("editor-title"),
                )
            }
        }

        rule.onNodeWithTag("editor-title", useUnmergedTree = true)
            .assert(hasContentDescription("Název"))
    }

    @Test fun theSwitchRowReportsBothWays() {
        val on = mutableStateOf(false)
        rule.setContent {
            DoDayTheme {
                SwitchRow(
                    icon = Icons.Rounded.WbSunny,
                    label = "Celý den",
                    checked = on.value,
                    onCheckedChange = { on.value = it },
                    tag = "allday",
                )
            }
        }

        rule.onNodeWithTag("allday").performClick()

        assertTrue(on.value)
    }

    @Test fun theTitleFieldShowsItsPlaceholderAndTakesText() {
        val title = mutableStateOf("")
        rule.setContent {
            DoDayTheme {
                TitleField(
                    value = title.value,
                    onValueChange = { title.value = it },
                    modifier = Modifier.testTag("editor-title"),
                )
            }
        }

        rule.onNodeWithText("Název").assertIsDisplayed()
        rule.onNodeWithTag("editor-title").performTextInput("Porada")

        assertEquals("Porada", title.value)
    }
}
