package cz.olda.doday.ui.editor

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cz.olda.doday.R
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.czechCount

/** A word for a number of minutes: which string, and the number to put in it if it takes one. */
data class Wording(@param:StringRes val res: Int, val arg: Int? = null)

/** No reminder, as `EventDraft` spells it. */
const val NO_REMINDER = -1

/**
 * The offsets the sheet offers: none, at the time, and the four that cover nearly everything.
 *
 * Six rather than the ancestor app's ten. A longer list is a longer scroll for a field Olda will
 * usually leave alone — Do-day is not his only calendar app, so a reminder here is a choice, not
 * a default.
 */
fun reminderOffsets(): List<Int> = listOf(NO_REMINDER, 0, 10, 30, 60, 1440)

/**
 * How [minutes] before an event reads in Czech.
 *
 * Any number, not only the six above: an event made in Google Calendar arrives with whatever it
 * was given, and the field has to be able to say it rather than show a blank. Days go through
 * [czechCount], because two days and five days are different words.
 */
fun reminderWording(minutes: Int): Wording = when {
    minutes < 0 -> Wording(R.string.reminder_none)
    minutes == 0 -> Wording(R.string.reminder_at_time)
    minutes < 60 -> Wording(R.string.reminder_minutes, minutes)
    minutes == 60 -> Wording(R.string.reminder_hour)
    minutes < 1440 -> Wording(R.string.reminder_hours, minutes / 60)
    minutes == 1440 -> Wording(R.string.reminder_day)
    else -> {
        val days = minutes / 1440
        when (czechCount(days)) {
            CzechCount.ONE -> Wording(R.string.reminder_day)
            CzechCount.FEW -> Wording(R.string.reminder_days_few, days)
            CzechCount.MANY -> Wording(R.string.reminder_days_many, days)
        }
    }
}

/**
 * A reminder's words, with its number in them when it has one.
 *
 * Here rather than in the editor sheet, because the Settings sheet says the same thing about
 * the default a new event takes, and two spellings of "30 min předem" is one too many.
 */
@Composable
fun Wording.say(): String =
    if (arg == null) stringResource(res) else stringResource(res, arg)
