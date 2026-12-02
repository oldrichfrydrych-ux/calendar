package cz.olda.doday.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The faces Do-day can be set in, and the one thing that cannot simply be copied between them:
 * how heavy they are.
 *
 * The Option 2 look asks for three weights — 700 for the quiet lines, 800 for the content, 900
 * for the titles — and those numbers were chosen while looking at Nunito, which is rounded and
 * needs the weight to hold its shape. The same numbers in a grotesk are a shout. So a face is
 * not just a file: it carries what *it* uses where the scale asks for 700, 800 and 900, and
 * these tests pin that the grotesks come in lighter while still climbing.
 */
class FontChoiceTest {

    private val designWeights = listOf(700, 800, 900)

    @Test fun nunitoUsesTheWeightsTheLookWasDrawnWith() {
        for (weight in designWeights) {
            assertEquals(weight, FontChoice.NUNITO.weightFor(weight))
        }
    }

    /** Manrope is the task app's typeface, and the task app uses exactly these three. */
    @Test fun manropeIsTheGroteskScale() {
        assertEquals(500, FontChoice.MANROPE.weightFor(700))
        assertEquals(600, FontChoice.MANROPE.weightFor(800))
        assertEquals(700, FontChoice.MANROPE.weightFor(900))
    }

    /**
     * The trial is down to two, and Manrope is first because it is what the app now ships in.
     *
     * Inter, IBM Plex Sans and Noto Sans were answers to "which grotesk"; the answer turned out
     * to be "the one the task app already wears". Pinned so the three do not quietly come back.
     */
    @Test fun theTrialIsDownToTwo() {
        assertEquals(listOf(FontChoice.MANROPE, FontChoice.NUNITO), FontChoice.entries.toList())
    }

    /** Anything that is not Nunito is a grotesk here, and a grotesk at 900 is a shout. */
    @Test fun aGroteskComesInLighterThanNunito() {
        for (face in FontChoice.entries - FontChoice.NUNITO) {
            for (weight in designWeights) {
                assertTrue(
                    "$face uses ${face.weightFor(weight)} where the scale asks for $weight",
                    face.weightFor(weight) < weight,
                )
            }
        }
    }

    /** Whatever a face substitutes, the three steps still have to be three steps. */
    @Test fun everyFaceStillClimbsThroughTheThree() {
        for (face in FontChoice.entries) {
            val steps = designWeights.map { face.weightFor(it) }
            assertEquals("$face repeats a weight: $steps", steps.distinct(), steps)
            assertTrue("$face does not climb: $steps", steps == steps.sorted())
        }
    }

    /** A face pointing at another face's file would be a comparison of one font with itself. */
    @Test fun everyFaceHasAFileOfItsOwn() {
        val files = FontChoice.entries.map { it.file }
        assertEquals(files.distinct().size, files.size)
    }

    /**
     * A weight the scale does not use is still answered, because `Typography` below the named
     * styles asks for a few of its own.
     */
    @Test fun aWeightOutsideTheThreeIsStillAnswered() {
        assertTrue(FontChoice.MANROPE.weightFor(400) in 1..1000)
    }
}
