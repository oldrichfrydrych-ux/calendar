package cz.olda.doday.ui.theme

import cz.olda.doday.data.DarkMode
import org.junit.Test
import kotlin.test.assertEquals

/**
 * Light, dark, or whatever the phone says.
 *
 * `DarkMode` has been stored since Phase 0 and read by nothing: the theme followed
 * `isSystemInDarkTheme()` and only that. One pure function decides it now, so the rule can be
 * stated without a phone in either state.
 */
class DarkModeTest {

    @Test fun systemFollowsThePhone() {
        assertEquals(true, darkTheme(DarkMode.SYSTEM, systemDark = true))
        assertEquals(false, darkTheme(DarkMode.SYSTEM, systemDark = false))
    }

    @Test fun lightStaysLightInADarkPhone() {
        assertEquals(false, darkTheme(DarkMode.LIGHT, systemDark = true))
    }

    @Test fun darkStaysDarkInALightOne() {
        assertEquals(true, darkTheme(DarkMode.DARK, systemDark = false))
    }
}
