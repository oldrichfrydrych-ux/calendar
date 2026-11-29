package cz.olda.doday.widget

/**
 * The Soft palette as plain `Int`s, for the one thing in Do-day that cannot ask Compose.
 *
 * The widget draws itself to a bitmap with `android.graphics.Paint`, which wants colours as ints
 * and knows nothing about `DoDayColors` — and the rule that keeps this app ready for Windows says
 * the widget is Android-only and stays in its own files. So these are the app's colours, written
 * out again. Two copies of one truth, and `WidgetPaletteTest` is what keeps them one: it reads
 * both sides and fails if a role drifts.
 *
 * Six roles, not nine: a home screen has no rows to tint and no accent-coloured words.
 */
internal class WidgetPalette(
    /** The card the month is drawn on. The app's screen colour, so the widget looks cut from it. */
    val background: Int,
    /** The month's name and every date number. */
    val text: Int,
    /** Weekday letters, and an observance's dot. */
    val textSecondary: Int,
    /** Today's cookie, and the dot under a day with something on it. */
    val accent: Int,
    /** Today's own number, on top of that cookie. */
    val onAccent: Int,
    /** A public holiday's number. The same red Měsíc uses, from the same place. */
    val holiday: Int,
) {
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
                background = 0xFF121216.toInt(),
                text = 0xFFF1F0F6.toInt(),
                textSecondary = 0xFFA7A6B4.toInt(),
                accent = 0xFF9F8CFF.toInt(),
                onAccent = 0xFF1B1430.toInt(),
                holiday = 0xFFFF8A80.toInt(),
            )
        } else {
            WidgetPalette(
                background = 0xFFFFFFFF.toInt(),
                text = 0xFF1B1B1F.toInt(),
                textSecondary = 0xFF5E5E6A.toInt(),
                accent = 0xFF5B3FD1.toInt(),
                onAccent = 0xFFFFFFFF.toInt(),
                holiday = 0xFFC62828.toInt(),
            )
        }
    }
}
