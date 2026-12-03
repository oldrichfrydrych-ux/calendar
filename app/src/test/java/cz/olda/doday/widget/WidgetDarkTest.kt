package cz.olda.doday.widget

import cz.olda.doday.data.DarkMode
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which half a widget draws when its settings cannot be read.
 *
 * The stored value is the answer whenever there is one; this is only about the moment there is
 * not — a locked or damaged preferences file. The app falls back to the phone's own night mode
 * (`MainActivity` reads `DarkMode.SYSTEM` when the store gives nothing), so a widget that fell
 * back to light instead would be white on a dark phone beside a dark app.
 */
class WidgetDarkTest {

    @Test fun hisOwnSettingWinsWhenThereIsOne() {
        assertEquals(true, fallbackDark(DarkMode.DARK, systemDark = false))
        assertEquals(false, fallbackDark(DarkMode.LIGHT, systemDark = true))
    }

    @Test fun systemMeansThePhone() {
        assertEquals(true, fallbackDark(DarkMode.SYSTEM, systemDark = true))
        assertEquals(false, fallbackDark(DarkMode.SYSTEM, systemDark = false))
    }

    /** Nothing stored, or nothing readable: follow the phone, as the app does. */
    @Test fun withNothingToReadItFollowsThePhone() {
        assertEquals(true, fallbackDark(null, systemDark = true))
        assertEquals(false, fallbackDark(null, systemDark = false))
    }
}
