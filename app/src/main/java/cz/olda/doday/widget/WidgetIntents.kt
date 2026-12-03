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
