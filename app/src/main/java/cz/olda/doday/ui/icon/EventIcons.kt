package cz.olda.doday.ui.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The glyph for each kind of event.
 *
 * Kept apart from [EventIcon] so the matching stays pure Kotlin — it is the half that gets
 * tested, and the half that would have to move to Windows with the rest of the core.
 */
val EventIcon.vector: ImageVector
    get() = when (this) {
        EventIcon.SPORT -> Icons.Rounded.FitnessCenter
        EventIcon.BIRTHDAY -> Icons.Rounded.Cake
        EventIcon.MUSIC -> Icons.Rounded.MusicNote
        EventIcon.STUDY -> Icons.Rounded.MenuBook
        EventIcon.MONEY -> Icons.Rounded.Payments
        EventIcon.WORK -> Icons.Rounded.WorkOutline
        EventIcon.TRAVEL -> Icons.Rounded.Flight
        EventIcon.FOOD -> Icons.Rounded.Restaurant
        EventIcon.HEALTH -> Icons.Rounded.LocalHospital
        EventIcon.CALL -> Icons.Rounded.Call
        EventIcon.PHOTO -> Icons.Rounded.CameraAlt
        EventIcon.HOME -> Icons.Rounded.Home
        EventIcon.MEETING -> Icons.Rounded.Groups
    }
