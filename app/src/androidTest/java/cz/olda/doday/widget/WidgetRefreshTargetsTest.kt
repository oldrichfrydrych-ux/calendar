package cz.olda.doday.widget

import android.appwidget.AppWidgetManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Who gets told when a setting changes.
 *
 * `SettingsStore` pokes the widgets when something they draw changes — dark mode above all. It
 * used to name one provider, so Přidat would have sat white beside a dark Měsíc until the next
 * reboot: `updatePeriodMillis` is 0 and its only intent filter is APPWIDGET_UPDATE, so nothing
 * else would ever have redrawn it. The spec lists exactly that under *Anti-goals*.
 *
 * It asks the system which providers this app declares rather than naming them here. Named,
 * the test said only that Měsíc and Přidat were on the list and passed happily while part
 * two's three were added — it never failed for one of them, and would not fail if one were
 * dropped tomorrow. The manifest is the thing that cannot be forgotten, because a widget that
 * is not in it cannot be placed at all.
 */
@RunWith(AndroidJUnit4::class)
class WidgetRefreshTargetsTest {

    @Test fun everyWidgetTheAppDrawsIsOnTheList() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val declared = AppWidgetManager.getInstance(context)
            .installedProviders
            .filter { it.provider.packageName == context.packageName }
            .map { it.provider.className }
            .toSortedSet()

        assertEquals(
            "a widget the app declares is never told a setting changed",
            declared,
            WIDGET_PROVIDERS.map { it.name }.toSortedSet(),
        )
    }
}
