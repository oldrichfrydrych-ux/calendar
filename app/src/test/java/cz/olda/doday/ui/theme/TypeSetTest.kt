package cz.olda.doday.ui.theme

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The scale in each of the two candidate faces.
 *
 * The trial is only worth running if the face is the *only* thing that changes: same sizes, same
 * line heights, same tabular figures, so what Olda sees on his day is the typeface and not a
 * second variable he was not told about. The weights are the one deliberate exception, and they
 * are checked here too.
 */
class TypeSetTest {

    private val nunito = typeSetOf(FontChoice.NUNITO)

    @Test fun theSizesAreTheSameInEveryFace() {
        for (face in FontChoice.entries) {
            val set = typeSetOf(face)
            assertEquals("$face title", nunito.title.fontSize, set.title.fontSize)
            assertEquals("$face heading", nunito.heading.fontSize, set.heading.fontSize)
            assertEquals("$face body", nunito.body.fontSize, set.body.fontSize)
            assertEquals("$face bodySoft", nunito.bodySoft.fontSize, set.bodySoft.fontSize)
            assertEquals("$face small", nunito.small.fontSize, set.small.fontSize)
            assertEquals("$face time", nunito.time.fontSize, set.time.fontSize)
        }
    }

    @Test fun theLineHeightsAreTheSameInEveryFace() {
        for (face in FontChoice.entries) {
            val set = typeSetOf(face)
            assertEquals("$face title", nunito.title.lineHeight, set.title.lineHeight)
            assertEquals("$face body", nunito.body.lineHeight, set.body.lineHeight)
            assertEquals("$face small", nunito.small.lineHeight, set.small.lineHeight)
        }
    }

    /** 32sp is what `docs/design.md` → Look asks of a screen title, in any face. */
    @Test fun theTitleIsStillThirtyTwo() {
        for (face in FontChoice.entries) {
            assertEquals(32.sp, typeSetOf(face).title.fontSize)
        }
    }

    @Test fun aGroteskTitleIsLighterThanNunitos() {
        val nunitoWeight = nunito.title.fontWeight!!.weight
        for (face in FontChoice.entries - FontChoice.NUNITO) {
            assertTrue(
                "$face titles at ${typeSetOf(face).title.fontWeight!!.weight}",
                typeSetOf(face).title.fontWeight!!.weight < nunitoWeight,
            )
        }
    }

    /** Within one face the three steps of the scale still have to read as three. */
    @Test fun everyFaceKeepsItsThreeStepsApart() {
        for (face in FontChoice.entries) {
            val set = typeSetOf(face)
            val quiet = set.bodySoft.fontWeight!!.weight
            val solid = set.body.fontWeight!!.weight
            val loud = set.title.fontWeight!!.weight
            assertTrue("$face: $quiet $solid $loud", quiet < solid && solid < loud)
        }
    }

    @Test fun theTimesStayTabularInEveryFace() {
        for (face in FontChoice.entries) {
            assertEquals("tnum", typeSetOf(face).time.fontFeatureSettings)
            assertEquals("tnum", typeSetOf(face).timeSmall.fontFeatureSettings)
        }
    }

    /** One face throughout, not a title in one font and a meta line in another. */
    @Test fun oneFamilyRunsThroughTheWholeScale() {
        for (face in FontChoice.entries) {
            val set = typeSetOf(face)
            val family = set.title.fontFamily
            for (style in listOf(set.heading, set.body, set.bodySoft, set.small, set.time)) {
                assertSame("$face", family, style.fontFamily)
            }
            assertSame("$face Material slots", family, set.typography.bodyLarge.fontFamily)
        }
    }

    /** A set is built once: switching the face must not rebuild the scale on every frame. */
    @Test fun aFacesSetIsBuiltOnlyOnce() {
        assertSame(typeSetOf(FontChoice.MANROPE), typeSetOf(FontChoice.MANROPE))
    }

    /** Each face is its own file, so its own family. */
    @Test fun everyFaceIsItsOwnFamily() {
        val families = FontChoice.entries.map { typeSetOf(it).title.fontFamily }
        assertEquals(families.distinct().size, families.size)
    }

    /**
     * What the app now ships in, pinned by figure.
     *
     * The other tests here say the sizes do not move between faces and that the weights climb;
     * this one says what Manrope's three actually are, so a later edit cannot drift the shipped
     * face's weights while every relative assertion still passes.
     */
    @Test fun manropeTakesTheGroteskWeights() {
        val set = typeSetOf(FontChoice.MANROPE)
        assertEquals(32.sp, set.title.fontSize)
        assertEquals(FontWeight(700), set.title.fontWeight)
        assertEquals(FontWeight(600), set.body.fontWeight)
        assertEquals(FontWeight(500), set.small.fontWeight)
    }
}
