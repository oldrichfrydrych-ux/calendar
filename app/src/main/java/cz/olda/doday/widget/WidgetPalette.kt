package cz.olda.doday.widget

/**
 * The app's palette as plain `Int`s, for the one thing in Do-day that cannot ask Compose.
 *
 * The widget draws itself to a bitmap with `android.graphics.Paint`, which wants colours as ints
 * and knows nothing about `DoDayColors` — and the rule that keeps this app ready for Windows says
 * the widget is Android-only and stays in its own files. So these are the app's colours, written
 * out again. Two copies of one truth, and `WidgetPaletteTest` is what keeps them one: it reads
 * both sides and fails if a role drifts.
 *
 * Six roles, not seventeen: a home screen has no rows to tint, no accent-coloured words and no
 * bottom bar. Nor any rules to draw, which is why `lines` is not here either — a widget is a card
 * lying on the wallpaper, so its base is [card] and the app's `paper` has no job on it.
 */
internal class WidgetPalette(
    /** The card the month is drawn on. Not the app's paper: a widget lies on the wallpaper. */
    val card: Int,
    /** The month's name and every date number. */
    val ink: Int,
    /** Weekday letters, and an observance's dot. */
    val quietInk: Int,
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
                card = 0xFF1C1B23.toInt(),
                ink = 0xFFF1F0F6.toInt(),
                quietInk = 0xFFA7A6B4.toInt(),
                accent = 0xFF9F8CFF.toInt(),
                onAccent = 0xFF1B1430.toInt(),
                holiday = 0xFFFF8A80.toInt(),
            )
        } else {
            WidgetPalette(
                card = 0xFFFFFFFF.toInt(),
                ink = 0xFF1B1B22.toInt(),
                quietInk = 0xFF5A5A68.toInt(),
                accent = 0xFF5B3FD1.toInt(),
                onAccent = 0xFFFFFFFF.toInt(),
                holiday = 0xFFC62828.toInt(),
            )
        }
    }
}
