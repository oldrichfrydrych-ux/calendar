package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * One colour per calendar, in three shades each per theme: `strong` for dots and the left edge of
 * a capsule, `capsule` for its fill, `onCapsule` for the text inside it.
 *
 * A calendar on the phone is mapped onto one of these; the enum is the whole palette, so two
 * calendars can never end up indistinguishable by accident.
 */
enum class CalendarColor(
    val lightStrong: Color,
    val lightCapsule: Color,
    val lightOnCapsule: Color,
    val darkStrong: Color,
    val darkCapsule: Color,
    val darkOnCapsule: Color,
) {
    WORK(
        lightStrong = Color(0xFF2D5BD7), lightCapsule = Color(0xFFD5E3FF), lightOnCapsule = Color(0xFF1D3A8F),
        darkStrong = Color(0xFF8FB0FF), darkCapsule = Color(0xFF22345E), darkOnCapsule = Color(0xFFDCE6FF),
    ),
    PERSONAL(
        lightStrong = Color(0xFF1E7A47), lightCapsule = Color(0xFFCDEFD9), lightOnCapsule = Color(0xFF145A33),
        darkStrong = Color(0xFF6FD39A), darkCapsule = Color(0xFF173D2A), darkOnCapsule = Color(0xFFCDEFD9),
    ),
    STUDY(
        lightStrong = Color(0xFFB5541A), lightCapsule = Color(0xFFFFE0CC), lightOnCapsule = Color(0xFF6B2A0F),
        darkStrong = Color(0xFFFFAA77), darkCapsule = Color(0xFF4A2A17), darkOnCapsule = Color(0xFFFFE0CC),
    ),
    TASKS(
        lightStrong = Color(0xFF5B3FD1), lightCapsule = Color(0xFFE6DEFF), lightOnCapsule = Color(0xFF2E1F7A),
        darkStrong = Color(0xFFB8A8FF), darkCapsule = Color(0xFF2E2652), darkOnCapsule = Color(0xFFE6DEFF),
    ),
    FAMILY(
        lightStrong = Color(0xFFB0306F), lightCapsule = Color(0xFFFFD9EA), lightOnCapsule = Color(0xFF5C1140),
        darkStrong = Color(0xFFFF8CC0), darkCapsule = Color(0xFF4A1E33), darkOnCapsule = Color(0xFFFFD9EA),
    ),
    MONEY(
        lightStrong = Color(0xFF9A6B00), lightCapsule = Color(0xFFFFE7A8), lightOnCapsule = Color(0xFF3D2E00),
        darkStrong = Color(0xFFF2C14E), darkCapsule = Color(0xFF43340A), darkOnCapsule = Color(0xFFFFE7A8),
    ),
    HOME(
        lightStrong = Color(0xFF8A5A3C), lightCapsule = Color(0xFFF3E4D8), lightOnCapsule = Color(0xFF5E3E28),
        darkStrong = Color(0xFFD9A784), darkCapsule = Color(0xFF3D2C21), darkOnCapsule = Color(0xFFF3E4D8),
    );

    fun strong(dark: Boolean): Color = if (dark) darkStrong else lightStrong

    fun capsule(dark: Boolean): Color = if (dark) darkCapsule else lightCapsule

    fun onCapsule(dark: Boolean): Color = if (dark) darkOnCapsule else lightOnCapsule
}
