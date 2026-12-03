package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The launcher icon, which is the app's face and the one drawing no screen test can see.
 *
 * It wore `#97F0FF` and `#004F58` — Expressive Calendar's teal — from the initial commit until
 * 3 December, long after teal had stopped appearing anywhere else. Nothing caught that for weeks,
 * because an icon is XML colours and a vector path: outside the palette the compiler checks and
 * outside every Compose test.
 *
 * So this is the seam test. It reads the resource files as text, runs on the JVM with no phone,
 * and fails the moment the icon stops being drawn in the app's own colours.
 */
class AppIconTest {

    private fun resource(path: String): File {
        val candidates = listOf(File(path), File("app/$path"))
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError(
                "cannot find $path from ${File(".").absolutePath} — if the resource moved, " +
                    "this test needs the new path, not deleting",
            )
    }

    private fun colour(name: String): String {
        val xml = resource("src/main/res/values/colors.xml").readText()
        val match = Regex("""<color name="$name">#([0-9A-Fa-f]{6})</color>""").find(xml)
            ?: throw AssertionError("no $name colour in values/colors.xml")
        return match.groupValues[1].uppercase()
    }

    private fun hexOf(colour: Color): String = String.format("%06X", colour.toArgb() and 0xFFFFFF)

    /** Direction 4, "Vybraný den": the week strip's selected day, drawn in the week strip's colours. */
    @Test fun theIconIsDrawnInTheAppsOwnColours() {
        assertEquals("the icon's field is not accentSoft", hexOf(LightColors.accentSoft), colour("ic_bg"))
        assertEquals("the selected day is not the accent", hexOf(LightColors.accent), colour("ic_fg"))
        assertEquals("what sits on the pill is not onAccent", hexOf(LightColors.onAccent), colour("ic_on"))
        assertEquals("the neighbours' dots are not accentText", hexOf(DarkColors.accentText), colour("ic_dot"))
    }

    /** Android 13 tints this layer; without it the launcher falls back to the full-colour icon. */
    @Test fun thereIsAMonochromeLayer() {
        val xml = resource("src/main/res/mipmap-anydpi-v26/ic_launcher.xml").readText()

        for (layer in listOf("background", "foreground", "monochrome")) {
            assertTrue("the adaptive icon has no <$layer>", xml.contains("<$layer "))
        }
    }

    /**
     * Adaptive icons are drawn on a 108 dp canvas of which launchers show the middle 72, so a
     * foreground on any other viewport is cropped wrongly by every launcher mask.
     */
    @Test fun bothLayersUseTheAdaptiveCanvas() {
        for (file in listOf("ic_launcher_foreground.xml", "ic_launcher_monochrome.xml")) {
            val xml = resource("src/main/res/drawable/$file").readText()
            assertTrue("$file is not on the 108 dp canvas", xml.contains("""android:viewportWidth="108""""))
            assertTrue("$file is not on the 108 dp canvas", xml.contains("""android:viewportHeight="108""""))
        }
    }
}
