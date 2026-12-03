package cz.olda.doday.widget

import androidx.annotation.DrawableRes
import cz.olda.doday.R
import cz.olda.doday.ui.icon.EventIcon

/**
 * The same thirteen glyphs `EventIcon.vector` gives a screen, as drawables a widget can draw.
 *
 * A `RemoteViews` cannot hold a Compose `ImageVector`, so they exist twice. The drawables were
 * exported from the library's own path data rather than redrawn, so the home screen and the app
 * cannot disagree about what a birthday looks like.
 *
 * A `when` over the enum on purpose: a fourteenth `EventIcon` is then a compile error here
 * rather than a widget quietly drawing nothing.
 */
@DrawableRes
internal fun widgetIcon(icon: EventIcon): Int = when (icon) {
    EventIcon.SPORT -> R.drawable.widget_icon_sport
    EventIcon.BIRTHDAY -> R.drawable.widget_icon_birthday
    EventIcon.MUSIC -> R.drawable.widget_icon_music
    EventIcon.STUDY -> R.drawable.widget_icon_study
    EventIcon.MONEY -> R.drawable.widget_icon_money
    EventIcon.WORK -> R.drawable.widget_icon_work
    EventIcon.TRAVEL -> R.drawable.widget_icon_travel
    EventIcon.FOOD -> R.drawable.widget_icon_food
    EventIcon.HEALTH -> R.drawable.widget_icon_health
    EventIcon.CALL -> R.drawable.widget_icon_call
    EventIcon.PHOTO -> R.drawable.widget_icon_photo
    EventIcon.HOME -> R.drawable.widget_icon_home
    EventIcon.MEETING -> R.drawable.widget_icon_meeting
}
