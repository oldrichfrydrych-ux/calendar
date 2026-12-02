package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The colour roles of the look `docs/design.md` → Look sets out: the cool half of a pair, whose
 * warm half is the task app's.
 *
 * Roles, not names: a screen asks for `card` or `accent`, never for a violet. The names are the
 * task app's own wherever it has the same role — `paper`, `card`, `ink`, `quietInk`, `lines` —
 * because two vocabularies for one design is how two apps drift apart
 * (`docs/superpowers/specs/2026-12-02-sibling-look-design.md`).
 */
data class DoDayColors(
    /** The background behind everything. Tinted, not white: the white is what sits on it. */
    val paper: Color,
    /** Surfaces lying on the paper: week strip, rows, chips, sheets, the floating circles. */
    val card: Color,
    /** Suggestion rows and the segmented control. The selected tab's own tint is [barSelectedPill]. */
    val accentSoft: Color,
    /** Everything you read. */
    val ink: Color,
    /** Times, meta lines, hour labels. */
    val quietInk: Color,
    /** Row dividers and hour lines. */
    val lines: Color,
    /** Add button, selected day, + on suggestions. Not the bottom bar's + — see [barAccent]. */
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
    /**
     * The line across the hour grid at the current time, and the time written beside it.
     *
     * Warm, and deliberately not the accent: the task app's now line is warm too, and that is the
     * family resemblance. Dark enough to hold 3:1 over all seven capsule fills it crosses, which
     * the task app's own lighter coral does not.
     */
    val nowLine: Color,
    /** The floating bottom bar. Near-black in both themes, as the task app's is. */
    val bar: Color,
    /** The pill behind the selected tab, sitting on that bar. */
    val barSelectedPill: Color,
    /** The selected tab's icon and label. */
    val onBar: Color,
    /** The other tabs' icons. */
    val onBarUnselected: Color,
    /**
     * The add button where it sits on the bar.
     *
     * Lighter than [accent], which scores only 2.51:1 against [bar] — a dark violet smudge on a
     * near-black field, in the light theme, where it is 7:1 today. The same value in both themes.
     */
    val barAccent: Color,
    /** The + glyph on that button. Dark, because white on [barAccent] is 2.74:1. */
    val onBarAccent: Color,
)

/** The light theme: the cool sibling of the task app's warm paper. */
val LightColors = DoDayColors(
    paper = Color(0xFFF6F5FB),
    card = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFEFEDF8),
    ink = Color(0xFF1B1B22),
    quietInk = Color(0xFF5A5A68),
    lines = Color(0xFFE3E1EC),
    accent = Color(0xFF5B3FD1),
    onAccent = Color(0xFFFFFFFF),
    accentText = Color(0xFF432CA6),
    holiday = Color(0xFFC62828),
    nowLine = Color(0xFFC63F22),
    bar = Color(0xFF1B1B22),
    barSelectedPill = Color(0xFF332D47),
    onBar = Color(0xFFF1F0F6),
    onBarUnselected = Color(0xFFA7A6B4),
    barAccent = Color(0xFF9F8CFF),
    onBarAccent = Color(0xFF1B1430),
)

/** The dark theme: the same roles, re-pitched for a dark screen. */
val DarkColors = DoDayColors(
    paper = Color(0xFF121216),
    card = Color(0xFF1C1B23),
    accentSoft = Color(0xFF2A2442),
    ink = Color(0xFFF1F0F6),
    quietInk = Color(0xFFA7A6B4),
    lines = Color(0xFF2A2933),
    accent = Color(0xFF9F8CFF),
    onAccent = Color(0xFF1B1430),
    accentText = Color(0xFFC3B8FF),
    holiday = Color(0xFFFF8A80),
    nowLine = Color(0xFFFF7A59),
    bar = Color(0xFF231F2E),
    barSelectedPill = Color(0xFF3A3350),
    onBar = Color(0xFFF1F0F6),
    onBarUnselected = Color(0xFFA7A6B4),
    barAccent = Color(0xFF9F8CFF),
    onBarAccent = Color(0xFF1B1430),
)
