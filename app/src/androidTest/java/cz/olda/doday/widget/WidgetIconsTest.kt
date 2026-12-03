package cz.olda.doday.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.ui.icon.EventIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The thirteen event icons, as something a widget can draw.
 *
 * `EventIcon.vector` is a Compose `ImageVector`, which a `RemoteViews` cannot use at all, so the
 * glyphs exist a second time as drawables. The mapping is a `when` over the enum, so adding a
 * fourteenth `EventIcon` is a compile error rather than a widget quietly drawing nothing — and
 * this checks the other half: that every id resolves to a drawable the system will load.
 */
@RunWith(AndroidJUnit4::class)
class WidgetIconsTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun everyEventIconHasADrawableTheSystemCanLoad() {
        for (icon in EventIcon.entries) {
            val id = widgetIcon(icon)
            assertNotEquals("$icon has no drawable", 0, id)
            assertNotNull("$icon maps to a drawable that will not load", context.getDrawable(id))
        }
    }

    /** Thirteen glyphs, not one glyph thirteen times. */
    @Test fun noTwoIconsShareADrawable() {
        val ids = EventIcon.entries.map { widgetIcon(it) }

        assertEquals("two icons answer the same drawable", ids.size, ids.distinct().size)
    }
}
