package cz.olda.doday.widget

import cz.olda.doday.data.DarkMode
import cz.olda.doday.ui.theme.darkTheme

/**
 * Which half a widget draws, including when its settings cannot be read.
 *
 * Pure, so the rule can be tested without a phone. The fallback is the phone's own night mode
 * rather than light, because that is what the app falls back to — `MainActivity` reads
 * `DarkMode.SYSTEM` when the store gives it nothing — and a widget that chose differently would
 * be white beside a dark app on a dark phone.
 */
internal fun fallbackDark(mode: DarkMode?, systemDark: Boolean): Boolean =
    mode?.let { darkTheme(it, systemDark) } ?: systemDark
