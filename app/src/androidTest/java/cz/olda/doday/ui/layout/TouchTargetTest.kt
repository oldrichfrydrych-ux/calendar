package cz.olda.doday.ui.layout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.Goal
import cz.olda.doday.data.GoalPeriod
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.agenda.GhostRow
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.day.Ghost
import cz.olda.doday.ui.day.GhostCapsule
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.plan.PlanScreen
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Nothing a finger is meant to hit is smaller than a finger.
 *
 * Forty-eight dp is Android's own minimum and it is not a style question: Plán's arrows were 40,
 * the ghosts' accept and dismiss 24, and those are the taps that miss when the phone is in one
 * hand. The rule is that only the *reserved* box grows — what is drawn stays the size it was
 * drawn, because the spec's anti-goal is a target that changes the look to buy its room.
 */
@RunWith(AndroidJUnit4::class)
class TouchTargetTest {

    @get:Rule
    val rule = createComposeRule()

    private val day: LocalDate = LocalDate.of(2026, 12, 1)
    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val ghost = Ghost("g1", "Gym", LocalDateTime.of(day, LocalTime.of(18, 0)), 90)

    private fun boundsOf(tag: String) =
        rule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /** Half a dp of slack: 48 dp of layout comes back as 47.999985 once it has been pixels. */
    private fun assertThumbWide(tag: String) {
        val b = boundsOf(tag)
        val least = 48.dp - 0.5.dp
        assertTrue(
            "$tag is " + (b.right - b.left) + " by " + (b.bottom - b.top),
            b.right - b.left >= least && b.bottom - b.top >= least,
        )
    }

    /** The helper itself: a 24 dp circle that answers a finger across 48. */
    @Test fun aSmallControlKeepsItsPaintAndGainsItsRoom() {
        rule.setContent {
            DoDayTheme {
                Box(
                    modifier = Modifier
                        .testTag("reserved")
                        .touchTarget()
                        .clickable {},
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    Box(modifier = Modifier.testTag("drawn").size(24.dp))
                }
            }
        }

        assertThumbWide("reserved")
        val drawn = boundsOf("drawn")
        assertTrue(
            "the paint grew to " + (drawn.right - drawn.left),
            (drawn.right - drawn.left - 24.dp).value.let { it > -1f && it < 1f },
        )
    }

    /** And a phone set to smaller text does not shrink it. Review Focus 5. */
    @Test fun aSmallerFontDoesNotShrinkIt() {
        rule.setContent {
            DoDayTheme {
                val real = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(real.density, 0.85f)) {
                    Box(modifier = Modifier.testTag("reserved").touchTarget().clickable {})
                }
            }
        }

