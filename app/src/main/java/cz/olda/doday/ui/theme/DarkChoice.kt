package cz.olda.doday.ui.theme

import cz.olda.doday.data.DarkMode

/**
 * Whether to draw the dark palette: what Olda picked, or what the phone says when he picked
 * Systém.
 *
 * In a file of its own, with no Compose in it, because the home-screen widget reads this rule
 * too — and it must read *this* rule rather than a second copy, or the widget and the app can
 * disagree about whether it is night. `Theme.kt` holds two `staticCompositionLocalOf`, so
 * calling into that file from the widget's redraw would pull Compose's runtime into a path that
 * has never needed it, and this project keeps the widget Android-only on purpose.
 *
 * Pure, so the rule can be read and tested without a phone in either state — this is the one
 * setting whose effect is the whole screen.
 */
fun darkTheme(mode: DarkMode, systemDark: Boolean): Boolean = when (mode) {
    DarkMode.SYSTEM -> systemDark
    DarkMode.LIGHT -> false
    DarkMode.DARK -> true
}
