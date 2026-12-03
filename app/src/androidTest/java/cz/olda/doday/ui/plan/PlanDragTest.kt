package cz.olda.doday.ui.plan

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.DeviceCalendar
import cz.olda.doday.data.EventInstance
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.data.FakeEventWriter
import cz.olda.doday.data.CalendarSettings
import cz.olda.doday.data.FakeInbox
import cz.olda.doday.ui.motion.Feel
import cz.olda.doday.data.FakeSettings
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.ui.shell.DoDayApp
import cz.olda.doday.ui.theme.CalendarColor
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Picking a chip up and carrying it over the day.
 *
 * The gesture Phase 3 built for the + , pointed at the store instead: a long press lifts, a
 * ghost sits under the finger, the quarter-hour steps tick, and a stretch that cannot hold what
 * is in the air says so before he lets go. Nothing is written here — that is the next task — so
 * what these pin is the answering, not the writing.
 */
@RunWith(AndroidJUnit4::class)
class PlanDragTest {

    @get:Rule
    val rule = createComposeRule()

    private val mine = DeviceCalendar(2, "Olda", "olda@gmail.com", "com.google", 0, true, true)
    private val today: LocalDate = LocalDate.now()
    private val tomorrow: LocalDate = today.plusDays(1)

    /**
     * Counts the ticks the gesture asks for, and does nothing to the phone.
     *
     * The ticks and not every feeling: a drop that lands writes the event, and a write asks for
     * `Feel.Done` as well. Counting the total made "one tick per quarter-hour" depend on whether
     * the gesture ended in a write, which is a different question.
     */
    private class Ticks : HapticFeedback {
        var count = 0
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            if (hapticFeedbackType == Feel.Tick.type()) count++
        }
    }

    private lateinit var writer: FakeEventWriter

    private var ids = 0L

    private fun event(day: LocalDate, from: LocalTime, to: LocalTime) = EventInstance(
        eventId = ++ids,
        calendarId = 2,
        title = "Porada",
        location = null,
        description = null,
        allDay = false,
        start = LocalDateTime.of(day, from),
        end = LocalDateTime.of(day, to),
        color = 0,
        recurring = false,
        beginMillis = LocalDateTime.of(day, from)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    private fun shell(
        items: List<InboxItem>,
        events: List<EventInstance> = emptyList(),
        /** Reach Plán from Kalendář, which is where the two screens fight over the drop slot. */
        viaCalendar: Boolean = false,
        /** Walk to tomorrow, so the whole window is ahead of the clock. */
        goTomorrow: Boolean = true,
    ): Ticks {
        val ticks = Ticks()
        writer = FakeEventWriter()
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides ticks) {
                DoDayTheme {
                    DoDayApp(
                        permission = CalendarPermissionState(granted = true, request = {}),
                        store = CalendarStore(FakeEventSource(events, listOf(mine))),
                        writer = writer,
                        choices = CalendarChoices(listOf(CalendarChoice(2, CalendarColor.WORK))),
                        inbox = FakeInbox(items),
                        // Its own settings: without them these read the phone's real store,
                        // so the free window was whatever another test last left there.
                        settings = FakeSettings(CalendarSettings(planCalendarId = 2L)),
                        // Nine in the morning, so the whole window is still ahead and this measures the
                        // drag rather than the hour the run happens at.
                        clock = mutableStateOf(LocalDate.now().atTime(9, 0)),
                    )
                }
            }
        }
        if (viaCalendar) {
            rule.onNodeWithTag("tab-CALENDAR").performClick()
            rule.waitForIdle()
        }
        rule.onNodeWithTag("tab-PLAN").performClick()
        rule.waitForIdle()
        // Tomorrow, so the whole window is still ahead whatever time the test runs at. The
        // tab-switch test needs the day left alone, since an arrow tap re-registers the slot
        // and hides the very thing it is looking for.
        if (goTomorrow) {
            rule.onNodeWithTag("plan-forward").performClick()
            rule.waitForIdle()
        }
        return ticks
    }

    private fun centreOf(tag: String): Offset {
        val b = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        return Offset(((b.left + b.right) / 2).value, ((b.top + b.bottom) / 2).value)
    }

    private val zubar = InboxItem(id = "a", title = "Zubař", lengthMinutes = 60)

    @Test fun aLiftedChipFollowsTheFinger() {
        shell(listOf(zubar))
        val from = centreOf("plan-chip-a")
        val to = centreOf("plan-gap-360")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()

        rule.onNodeWithTag("plan-ghost").assertExists()
    }

    /**
     * The ghost is the slot, not the finger.
     *
     * Its height is the hour an hour-long thing would really take on this day's grid — which is
     * only true if the drop was understood. Refused, the ghost falls back to following the
     * finger at its own fixed size, and that is what this tells apart. The position itself is
     * not asserted: the ghost lives in the shell's overlay, whose frame is not the grid's.
     */
    @Test fun theGhostTakesTheShapeOfTheSlot() {
        shell(listOf(zubar))
        val from = centreOf("plan-chip-a")
        val six = rule.onNodeWithTag("plan-hour-6").getUnclippedBoundsInRoot().top
        val seven = rule.onNodeWithTag("plan-hour-7").getUnclippedBoundsInRoot().top
        val to = centreOf("plan-gap-360")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()

        val ghost = rule.onNodeWithTag("plan-ghost").getUnclippedBoundsInRoot()
        val tall = ghost.bottom - ghost.top
        val hour = seven - six
        assertTrue(
            "an hour is $hour but the ghost was $tall",
            (tall - hour).value.let { it > -2f && it < 2f },
        )
    }

    /** A stretch too short for what is in the air says so before he lets go. */
    @Test fun aStretchThatCannotHoldItDims() {
        // Tomorrow with only a forty-minute hole left in the morning before a long meeting.
        val events = listOf(
            event(tomorrow, LocalTime.of(6, 40), LocalTime.of(22, 0)),
        )
        shell(listOf(InboxItem(id = "a", title = "Pneumatiky", lengthMinutes = 90)), events)
        val from = centreOf("plan-chip-a")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(-40.dp.toPx(), 0f))
        }
        rule.waitForIdle()

        rule.onNodeWithTag("plan-gap-dim-360").assertExists()
    }

    @Test fun lettingGoOffTheTimelineTakesTheGhostAway() {
        shell(listOf(zubar))
        val from = centreOf("plan-chip-a")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(0f, 10.dp.toPx()))
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("plan-ghost").assertDoesNotExist()
    }

    /** Phase 3 learned this twice: Compose reports a long press released in place as an end. */
    @Test fun aLongPressReleasedWithoutMovingTakesTheGhostAway() {
        shell(listOf(zubar))
        val from = centreOf("plan-chip-a")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            up()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("plan-ghost").assertDoesNotExist()
        // And wrote nothing. The chip is clickable since Phase 7, and the carry sits inside
        // that clickable: a long press released in place must not arrive as a tap.
        assertEquals(0, writer.saved.size)
    }

    /** A quick-add line can capture "na 20 h". It must light nothing up, not refuse on release. */
    @Test fun aThingLongerThanTheWholeWindowLightsNothingUp() {
        shell(listOf(InboxItem(id = "a", title = "Stěhování", lengthMinutes = 1200)))
        val from = centreOf("plan-chip-a")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(-40.dp.toPx(), 0f))
        }
        rule.waitForIdle()

        rule.onNodeWithTag("plan-gap-dim-360").assertExists()
    }

    /**
     * The first drag after a tab switch must work.
     *
     * Plán and Den both register with the shell's one DropTarget, and both used the date they
     * are showing as the key. Two screens are composed at once while a tab change crossfades,
     * so the one leaving cleared the slot its successor had just taken — and the drop this
     * whole phase exists for did nothing, with no sign of why.
     */
    @Test fun aDragWorksOnTheFirstTryAfterATabSwitch() {
        // Today, booked solid until half past eight in the evening, so the one free stretch
        // has a known start whatever hour the test runs at.
        shell(
            listOf(zubar),
            emptyList(),
            viaCalendar = true,
        )
        val from = centreOf("plan-chip-a")
        val to = centreOf("plan-gap-360")

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()

        // A ghost the size of the slot means the timeline answered; the fallback is the
        // finger's own fixed size.
        val ghost = rule.onNodeWithTag("plan-ghost").getUnclippedBoundsInRoot()
        val six = rule.onNodeWithTag("plan-hour-6").getUnclippedBoundsInRoot().top
        val seven = rule.onNodeWithTag("plan-hour-7").getUnclippedBoundsInRoot().top
        val tall = ghost.bottom - ghost.top
        assertTrue(
            "an hour is " + (seven - six) + " but the ghost was " + tall,
            (tall - (seven - six)).value.let { it > -2f && it < 2f },
        )
    }

    /** The Motion table asks for a lift that is felt as well as seen. */
    @Test fun liftingAChipIsFelt() {
        val ticks = shell(listOf(zubar))
        val from = centreOf("plan-chip-a")

        // Lifted and moved a little, but still over the strip: nothing under it can be
        // dropped on, so any tick at all is the lift's own.
        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveBy(Offset(0f, 4.dp.toPx()))
        }
        rule.waitForIdle()

        assertTrue("the lift said nothing", ticks.count >= 1)
    }

    @Test fun draggingTicksOncePerQuarterHour() {
        val ticks = shell(listOf(zubar))
        val from = centreOf("plan-chip-a")
        val to = centreOf("plan-gap-360")
        // An hour is the distance between two hour labels, not the height of one of them.
        val six = rule.onNodeWithTag("plan-hour-6").getUnclippedBoundsInRoot().top
        val seven = rule.onNodeWithTag("plan-hour-7").getUnclippedBoundsInRoot().top
        val quarter = (seven - six) / 4

        rule.onRoot().performTouchInput {
            down(Offset(from.x.dp.toPx(), from.y.dp.toPx()))
            advanceEventTime(800)
            moveTo(Offset(to.x.dp.toPx(), to.y.dp.toPx()))
        }
        rule.waitForIdle()
        val landed = ticks.count

        rule.onRoot().performTouchInput {
            moveBy(Offset(0f, quarter.toPx()))
            moveBy(Offset(0f, quarter.toPx()))
            up()
        }
        rule.waitForIdle()

        assertTrue("landing on the day said nothing", landed >= 1)
        assertEquals(landed + 2, ticks.count)
    }

    /** Every `plan-gap-…` outline on screen, whatever minute it starts at. */
    private fun freeStretches() = rule.onAllNodes(
        SemanticsMatcher("a free stretch") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)
                ?.startsWith("plan-gap-") == true
        },
    ).fetchSemanticsNodes()

    /**
     * The first drag on the day Plán opens on.
     *
     * Every other test here walks to tomorrow first — which is exactly the arrow tap Olda found
     * he had to make before his first drag of a session would land. So the one case his hands
     * meet first was the one case nothing covered.
     *
     * Skipped when the clock leaves today no room: today's only free stretch is the one between
     * now and the end of his window.
     */
    @Test fun aDragWorksOnTheDayPlanOpensOn() {
        shell(listOf(InboxItem(id = "a", title = "Lékárna", lengthMinutes = 30)), goTomorrow = false)
        // Before anything is measured: a day with nothing free draws no timeline at all, so
        // there are no hour labels to measure an hour between. Late enough in the evening that
        // is every day, and this test is about the drag, not about the clock.
        assumeTrue("today is over", freeStretches().isNotEmpty())
        val hour = hourHeight()
        // Read once, into a rectangle of its own: a stretch's tag carries the minute it starts
        // at, so the clock ticking mid-test replaces the node and leaves a held one detached.
        val gap = freeStretches().map { it.boundsInRoot }.firstOrNull { it.height >= hour }
        assumeTrue("nothing free enough left today", gap != null)
        val chip = rule.onNodeWithTag("plan-chip-a").fetchSemanticsNode().boundsInRoot

        rule.onRoot().performTouchInput {
            down(chip.center)
            advanceEventTime(800)
            // A quarter of an hour in, so half an hour still has room to the stretch's end.
            moveTo(Offset(gap!!.center.x, gap.top + hour / 4))
        }
        rule.waitForIdle()

        val ghost = rule.onNodeWithTag("plan-ghost").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "half an hour is " + hour / 2 + " but the ghost was " + ghost.height +
                " chip=" + chip + " gap=" + gap + " asked=" + (gap!!.top + hour / 4) +
                " ghostAt=" + ghost,
            (ghost.height - hour / 2).let { it > -3f && it < 3f },
        )
    }

    /**
     * A stretch lit up as free takes it, wherever inside it he lets go.
     *
     * Ninety minutes free and an hour in the air: the outline stays lit, because the stretch
     * can hold the thing — and then its middle refused, because an hour begun in the middle
     * runs past the meeting at half past seven. The set of points the screen promises and the
     * set the drop accepts have to be the same set, or the promise is a lie told in dashes.
     */
    @Test fun theMiddleOfALitStretchTakesIt() {
        shell(listOf(zubar), listOf(event(tomorrow, LocalTime.of(7, 30), LocalTime.of(22, 0))))
        val hour = hourHeight()
        val gap = rule.onNodeWithTag("plan-gap-360").fetchSemanticsNode().boundsInRoot
        val chip = rule.onNodeWithTag("plan-chip-a").fetchSemanticsNode().boundsInRoot

        rule.onRoot().performTouchInput {
            down(chip.center)
            advanceEventTime(800)
            moveTo(gap.center)
        }
        rule.waitForIdle()

        assertAnHourTall(hour)
    }

    /**
     * And its very start, even when that start is not on a quarter.
     *
     * A stretch begins where the last event ended, and events end at 9:07. The quarter-hour
     * snap then rounds the top of the outline *backwards*, to nine o'clock, which is inside the
     * meeting — so the drop was refused on the one place in the stretch he is most likely to
     * aim at. Today every stretch starts off the quarter, because the first one starts at the
     * clock: this is that bug where a test can hold the minute still.
     */
    @Test fun theTopOfAStretchThatBeginsOffTheQuarterTakesIt() {
        shell(listOf(zubar), listOf(event(tomorrow, LocalTime.of(6, 0), LocalTime.of(9, 7))))
        val hour = hourHeight()
        val gap = rule.onNodeWithTag("plan-gap-547").fetchSemanticsNode().boundsInRoot
        val chip = rule.onNodeWithTag("plan-chip-a").fetchSemanticsNode().boundsInRoot

        rule.onRoot().performTouchInput {
            down(chip.center)
            advanceEventTime(800)
            moveTo(Offset(gap.center.x, gap.top + 1f))
        }
        rule.waitForIdle()

        assertAnHourTall(hour)
    }

    /** One hour on this day's grid, measured between two hour labels. */
    private fun hourHeight(): Float =
        rule.onNodeWithTag("plan-hour-7").fetchSemanticsNode().boundsInRoot.top -
            rule.onNodeWithTag("plan-hour-6").fetchSemanticsNode().boundsInRoot.top

    /**
     * The ghost is the slot, not the finger: an hour tall means the timeline answered, and the
     * fallback is the finger's own fixed size.
     */
    private fun assertAnHourTall(hour: Float) {
        val ghost = rule.onNodeWithTag("plan-ghost").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "an hour is " + hour + " but the ghost was " + ghost.height,
            (ghost.height - hour).let { it > -3f && it < 3f },
        )
    }
}
