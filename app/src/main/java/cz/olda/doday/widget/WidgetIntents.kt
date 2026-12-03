package cz.olda.doday.widget

import android.content.Intent
import cz.olda.doday.ui.shell.Destination

/** A widget asks for the editor, with the quick-add line focused. */
const val EXTRA_OPEN_EDITOR = "cz.olda.doday.extra.OPEN_EDITOR"

/** A widget asks for one of the app's tabs, by its [Destination] name. */
const val EXTRA_OPEN_TAB = "cz.olda.doday.extra.OPEN_TAB"

/**
 * What a widget asked the app for, read off the intent.
 *
 * Named and shaped after `reminderEvent()`, which does the same job for a tapped notification,
 * so the activity reads all three the same way.
 */
fun Intent.opensEditor(): Boolean = getBooleanExtra(EXTRA_OPEN_EDITOR, false)

/**
 * The tab a widget asked for, or null.
 *
 * A name this version does not know — written by a later one, or a typo — is null rather than an
 * exception, and the shell then simply stays where it starts. A widget that can crash the app it
 * opens would be worse than a widget that does nothing.
 */
fun Intent.opensTab(): Destination? {
    val name = getStringExtra(EXTRA_OPEN_TAB) ?: return null
    return Destination.entries.firstOrNull { it.name == name }
}

/**
 * The widgets, for request codes that cannot collide.
 *
 * Append only: the ordinal is part of the key, so reordering this enum would hand one widget
 * another's pending intents on phones where both are already placed.
 */
internal enum class WidgetKind { ADD, NEXT, TODAY, GOALS, AGENDA }

/**
 * A request code belonging to one instance of one widget.
 *
 * Two Přidat widgets carry the same intent, so a collision between them would be harmless — but
 * the four widgets of part two carry different ones, and a collision there would have a tap on
 * one open another's screen. Twenty bits of widget id is far more than a home screen will ever
 * hand out, and the kind sits above them.
 */
internal fun widgetRequestCode(kind: WidgetKind, appWidgetId: Int): Int =
    ((kind.ordinal + 1) shl 20) or (appWidgetId and 0xF_FFFF)
