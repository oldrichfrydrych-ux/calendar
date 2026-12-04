package cz.olda.doday.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the shell does when a widget asks for the editor or for a tab.
 *
 * Driven through `DoDayApp` rather than a real `MainActivity` launch, for the reason
 * `ReminderDeepLinkTest` already records: the test build is its own package with no calendar
 * access on Olda's phone, so a real launch only ever reaches the permission screen.
 */
@RunWith(AndroidJUnit4::class)
class WidgetEntryTest {

    @get:Rule
    val rule = createComposeRule()

    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    private fun shell(
        openEditor: Boolean = false,
        openTab: Destination? = null,
        onEditorOpened: () -> Unit = {},
        onTabOpened: () -> Unit = {},
    ) {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = emptyStore,
                    choices = CalendarChoices.none,
                    openEditor = openEditor,
                    openTab = openTab,
                    onEditorOpened = onEditorOpened,
                    onTabOpened = onTabOpened,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test fun theEditorExtraOpensTheEditor() {
        shell(openEditor = true)

        rule.onNodeWithTag("editor-line").assertIsDisplayed()
    }

    @Test fun withoutItTheEditorStaysShut() {
        shell()

        rule.onNodeWithTag("editor-line").assertDoesNotExist()
    }

    /**
     * The widget's pill looks like a text field, so the keyboard has to be on the line already.
     * Without this, one tap becomes three: the widget, the line, then the first letter.
     */
    @Test fun theQuickAddLineIsWaitingForHim() {
        shell(openEditor = true)

        rule.onNodeWithTag("editor-line").assertIsFocused()
    }

    /**
     * The one that bites: the editor is already open and holding something.
     *
     * Every other way into the editor goes through `closeEditor`, which wipes what the sheet was
     * carrying — the event being edited, a captured Inbox line, where it grew from. Setting
     * `editorOpen = true` on a sheet that is already open changes nothing, so Olda would come
     * back to the old sheet and type his new event over the old one. With a captured line in it,
     * saving then deletes that line from the Inbox: the exact loss `closeEditor`'s own comment
     * records having happened once already.
     */
    @Test fun anAskFromAWidgetGivesABlankEditorEvenIfOneWasAlreadyOpen() {
        var ask by mutableStateOf(false)
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = emptyStore,
                    choices = CalendarChoices.none,
                    openEditor = ask,
                    onEditorOpened = { ask = false },
                )
            }
        }

        rule.onNodeWithTag("bottom-bar-add").performClick()
        rule.onNodeWithTag("editor-line").performTextInput("rozepsaná věta")
        rule.waitForIdle()
        // Two nodes, not one: what the quick-add line does not recognise becomes the title, so
        // the words show in both fields. The count is not the point — being there is.
        assertTrue(
            "nothing was typed",
            rule.onAllNodesWithText("rozepsaná věta").fetchSemanticsNodes().isNotEmpty(),
        )

        ask = true
        rule.waitForIdle()

        rule.onNodeWithTag("editor-line").assertIsDisplayed()
        rule.onAllNodesWithText("rozepsaná věta").assertCountEquals(0)
    }

    /**
     * Review Focus 3, and the behaviour the permission gate was added for: the ask is held, not
     * thrown away, so granting access opens what the widget asked for.
     */
    @Test fun nothingOpensWithoutCalendarPermissionUntilItIsGranted() {
        var granted by mutableStateOf(false)
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = granted, request = {}),
                    store = emptyStore,
                    choices = CalendarChoices.none,
                    openEditor = true,
                )
            }
        }

        rule.onNodeWithTag("editor-line").assertDoesNotExist()

        granted = true
        rule.waitForIdle()

        rule.onNodeWithTag("editor-line").assertIsDisplayed()
    }

    /**
     * The screen itself, not something on it.
     *
     * This asked for "+ Nový cíl" until Phase 6, which was a fair proxy while the Inbox was
     * Do-day's own. Now that it is the task app's, that row is gone whenever the two apps cannot
     * reach each other — including on this phone, where no task app is installed — and the test
     * would have been reporting on the Inbox's reach rather than on the extra that opened it.
     */
    @Test fun theTabExtraOpensThatTab() {
        shell(openTab = Destination.INBOX)

        rule.onNodeWithTag("screen-${Destination.INBOX.name}").assertIsDisplayed()
    }

    @Test fun theShellSaysWhenItHasOpenedTheEditor() {
        var opened = 0
        shell(openEditor = true, onEditorOpened = { opened++ })

        assertEquals(1, opened)
    }

    @Test fun theShellSaysWhenItHasOpenedTheTab() {
        var opened = 0
        shell(openTab = Destination.INBOX, onTabOpened = { opened++ })

        assertEquals(1, opened)
    }
}
