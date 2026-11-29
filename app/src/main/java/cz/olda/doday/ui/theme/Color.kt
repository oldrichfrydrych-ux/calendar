package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The nine colour roles of the Option 2 "Soft" look, as `docs/design.md` → Look sets them out.
 * Roles, not names: a screen asks for `surface` or `accent`, never for a violet.
 */
data class DoDayColors(
    /** Screens. */
    val background: Color,
    /** Week strip, rows, chips: a tint off the background, not a shadow. */
    val surface: Color,
    /** Selected tab, suggestion rows, the segmented control. */
    val accentSoft: Color,
    /** Everything you read. */
    val text: Color,
    /** Times, meta lines, hour labels. */
    val textSecondary: Color,
    /** Row dividers and hour lines. */
    val hairline: Color,
    /** Add button, selected day, the now line, + on suggestions. */
    val accent: Color,
    /** Icons and text drawn on top of `accent`. */
    val onAccent: Color,
    /** Accent-coloured words, which need more contrast than `accent` itself has. */
    val accentText: Color,
    /**
     * The red a public holiday's date wears. Not a calendar colour: it is not a calendar.
     *
     * A role rather than two constants inside Měsíc, because the home-screen widget marks a red
     * day too and the two must not disagree about which red. `WidgetPaletteTest` holds them to it.
     */
    val holiday: Color,
)

/** The light theme, straight from the mockups. */
val LightColors = DoDayColors(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF7F6FB),
    accentSoft = Color(0xFFF1EFF8),
    text = Color(0xFF1B1B1F),
    textSecondary = Color(0xFF5E5E6A),
    hairline = Color(0xFFF0EFF5),
    accent = Color(0xFF5B3FD1),
    onAccent = Color(0xFFFFFFFF),
    accentText = Color(0xFF432CA6),
    holiday = Color(0xFFC62828),
)

/** The dark theme: the same roles, re-pitched for a dark screen. Confirmed on the phone in Task 7. */
val DarkColors = DoDayColors(
    background = Color(0xFF121216),
    surface = Color(0xFF1C1B23),
    accentSoft = Color(0xFF2A2442),
    text = Color(0xFFF1F0F6),
    textSecondary = Color(0xFFA7A6B4),
    hairline = Color(0xFF2A2933),
    accent = Color(0xFF9F8CFF),
    onAccent = Color(0xFF1B1430),
    accentText = Color(0xFFC3B8FF),
    holiday = Color(0xFFFF8A80),
)
