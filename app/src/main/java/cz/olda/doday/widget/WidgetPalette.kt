package cz.olda.doday.widget

/** One calendar's three shades, as the home screen needs them. */
internal class WidgetCalendarColours(val strong: Int, val capsule: Int, val onCapsule: Int)

/**
 * The app's palette as plain `Int`s, for the things in Do-day that cannot ask Compose.
 *
 * The widgets draw with `android.graphics.Paint` and `RemoteViews`, which want colours as ints
 * and know nothing about `DoDayColors` — and the rule that keeps this app ready for Windows says
 * widget work is Android-only and stays in its own files. So these are the app's colours,
 * written out again. Two copies of one truth, and `WidgetPaletteTest` is what keeps them one:
 * it reads both sides and fails if a role drifts.
 *
 * A widget is a card lying on the wallpaper, so its base is [card] and the app's `paper` has no
 * job here. The roles below [holiday] arrived with the five new widgets; the month widget uses
 * none of them.
 *
 * Calendars are keyed by `CalendarColor.name` as a plain string, because `CalendarColor` holds
 * Compose `Color`s and this file may not import Compose.
 */
internal class WidgetPalette(
    /** The card the widget is drawn on. Not the app's paper: a widget lies on the wallpaper. */
    val card: Int,
    /** Titles, date numbers, the words you read. */
    val ink: Int,
    /** Weekday letters, times, meta lines, an observance's dot. */
    val quietInk: Int,
    /** Today's cookie, the add button, a suggestion's dashed border. */
    val accent: Int,
    /** What sits on top of [accent]. */
    val onAccent: Int,
    /** A public holiday's number. The same red Měsíc uses, from the same place. */
    val holiday: Int,
    /** The free-hours pill, a suggestion row's fill. */
    val accentSoft: Int,
    /** Accent-coloured words: the free-hours figure, a suggestion's "Volno 18:00–19:30". */
    val accentText: Int,
    /** Hairlines under a day header, the goal ring's track. */
    val lines: Int,
    /** The tick on the day bar at the current time, and the time written by it. */
    val nowLine: Int,
    private val calendars: Map<String, WidgetCalendarColours>,
) {
    /**
     * One calendar's shades.
     *
     * A name this version does not know — a mapping written by a later one, or a typo — wears
     * the Tasks violet. A widget that throws is a widget that vanishes from the home screen,
     * and a wrong-coloured capsule is a far smaller thing than that.
     */
    fun calendar(name: String): WidgetCalendarColours =
        calendars[name] ?: calendars.getValue("TASKS")

    companion object {
        /**
         * The light or the dark set.
         *
         * [dark] comes from Olda's own setting rather than the phone's, resolved by the same
         * `darkTheme` the app resolves it with — a widget that disagreed with the app about
         * whether it is night would be the home screen contradicting the thing it is a window
         * onto.
         */
        fun of(dark: Boolean): WidgetPalette = if (dark) {
            WidgetPalette(
                card = 0xFF1C1B23.toInt(),
                ink = 0xFFF1F0F6.toInt(),
                quietInk = 0xFFA7A6B4.toInt(),
                accent = 0xFF9F8CFF.toInt(),
                onAccent = 0xFF1B1430.toInt(),
                holiday = 0xFFFF8A80.toInt(),
                accentSoft = 0xFF2A2442.toInt(),
                accentText = 0xFFC3B8FF.toInt(),
                lines = 0xFF2A2933.toInt(),
                nowLine = 0xFFFF7A59.toInt(),
                calendars = DARK_CALENDARS,
            )
        } else {
            WidgetPalette(
                card = 0xFFFFFFFF.toInt(),
                ink = 0xFF1B1B22.toInt(),
                quietInk = 0xFF5A5A68.toInt(),
                accent = 0xFF5B3FD1.toInt(),
                onAccent = 0xFFFFFFFF.toInt(),
                holiday = 0xFFC62828.toInt(),
                accentSoft = 0xFFEFEDF8.toInt(),
                accentText = 0xFF432CA6.toInt(),
                lines = 0xFFE3E1EC.toInt(),
                nowLine = 0xFFC63F22.toInt(),
                calendars = LIGHT_CALENDARS,
            )
        }

        private fun shades(strong: Long, capsule: Long, onCapsule: Long) =
            WidgetCalendarColours(strong.toInt(), capsule.toInt(), onCapsule.toInt())

        private val LIGHT_CALENDARS = mapOf(
            "WORK" to shades(0xFF2D5BD7, 0xFFD5E3FF, 0xFF1D3A8F),
            "PERSONAL" to shades(0xFF1E7A47, 0xFFCDEFD9, 0xFF145A33),
            "STUDY" to shades(0xFFB5541A, 0xFFFFE0CC, 0xFF6B2A0F),
            "TASKS" to shades(0xFF5B3FD1, 0xFFE6DEFF, 0xFF2E1F7A),
            "FAMILY" to shades(0xFFB0306F, 0xFFFFD9EA, 0xFF5C1140),
            "MONEY" to shades(0xFF9A6B00, 0xFFFFE7A8, 0xFF3D2E00),
            "HOME" to shades(0xFF8A5A3C, 0xFFF3E4D8, 0xFF5E3E28),
        )

        private val DARK_CALENDARS = mapOf(
            "WORK" to shades(0xFF8FB0FF, 0xFF22345E, 0xFFDCE6FF),
            "PERSONAL" to shades(0xFF6FD39A, 0xFF173D2A, 0xFFCDEFD9),
            "STUDY" to shades(0xFFFFAA77, 0xFF4A2A17, 0xFFFFE0CC),
            "TASKS" to shades(0xFFB8A8FF, 0xFF2E2652, 0xFFE6DEFF),
            "FAMILY" to shades(0xFFFF8CC0, 0xFF4A1E33, 0xFFFFD9EA),
            "MONEY" to shades(0xFFF2C14E, 0xFF43340A, 0xFFFFE7A8),
            "HOME" to shades(0xFFD9A784, 0xFF3D2C21, 0xFFF3E4D8),
        )
    }
}
