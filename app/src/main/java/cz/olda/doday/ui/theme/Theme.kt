package cz.olda.doday.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import cz.olda.doday.data.DarkMode

/**
 * The Option 2 colour roles, reachable from anywhere under [DoDayTheme].
 *
 * `static` because the whole set is swapped at once when the theme flips, and nothing reads a
 * single role often enough to be worth tracking separately.
 */
val LocalDoDayColors = staticCompositionLocalOf { LightColors }

/** True while [DoDayTheme] is in its dark variant; the calendar colours need it to pick a shade. */
val LocalDoDayDarkTheme = staticCompositionLocalOf { false }

/**
 * Whether to draw the dark palette: what Olda picked, or what the phone says when he picked
 * Systém.
 *
 * Pure, and kept apart from [DoDayTheme] so the rule can be read and tested without a phone in
 * either state — this is the one setting whose effect is the whole screen.
 */
fun darkTheme(mode: DarkMode, systemDark: Boolean): Boolean = when (mode) {
    DarkMode.SYSTEM -> systemDark
    DarkMode.LIGHT -> false
    DarkMode.DARK -> true
}

/**
 * Do-day's theme: the Option 2 colours, Nunito and the soft shapes.
 *
 * No dynamic colour, deliberately. The seven calendar colours have to stay recognisable and to
 * keep their contrast with the capsules they sit on, which a wallpaper-derived palette cannot
 * promise.
 */
@Composable
fun DoDayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(
        LocalDoDayColors provides colors,
        LocalDoDayDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(darkTheme),
            typography = DoDayTypography,
            shapes = DoDayShapes,
            content = content,
        )
    }
}

/**
 * The nine roles poured into Material 3's much larger scheme, so a component we have not written
 * ourselves yet still lands in the right colours. Option 2 has no second accent, so the secondary
 * and tertiary families all point back at the violet.
 */
private fun DoDayColors.toColorScheme(darkTheme: Boolean) = if (darkTheme) {
    darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = accentText,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentSoft,
        onSecondaryContainer = accentText,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = accentSoft,
        onTertiaryContainer = accentText,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = surface,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = accentSoft,
        surfaceContainerHighest = accentSoft,
        outline = textSecondary,
        outlineVariant = hairline,
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = accentText,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentSoft,
        onSecondaryContainer = accentText,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = accentSoft,
        onTertiaryContainer = accentText,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = surface,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = accentSoft,
        surfaceContainerHighest = accentSoft,
        outline = textSecondary,
        outlineVariant = hairline,
    )
}
