package cz.olda.doday.widget

import android.content.res.Configuration
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
// ImageView.setColorFilter(int) composites with SRC_ATOP, not SRC_IN — the colour lands on the
// shape and keeps its alpha. The first version of this test assumed SRC_IN and was wrong.
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Přidat, read off the views a launcher would actually inflate.
 *
 * `views.apply(context, parent)` is the nearest a test can stand to a home screen: the same
 * `RemoteViews` the launcher receives, inflated into a real view tree, so the text, the colours
 * and the tap targets are the ones Olda gets.
 *
 * What it cannot see is the launcher's own chrome and whether the `PendingIntent` really starts
 * the activity — a `PendingIntent` is opaque, so the intent inside it is tested separately,
 * before it is wrapped.
 */
@RunWith(AndroidJUnit4::class)
class AddWidgetTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun inflate(dark: Boolean, fontScale: Float = 1f): View {
        val ctx = if (fontScale == 1f) {
            context
        } else {
            context.createConfigurationContext(
                Configuration(context.resources.configuration).apply { this.fontScale = fontScale },
            )
        }
        val parent = FrameLayout(ctx)
        return addWidgetViews(ctx, appWidgetId = 7, dark = dark).apply(ctx, parent)
    }

    private fun laidOut(dark: Boolean, fontScale: Float): View {
        val view = inflate(dark, fontScale)
        val density = context.resources.displayMetrics.density
        val w = (372 * density).toInt()
        val h = (80 * density).toInt()
        view.measure(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        return view
    }

    @Test fun itSaysWhatToType() {
        val text = inflate(dark = false).findViewById<TextView>(R.id.add_placeholder)

        assertEquals(context.getString(R.string.widget_add_placeholder), text.text.toString())
    }

    /** The pill is accentSoft and the + circle is the accent, in whichever half Olda is in. */
    @Test fun itIsDrawnInTheAppsColours() {
        for (dark in listOf(false, true)) {
            val palette = WidgetPalette.of(dark)
            val view = inflate(dark)

            assertEquals(
                "pill, dark=$dark",
                PorterDuffColorFilter(palette.accentSoft, PorterDuff.Mode.SRC_ATOP),
                view.findViewById<ImageView>(R.id.add_pill).colorFilter,
            )
            assertEquals(
                "circle, dark=$dark",
                PorterDuffColorFilter(palette.accent, PorterDuff.Mode.SRC_ATOP),
                view.findViewById<ImageView>(R.id.add_circle).colorFilter,
            )
            assertEquals(
                "card, dark=$dark",
                PorterDuffColorFilter(palette.card, PorterDuff.Mode.SRC_ATOP),
                view.findViewById<ImageView>(R.id.add_card).colorFilter,
            )
        }
    }

    /** The intent inside the PendingIntent, which the PendingIntent itself will not show. */
    @Test fun theIntentAsksForTheEditor() {
        val intent = addIntent(context)

        assertTrue(intent.opensEditor())
        assertEquals(context.packageName, intent.component?.packageName)
    }

    /** The spec says either part opens it, so both carry the tap, not only the +. */
    @Test fun bothThePillAndThePlusAreTappable() {
        val view = inflate(dark = false)

        assertTrue("the pill", view.findViewById<View>(R.id.add_pill_box).hasOnClickListeners())
        assertTrue("the +", view.findViewById<View>(R.id.add_circle_box).hasOnClickListeners())
    }

    /**
     * Two Přidat widgets on one home screen.
     *
     * Their intents are identical, so a shared `PendingIntent` would do no harm today — but the
     * four widgets of part two carry different intents, and a collision there would have one
     * widget silently opening another's screen. The scheme is set here, where it is cheap.
     */
    @Test fun twoWidgetsDoNotShareARequestCode() {
        assertNotEquals(widgetRequestCode(WidgetKind.ADD, 7), widgetRequestCode(WidgetKind.ADD, 8))
    }

    @Test fun twoKindsOfWidgetDoNotShareARequestCode() {
        val kinds = WidgetKind.entries.map { widgetRequestCode(it, 7) }

        assertEquals("two kinds answer the same code", kinds.size, kinds.distinct().size)
    }

    /**
     * TalkBack lands on the + and must be told what it is.
     *
     * Both its children are marked unimportant for accessibility so the circle reads as one
     * thing; without a description on the box itself that one thing is announced as "button".
     */
    @Test fun bothTapTargetsAreLabelledForTalkBack() {
        val view = inflate(dark = false)

        assertEquals(
            context.getString(R.string.widget_add_pill_label),
            view.findViewById<View>(R.id.add_pill_box).contentDescription?.toString(),
        )
        assertEquals(
            context.getString(R.string.widget_add_plus_label),
            view.findViewById<View>(R.id.add_circle_box).contentDescription?.toString(),
        )
    }

    /** Review Focus 4: at twice the font size the + must still be on the widget. */
    @Test fun nothingClipsAtDoubleTheFontSize() {
        val view = laidOut(dark = false, fontScale = 2f)
        val plus = view.findViewById<View>(R.id.add_circle_box)
        val text = view.findViewById<TextView>(R.id.add_placeholder)

        assertTrue("the + ran off the widget", plus.right <= view.width)
        assertTrue("the + was squeezed to nothing", plus.width > 0)
        // The one of these that can actually give. The + is a fixed 56 dp and the pill takes
        // what is left, so the first two hold by construction — but the placeholder is one
        // ellipsized line, and at a big enough font size every character of it can disappear.
        val layout = requireNotNull(text.layout) { "the placeholder was never laid out" }
        assertTrue(
            "every character of the placeholder was ellipsized away",
            layout.getEllipsisCount(0) < text.text.length,
        )
    }
}
