package cz.olda.doday.ui.shell

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.abs

/**
 * The bar has two geometries — one with labels and one without — and only the first is ever
 * looked at by eye. These measure the tabs as laid out, so the second cannot rot unnoticed.
 */
@RunWith(AndroidJUnit4::class)
class FloatingBarLayoutTest {

    /** These tests are about the shell, not about access; the gate is held open. */
    private val granted = CalendarPermissionState(granted = true, request = {})

    /** These tests are about the shell, not events: a fake store keeps them off the provider. */
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    private val calendarId = 2L
    private val choices = CalendarChoices(listOf(CalendarChoice(calendarId, CalendarColor.WORK)))

    /** Enough days with something on them that Agenda has somewhere to scroll. */
    private val busyStore = CalendarStore(
        FakeEventSource(
            events = (0L..20L).map { day ->
                val start = LocalDateTime.of(LocalDate.now().plusDays(day), LocalTime.of(9, 0))
                EventInstance(
                    eventId = day,
                    calendarId = calendarId,
                    title = "Událost $day",
                    location = null,
                    description = null,
                    allDay = false,
                    start = start,
                    end = start.plusHours(1),
                    color = 0,
                    recurring = false,
                    beginMillis = day,
                )
            },
            calendars = listOf(DeviceCalendar(calendarId, "Work", "a", "com.google", 0, true, true)),
        ),
    )

    @get:Rule
    val rule = createComposeRule()

    private fun shellAtTextScale(scale: Float) = rule.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density = density.density, fontScale = scale),
        ) {
            DoDayTheme { DoDayApp(permission = granted, store = emptyStore) }
        }
    }

    private fun tabWidths(): List<Dp> = Destination.entries.map {
        val bounds = rule.onNodeWithTag("tab-" + it.name).getUnclippedBoundsInRoot()
        bounds.right - bounds.left
    }

    @Test fun atNormalTextTheChosenTabIsWiderThanTheRest() {
        shellAtTextScale(1f)

        val widths = tabWidths()
        val chosen = widths[Destination.entries.indexOf(Destination.AGENDA)]
        val others = widths.filterIndexed { i, _ -> i != Destination.entries.indexOf(Destination.AGENDA) }

        assertTrue(
            "the chosen tab is $chosen, no wider than the others at $others",
            others.all { chosen > it },
        )
        assertTrue("the unchosen tabs differ from each other: $others", others.allAlike())
    }

    /**
     * Past the label cut-off the labels come off and the four tabs go back to equal shares. If
     * they did not, the chosen tab would still be reserving room for a word it no longer draws.
     */
    @Test fun atLargeTextEveryTabIsTheSameWidth() {
        shellAtTextScale(2f)

        val widths = tabWidths()

        assertTrue("tabs are not equal shares at double text size: $widths", widths.allAlike())
    }

    /**
     * Scrolling the day hands the bar's room back to the list, and coming back up returns it.
     *
     * Measured on the laid-out tabs rather than on the state behind them, because what is worth
     * protecting is that slimming ends in the same equal shares as the large-text path — not
     * that a boolean flipped.
     */
    @Test fun scrollingDownSlimsTheBarAndScrollingUpRestoresIt() {
        rule.setContent { DoDayTheme { DoDayApp(permission = granted, store = busyStore, choices = choices) } }
        rule.waitForIdle()

        rule.onNodeWithTag("screen-AGENDA").performTouchInput { swipeUp() }
        rule.waitForIdle()
        assertTrue("the tabs are not equal shares after scrolling down: ${tabWidths()}", tabWidths().allAlike())

        rule.onNodeWithTag("screen-AGENDA").performTouchInput { swipeDown() }
        rule.waitForIdle()
        val widths = tabWidths()
        val chosenIndex = Destination.entries.indexOf(Destination.AGENDA)
        assertTrue(
            "the chosen tab did not get its label back: $widths",
            widths.filterIndexed { i, _ -> i != chosenIndex }.all { widths[chosenIndex] > it },
        )
    }

    /**
     * The chosen tab's icon is the filled one, which is Material's own way of saying "here".
     *
     * Until now selection lived entirely in the pill behind the icon: take the pill away — at
     * large text, mid-slide, in a screenshot — and the four icons were identical.
     */
    @Test fun theChosenTabWearsTheFilledIcon() {
        shellAtTextScale(1f)

        rule.onNodeWithTag("tab-CALENDAR").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("icon-CALENDAR-filled", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("icon-CALENDAR-outlined", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun anUnchosenTabWearsTheOutlinedIcon() {
        shellAtTextScale(1f)

        rule.onNodeWithTag("icon-PLAN-outlined", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("icon-PLAN-filled", useUnmergedTree = true).assertDoesNotExist()
    }

    /**
     * Two vectors per tab, and still one thing to a screen reader.
     *
     * Asserting the tab's own description is *exactly* the Czech label, rather than that the
     * icon tags are missing from the merged tree: `selectable` merges its descendants anyway,
     * so the absence of those tags proves nothing about what TalkBack would say. This fails the
     * moment either icon contributes a description of its own.
     */
    @Test fun theTabSaysOnlyItsLabelToTalkBack() {
        val label = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(Destination.AGENDA.labelRes)
        shellAtTextScale(1f)

        rule.onNodeWithTag("tab-AGENDA").assertContentDescriptionEquals(label)
    }

    /**
     * The anti-goal, at the one place the arithmetic cannot defend: the wiring.
     *
     * `TabIconMotionTest` proves the four movements differ as functions. Nothing proved that
     * the four tabs are actually wired to four different ones — point them all at one and the
     * whole branch's tests still passed, with "four icons doing the same shrug" shipped.
     */
    @Test fun everyTabHasAMovementOfItsOwn() {
        assertEquals(
            Destination.entries.size,
            Destination.entries.map { it.flourish }.distinct().size,
        )
    }

    /** Rounding to whole pixels can leave neighbouring tabs a hair apart. */
    private fun List<Dp>.allAlike(): Boolean =
        all { abs((it - first()).value) < 1f }
}
