package cz.olda.doday.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

private const val APP = "cz.olda.doday"

/** Long enough for a cold screen on a mid-range phone, short enough that a hang is a failure. */
private const val PATIENCE = 10_000L

/**
 * The journey the baseline profile is collected from.
 *
 * Not a cold start on its own: what the measurements on 29 November found was a 93 ms tail on the
 * **first scroll of Agenda with his own events in it**, so the journey has to reach that scroll,
 * and the whole point of profiling the real phone is that the events are real. It then visits
 * every screen he can reach — Den, Týden, Měsíc, Plán, Inbox and the editor — because the
 * classes each loads on first sight are loaded exactly once and that once is what a profile is
 * for. Until 5 December it stopped at the four screens a first minute touches, on the grounds
 * that a profile is about cold start; the jank audit that day found the frames being dropped on
 * screens the profile did not cover, which is the other half of what a profile is good for.
 *
 * The one screen still missing is an event's detail, and deliberately: reaching it means
 * tapping an event that exists, and this file insists on everything it looks for — a journey
 * that failed whenever Olda's day happened to be empty would be a red build about nothing.
 *
 * It finds things by test tag, which `MainActivity` exposes to UiAutomator as resource ids.
 */
@RunWith(AndroidJUnit4::class)
class StartupProfile {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun journey() = rule.collect(packageName = APP) {
        pressHome()
        startActivityAndWait()
        grantTheCalendar()

        waitFor("screen-AGENDA")
        find("screen-AGENDA").apply {
            // Keep the fling off the edges, where the system's own gestures live.
            setGestureMargin(device.displayWidth / 5)
            fling(Direction.DOWN)
            fling(Direction.UP)
        }

        open("tab-CALENDAR", "screen-CALENDAR")
        open("level-TYDEN", "screen-week")

        // Měsíc, and a page either way once it is up. The audit on 5 December found paging
        // between months the one place in the app that still drops frames, and the first page
        // is the worst of them: forty-two cells, a grid and a holiday lookup, all met for the
        // first time. Whatever is left after the one-pass fix, it is loaded exactly once.
        open("level-MESIC", "screen-month")
        page(Direction.LEFT)
        page(Direction.RIGHT)

        open("level-DEN", "screen-CALENDAR")
        open("tab-PLAN", "screen-PLAN")
        open("tab-INBOX", "screen-INBOX")

        // The editor, which is the sheet the bar's own + opens and the heaviest thing in the app
        // that is not a screen: a scrim, a sheet, a date and a time picker's worth of classes.
        // Back out of it rather than saving — a profile run must not write to his calendar.
        open("bottom-bar-add", "screen-editor")
        device.pressBack()
        waitFor("screen-INBOX")

        open("tab-AGENDA", "screen-AGENDA")
    }

    /**
     * Page the month one way, from scratch each time.
     *
     * The object has to be found again for the second swipe: a page change replaces the node it
     * was holding, and UiAutomator answers a swipe on the old one with `StaleObjectException`.
     */
    private fun MacrobenchmarkScope.page(direction: Direction) {
        device.waitForIdle()
        find("screen-month").apply {
            // Keep the swipe off the edges, where the system's own gestures live.
            setGestureMargin(device.displayWidth / 5)
            swipe(direction, 0.8f)
        }
        device.waitForIdle()
    }

    /**
     * Tap something by its tag and wait for what it opens, by its tag.
     *
     * The wait for the window to settle is not politeness. A tab change slides one screen over
     * another, and both are on screen while it runs: the tag being found says only that the
     * node exists, so a tap sent straight away is aimed at where the control was a moment ago
     * and lands beside it. Nothing then opens, and five seconds later the run fails on the
     * screen that never came. It is worst exactly here, on a build that has not been compiled
     * yet — which is the build a profile is collected from.
     */
    private fun MacrobenchmarkScope.open(tap: String, wait: String) {
        waitFor(tap)
        device.waitForIdle()
        find(tap).click()
        if (device.wait(Until.hasObject(By.res(wait)), PATIENCE)) return

        // One more go, and only one. `waitForIdle` watches the accessibility stream, which goes
        // quiet while a Compose animation is still moving the control — so a tap can be aimed at
        // where a tab or a segment was a moment ago and land beside it. That happened on three
        // runs out of three, in a different place each time, on the uncompiled build a profile
        // is collected from. A second tap on a settled screen is not a retry loop hiding a
        // broken tag: if this one does not open it either, the run fails.
        device.waitForIdle()
        find(tap).click()
        waitFor(wait)
    }

    /**
     * Everything here insists, and that is the point.
     *
     * A safe call is what makes this kind of test lie: rename a tag in a later phase and every
     * `?.click()` becomes a no-op, the run still reports BUILD SUCCESSFUL, and what gets written
     * is a profile of whatever screen the app happened to be on. The spec's anti-goal is a
     * profile that is right for a week and wrong silently afterwards; a journey that cannot fail
     * is that same failure moved one floor up. So a missing tag is a red build.
     */
    private fun MacrobenchmarkScope.waitFor(tag: String) {
        check(device.wait(Until.hasObject(By.res(tag)), PATIENCE)) {
            "waited $PATIENCE ms for '$tag' and it never came — has the tag been renamed?"
        }
    }

    private fun MacrobenchmarkScope.find(tag: String) =
        requireNotNull(device.findObject(By.res(tag))) { "no '$tag' on screen" }

    /**
     * Get past the permission gate, or return at once if it is not up.
     *
     * A fresh install of Do-day shows the gate rather than asking — deliberately, since Phase 1 —
     * so a run that skipped this would profile the gate and never reach a single screen. The
     * second half is Android's own dialog, whose words and ids are the system's: matched by id
     * first, then by what the button says in either language this phone might be in.
     */
    private fun MacrobenchmarkScope.grantTheCalendar() {
        if (!device.wait(Until.hasObject(By.res("permission-button")), PATIENCE)) return
        find("permission-button").click()
        val allow = device.wait(
            Until.findObject(By.res(Pattern.compile(".*:id/permission_allow_button"))),
            PATIENCE,
        ) ?: device.wait(
            Until.findObject(By.text(Pattern.compile("Povolit|Allow.*", Pattern.CASE_INSENSITIVE))),
            PATIENCE,
        )
        // Insisted on: the gate was up, so something has to let us past it. Android's own dialog
        // is the system's to name, which is why it is matched two ways before we give up.
        requireNotNull(allow) { "the gate was up and Android's allow button was not found" }.click()
        check(device.wait(Until.gone(By.res("screen-permission")), PATIENCE)) {
            "the gate is still up after allowing"
        }
    }
}
