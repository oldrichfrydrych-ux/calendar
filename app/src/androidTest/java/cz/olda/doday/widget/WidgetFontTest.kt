package cz.olda.doday.widget

import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * That the widget's typeface is really there.
 *
 * `MonthWidgetProvider` reads the family with `runCatching { … }.getOrNull() ?: Typeface.DEFAULT`,
 * which is the right thing to do on a home screen — a widget that throws is a widget that
 * disappears — and also the reason this test exists: if the family stops resolving, the month is
 * quietly drawn in the platform's sans and nothing anywhere says so.
 *
 * It cannot check what the letters look like. That part is Olda's eyes on his own home screen.
 */
@RunWith(AndroidJUnit4::class)
class WidgetFontTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun theMonthsFamilyLoads() {
        assertNotNull(
            "R.font.manrope_family did not resolve, so the widget is drawing in the platform sans",
            ResourcesCompat.getFont(context, R.font.manrope_family),
        )
    }
}
