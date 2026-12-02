package cz.olda.doday.task

/** The task app's own id, and the one string in this that has to be exactly right. */
const val TASK_APP_PACKAGE = "cz.olda.tasks"

/**
 * The way out of the calendar and into the tasks.
 *
 * A door rather than a function, because the interesting answer is the one you need *before*
 * pushing on it: a phone without the task app must not be shown a control at all, so whatever
 * draws the button has to be able to ask first.
 */
interface TaskAppDoor {

    /** True when there is something behind it. False means draw nothing. */
    val isOpen: Boolean

    /** Opens the task app. Does nothing at all when [isOpen] is false. */
    fun open()
}

/**
 * What a screen gets handed: something to call, or nothing at all.
 *
 * The whole of "a phone without the task app shows no button" lives in this one `if`, which is
 * why it is a function with a test rather than a line inside a composable. Asking the door costs
 * a PackageManager call, so callers ask once and remember the answer.
 */
fun opener(door: TaskAppDoor): (() -> Unit)? =
    if (door.isOpen) ({ door.open() }) else null

/**
 * A door with the looking-up and the launching handed in.
 *
 * No `android.*` here on purpose: the only case worth testing is the phone that does *not* have
 * the task app, and with the lookup as a lambda that case is a value rather than an uninstall.
 * The Android wiring is one file over, in `AndroidTaskAppDoor.kt`.
 *
 * [find] is asked each time rather than once, because an app can be installed or removed while
 * Do-day is in the background and a door that cached its answer at startup would be wrong until
 * the next launch.
 */
internal class DoorThrough<T : Any>(
    private val find: () -> T?,
    private val start: (T) -> Unit,
) : TaskAppDoor {

    override val isOpen: Boolean get() = find() != null

    override fun open() {
        find()?.let(start)
    }
}
