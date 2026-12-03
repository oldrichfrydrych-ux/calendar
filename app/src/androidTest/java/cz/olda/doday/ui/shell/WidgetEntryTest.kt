package cz.olda.doday.ui.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the shell does when a widget asks for the editor or for a tab.
 *
 * Driven through `DoDayApp` rather than a real `MainActivity` launch, for the reason
 * `ReminderDeepLinkTest` already records: the test build is a package of its own with no
 * calendar access on Olda's phone, so a real launch only ever reaches the permission screen.
 * The one line this leaves uncovered is the activity reading its own intent, which is the same
 * line the reminder path leaves uncovered, and which the phone check at the end of the task
 * covers.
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

    @Test fun theTabExtraOpensThatTab() {
        shell(openTab = Destination.INBOX)

        rule.onNodeWithTag("inbox-new-goal").assertIsDisplayed()
    }

    /**
     * Asked once, not on every recomposition: the shell says it has done it, and the activity
     * clears the flag — otherwise coming back from the editor would reopen it, and so would a
     * rotation, exactly as the reminder path guards against.
     */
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
