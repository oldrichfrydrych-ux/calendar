package cz.olda.doday.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proof that the four candidate faces are four faces.
 *
 * A bundled font that fails to load does not announce itself: Compose falls back to the
 * platform's sans and the screen still looks like a screen, so a trial of four fonts could
 * quietly be a trial of one. The only honest check is to draw the same word in each and see that
 * it comes out a different width — a fallback would make them identical.
 *
 * It also pins the wiring, which is the part that could rot: the styles screens use reach the
 * face through a composition local, so a face handed to [DoDayTheme] has to come out the other
 * end of a hundred `DoDayType.body` reads.
 */
@RunWith(AndroidJUnit4::class)
class FontTrialTest {

    @get:Rule
    val rule = createComposeRule()

    /** Czech, with the diacritics that a font missing Latin Extended would have to fake. */
    private val word = "Schůzka s pojišťovnou"

    private var face by mutableStateOf(FontChoice.NUNITO)

    private fun drawIt() {
        rule.setContent {
            DoDayTheme(darkTheme = false, face = face) {
                Column {
                    Text(
                        text = word,
                        style = DoDayType.title,
                        softWrap = false,
                        modifier = Modifier.testTag("title"),
                    )
                    Text(
                        text = word,
                        style = DoDayType.small,
                        softWrap = false,
                        modifier = Modifier.testTag("small"),
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun widthOf(tag: String): Dp =
        rule.onNodeWithTag(tag).getUnclippedBoundsInRoot().let { it.right - it.left }

    private fun widthsBy(tag: String): Map<FontChoice, Dp> =
        FontChoice.entries.associateWith { chosen ->
            face = chosen
            rule.waitForIdle()
            widthOf(tag)
        }

    /**
     * The headline check: four faces, four widths.
     *
     * Equal widths would mean at least two of them are the same font — which, since nothing
     * here names a fallback, means a file that did not load.
     */
    @Test fun eachFaceDrawsTheWordItsOwnWidth() {
        drawIt()

        val widths = widthsBy("title")

        assertEquals("two faces drew it identically: $widths", 4, widths.values.distinct().size)
    }

    /** The same at 13sp, where a font that only loaded at one weight would give itself away. */
    @Test fun theMetaLineChangesWithTheFaceToo() {
        drawIt()

        val widths = widthsBy("small")

        assertEquals("two faces drew it identically: $widths", 4, widths.values.distinct().size)
    }

    /**
     * Switching back is not a one-way trip.
     *
     * A set cached per face could be handed out once and then stick; this walks away and comes
     * home.
     */
    @Test fun goingBackToNunitoGivesNunitoBack() {
        drawIt()
        val first = widthOf("title")

        face = FontChoice.INTER
        rule.waitForIdle()
        val away = widthOf("title")

        face = FontChoice.NUNITO
        rule.waitForIdle()

        assertNotEquals(first, away)
        assertEquals(first, widthOf("title"))
    }
}