        assertThumbWide("reserved")
    }

    @Test fun plansArrowsAreThumbWide() {
        rule.setContent {
            DoDayTheme {
                PlanScreen(
                    day = day,
                    instances = emptyList(),
                    choices = CalendarChoices.none,
                    goals = emptyList(),
                    items = listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)),
                    now = LocalDateTime.of(day.minusDays(1), LocalTime.NOON),
                    window = FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0)),
                    onDayChange = {},
                )
            }
        }

        assertThumbWide("plan-back")
        assertThumbWide("plan-forward")
    }

    @Test fun aGhostsAnswersAreThumbWideInAgenda() {
        rule.setContent { DoDayTheme { GhostRow(ghost = ghost, onAccept = {}, onDismiss = {}) } }

        assertThumbWide("agenda-ghost-accept-g1")
        assertThumbWide("agenda-ghost-dismiss-g1")
    }

    /**
     * And in Den, where they sit inside a capsule as tall as the thing is long.
     *
     * Ninety minutes on Den's grid is 96 dp, which has the room. A ghost shorter than that is
     * held to its own capsule rather than growing out of it — the capsule is the thing that says
     * when, and a button hanging past it would point at the wrong hour.
     */
    /**
     * The room grows; the paint does not. The spec's own anti-goal.
     *
     * These four were applied by replacing a `size` rather than nesting inside it, so what grew
     * was the circle and the glyph: Agenda's settings circle 44 to 48, the detail screen's back
     * the same, and the chevrons on Týden and Měsíc from a 24 dp vector to 32 because an `Icon`
     * scales to the room it is given. A third larger, with a comment on each line claiming the
     * opposite. One shell, four controls, because rendering four screens on their own is more
     * scaffolding than the thing being checked.
     */
    @Test fun theControlsThatGrewKeepTheirPaint() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(emptyList()),
                    settings = FakeSettings(CalendarSettings()),
                )
            }
        }
        rule.waitForIdle()

        // Agenda, where the shell opens: the circle behind the cog keeps its 44 dp.
        assertThumbWide("agenda-settings")
        assertDrawnAt("agenda-settings-face", 44.dp)

        // Týden and Měsíc, whose chevrons are a bare 24 dp vector.
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("level-TYDEN").performClick()
        rule.waitForIdle()
        assertThumbWide("week-back")
        assertDrawnAt("week-back-face", 24.dp)

        rule.onNodeWithTag("level-MESIC").performClick()
        rule.waitForIdle()
        assertThumbWide("month-back")
        assertDrawnAt("month-back-face", 24.dp)
    }

    /**
     * The Inbox, Nastavení and the detail screen, which the first sweep never reached.
     *
     * The spec listed the Inbox's accept chips and goal rows as part of the work and the roadmap
     * row rewritten this phase promises every control, so stopping at eleven was the promise
     * outrunning the sweep. These are the taps left: a goal's slot chip and its Upravit and Smazat
     * words, a captured line's Smazat, Nastavení's Rutina chip and its colour swatches, and the
     * detail screen's own two words.
     */
    @Test fun theInboxAndSettingsAreThumbWideToo() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(FakeEventSource(emptyList(), listOf(mine))),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(
                        listOf(InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)),
                        listOf(Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)),
                    ),
                    // Ticked and set up, so Nastaveni draws the Rutina chip the row only has
                    // when the calendar is on.
                    settings = FakeSettings(
                        CalendarSettings(
                            calendarChoices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                            calendarsConfigured = true,
                        ),
                    ),
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("tab-INBOX").performClick()
        rule.waitForIdle()
        assertThumbWide("inbox-delete-a")
        rule.onNodeWithTag("goal-g1").performClick()
        rule.waitForIdle()
        assertThumbWide("goal-edit-g1")
        assertThumbWide("goal-delete-g1")

        rule.onNodeWithTag("tab-AGENDA").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("agenda-settings").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("calendar-routine-2").performScrollTo()
        assertThumbWide("calendar-routine-2")
        assertThumbWide("calendar-color-2")
        rule.onNodeWithTag("calendar-color-2").performClick()
        rule.waitForIdle()
        assertThumbWide("color-WORK")
    }

    /**
     * The resize handle: as wide as it can be without taking the capsule's middle.
     *
     * The one piece of genuinely new geometry in the sweep, and the one that already broke
     * something: at half the capsule its top edge landed exactly on the middle of a ninety-minute
     * event, so a drag from the middle resized instead of moving — ninety minutes came out a
     * hundred and ninety-five. A third keeps the centre on the move side whatever the length,
     * which is the invariant this pins rather than the number.
     */
    @Test fun theHandleNeverTakesTheCapsulesMiddle() {
        rule.setContent {
            DoDayTheme {
                DoDayApp(
                    permission = CalendarPermissionState(granted = true, request = {}),
                    store = CalendarStore(
                        FakeEventSource(
                            listOf(
                                hourLong(1, LocalTime.of(9, 0), LocalTime.of(11, 0)),
                                hourLong(2, LocalTime.of(14, 0), LocalTime.of(14, 20)),
                            ),
                            listOf(mine),
                        ),
                    ),
                    writer = FakeEventWriter(),
                    choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                    inbox = FakeInbox(emptyList()),
                    settings = FakeSettings(CalendarSettings()),
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()

        // Two hours: 128 dp of capsule, so a third of it is 42.7 and the middle is clear.
        rule.onNodeWithTag("capsule-1").performScrollTo()
        rule.waitForIdle()
        val tall = boundsOf("capsule-1")
        val itsHandle = boundsOf("resize-1")
        val middle = tall.top + (tall.bottom - tall.top) / 2
        assertTrue(
            "the handle starts at " + itsHandle.top + " and the middle is at " + middle,
            itsHandle.top > middle,
        )
        assertTrue(
            "the handle is " + (itsHandle.bottom - itsHandle.top),
            itsHandle.bottom - itsHandle.top <= 48.dp + 0.5.dp,
        )

        // Twenty minutes: 21 dp of capsule, which cannot spare a third of anything. It keeps the
        // 14 dp strip it has had since Phase 3 — covering its own middle, as it always did — and
        // the editor is how a short event's end gets changed. Not a regression: the floor under
        // the handle is what stops this one shrinking to seven.
        rule.onNodeWithTag("capsule-2").performScrollTo()
        rule.waitForIdle()
        val short = boundsOf("capsule-2")
        val itsStrip = boundsOf("resize-2")
        assertTrue(
            "the strip is " + (itsStrip.bottom - itsStrip.top),
            (itsStrip.bottom - itsStrip.top - 14.dp).value.let { it > -1f && it < 1f },
        )
        assertTrue(
            "the strip is taller than its capsule",
            itsStrip.bottom - itsStrip.top <= short.bottom - short.top + 0.5.dp,
        )
    }

    /** An event of a known length on today, so a capsule's height is arithmetic. */
    private fun hourLong(id: Long, from: LocalTime, to: LocalTime) = EventInstance(
        eventId = id,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(LocalDate.now(), from),
        end = LocalDateTime.of(LocalDate.now(), to),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(LocalDate.now(), from)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    /** What is drawn inside a reserved box, which must be the size it always was. */
    private fun assertDrawnAt(tag: String, size: Dp) {
        val b = boundsOf(tag)
        assertTrue(
            "$tag is drawn " + (b.right - b.left) + " by " + (b.bottom - b.top) + ", not $size",
            (b.right - b.left - size).value.let { it > -1f && it < 1f } &&
                (b.bottom - b.top - size).value.let { it > -1f && it < 1f },
        )
    }

    @Test fun aGhostsAnswersAreThumbWideInDen() {
        rule.setContent {
            DoDayTheme {
                Box(modifier = Modifier.size(300.dp, 96.dp)) {
                    GhostCapsule(ghost = ghost, onAccept = {}, onDismiss = {})
                }
            }
        }

        assertThumbWide("ghost-accept-g1")
        assertThumbWide("ghost-dismiss-g1")
    }

}
