package cz.olda.doday.task

import android.content.Context
import android.content.Intent

/**
 * The door as this phone answers it.
 *
 * Android-only, and in a file of its own for the reason `CLAUDE.md` gives: the rest of the app
 * holds no `Context`. The lookup needs `<queries>` in the manifest naming `cz.olda.tasks` —
 * without it, package visibility on API 30 and up makes this return null even when the task app
 * is sitting right there on the home screen.
 *
 * `FLAG_ACTIVITY_NEW_TASK` because the task app is its own task, not a screen of Do-day's: with
 * it, pressing Back in the tasks goes where the tasks think Back goes, and Do-day is still where
 * Olda left it when he comes round again.
 */
fun taskAppDoor(context: Context): TaskAppDoor = DoorThrough(
    find = {
        context.packageManager.getLaunchIntentForPackage(TASK_APP_PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    },
    start = { context.startActivity(it) },
)
