package cz.olda.doday.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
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
 * This list is also where part two's four widgets have to be added, which is why it is a list
 * with a test and not four call sites.
 */
@RunWith(AndroidJUnit4::class)
class WidgetRefreshTargetsTest {

    @Test fun everyWidgetTheAppDrawsIsOnTheList() {
        val named = WIDGET_PROVIDERS.map { it.name }

        assertTrue("Měsíc is not refreshed", named.contains(MonthWidgetProvider::class.java.name))
        assertTrue("Přidat is not refreshed", named.contains(AddWidgetProvider::class.java.name))
    }
}
