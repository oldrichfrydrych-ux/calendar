package cz.olda.doday.ui.permission

import android.Manifest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Do-day needs two permissions, not one.
 *
 * `WRITE_CALENDAR` has been in the manifest since Phase 0 and was never asked for: the app only
 * read, so nobody noticed. Since Android 8 a granted permission does not imply the others in its
 * group, so the first save of Phase 3 would have thrown `SecurityException` — the kind of fault
 * that waits until the feature is finished to appear.
 */
class CalendarAccessTest {

    @Test fun bothReadingAndWritingAreAskedFor() {
        assertEquals(2, CALENDAR_PERMISSIONS.size)
        assertTrue(Manifest.permission.READ_CALENDAR in CALENDAR_PERMISSIONS)
        assertTrue(Manifest.permission.WRITE_CALENDAR in CALENDAR_PERMISSIONS)
    }

    /**
     * The upgrade from Phase 2 must not look like a loss of access.
     *
     * Olda's phone already grants reading. Asking for writing there is silent, because the two
     * are one group — so the app asks straight away and he never sees the gate. A fresh install
     * holds neither, and that one still gets the screen that explains why first, as Phase 1
     * decided.
     */
    @Test fun anUpgradeAsksWithoutShowingTheGate() {
        assertTrue(shouldAskSilently { it == Manifest.permission.READ_CALENDAR })
        assertFalse(shouldAskSilently { false }, "a fresh install should see the screen first")
        assertFalse(shouldAskSilently { true }, "there was nothing left to ask for")
    }

    @Test fun accessMeansBothOfThem() {
        assertTrue(calendarAccessGranted { true })
        assertFalse(calendarAccessGranted { false })
        assertFalse(
            calendarAccessGranted { it == Manifest.permission.READ_CALENDAR },
            "reading alone counted as access, so the first save would have thrown",
        )
        assertFalse(calendarAccessGranted { it == Manifest.permission.WRITE_CALENDAR })
    }
}
