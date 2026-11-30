package cz.olda.doday.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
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
            // The components we did not write — the Switch, the radio buttons, the time
            // picker, the ripple — read their springs from here, and the default is Material's
            // standard scheme: stiffer than anything in `ui/motion/Motion.kt` and with no
            // overshoot at all. Do-day's own three springs are in the expressive register
            // (Move is 0.9/400 against expressive's 0.8/380; standard's nearest is 0.9/700),
            // so without this one argument the borrowed parts moved in a different hand from
            // everything around them.
            motionScheme = MotionScheme.expressive(),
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
