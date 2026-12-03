package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The colour Android paints before Do-day paints anything.
 *
 * `android:windowBackground` is an XML colour, which makes it the one surface in the app that
 * `DoDayColors` cannot reach and `ContrastTest` cannot see. It shows for the instant between the
 * window opening and the first frame, so when it disagrees with `paper` a cold start flashes.
 *
 * It did disagree: the paper stopped being white on 2 December and `window_bg` stayed `#FFFFFF`,
 * which nothing noticed, because the rename the compiler checked could not reach into XML.
 *
 * This reads the resource files as text rather than through `R`, so it runs on the JVM with no
 * phone attached — the same seam as `WidgetPaletteTest` guards, on the side of the fence where a
 * device is not needed to see it.
 */
class WindowBackgroundTest {

    /** Unit tests run with the module as the working directory; be loud rather than silent. */
    private fun resource(path: String): File {
        val candidates = listOf(File(path), File("app/$path"))
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError(
                "cannot find $path from ${File(".").absolutePath} — if the resource moved, " +
                    "this test needs the new path, not deleting",
            )
    }

    private fun windowBackground(file: String): String {
        val xml = resource(file).readText()
        val match = Regex("""<color name="window_bg">#([0-9A-Fa-f]{6})</color>""").find(xml)
            ?: throw AssertionError("no window_bg colour in $file")
        return match.groupValues[1].uppercase()
    }

    private fun hexOf(colour: androidx.compose.ui.graphics.Color): String =
        String.format("%06X", colour.toArgb() and 0xFFFFFF)

    @Test fun theWindowOpensInTheLightPaper() {
        assertEquals(
            "a cold start flashes a different colour than the screen it is about to draw",
            hexOf(LightColors.paper),
            windowBackground("src/main/res/values/colors.xml"),
        )
    }

    @Test fun andInTheDarkPaperAtNight() {
        assertEquals(
            hexOf(DarkColors.paper),
            windowBackground("src/main/res/values-night/colors.xml"),
        )
    }
}
