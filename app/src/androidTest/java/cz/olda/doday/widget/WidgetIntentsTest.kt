package cz.olda.doday.widget

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.shell.Destination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What a widget can ask the app to do, read back off the intent.
 *
 * A device test rather than a unit test only because `Intent` is Android's; nothing is launched
 * and no activity is involved, so it costs a fraction of a second.
 *
 * The case that matters is the last one: a tab name this version does not know must come back
 * null, not throw. A widget that can crash the app it opens is worse than a widget that does
 * nothing.
 */
@RunWith(AndroidJUnit4::class)
class WidgetIntentsTest {

    @Test fun anIntentWithNothingOnItAsksForNothing() {
        val bare = Intent()

        assertFalse(bare.opensEditor())
        assertNull(bare.opensTab())
    }

    @Test fun theEditorExtraIsRead() {
        assertTrue(Intent().putExtra(EXTRA_OPEN_EDITOR, true).opensEditor())
    }

    @Test fun theTabExtraIsReadBackAsItsDestination() {
        val intent = Intent().putExtra(EXTRA_OPEN_TAB, Destination.INBOX.name)

        assertEquals(Destination.INBOX, intent.opensTab())
    }

    @Test fun everyDestinationSurvivesTheTrip() {
        for (d in Destination.entries) {
            assertEquals(d, Intent().putExtra(EXTRA_OPEN_TAB, d.name).opensTab())
        }
    }

    /** A name from a later version, or a typo: null, and the shell falls back to home. */
    @Test fun aTabNameNobodyKnowsIsNullRatherThanAThrow() {
        assertNull(Intent().putExtra(EXTRA_OPEN_TAB, "KALENDAR_2").opensTab())
    }
}
