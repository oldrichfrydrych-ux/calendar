package cz.olda.doday.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.motion.DoDayMotionScheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The springs the components we did not write move on.
 *
 * Do-day's own motion is Quick, Move and Playful, and every animation in the app names one of
 * them. The Switch in Nastavení, the radio buttons, the time picker and the ripple are not
 * ours: they read `MaterialTheme.motionScheme`, which defaults to Material's standard scheme.
 * [DoDayMotionScheme] builds the six springs Material asks for out of Move and Quick, so those
 * borrowed parts move in the same hand as everything around them.
 *
 * Checked rather than trusted because it is one argument in one call, a hundred lines from
 * anything that moves, and nothing else in the app would notice if it went missing.
 */
@RunWith(AndroidJUnit4::class)
class MotionSchemeTest {

    @get:Rule
    val rule = createComposeRule()

    @Test fun theComponentsMoveOnDoDaysOwnSprings() {
        lateinit var scheme: androidx.compose.material3.MotionScheme
        rule.setContent {
            DoDayTheme {
                scheme = MaterialTheme.motionScheme
            }
        }

        assertEquals(DoDayMotionScheme, scheme)
    }
}
