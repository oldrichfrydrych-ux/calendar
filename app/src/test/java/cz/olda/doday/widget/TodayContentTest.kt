package cz.olda.doday.widget

import cz.olda.doday.data.CalendarChoice
import cz.olda.doday.data.CalendarChoices
import cz.olda.doday.data.EventInstance
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeMinutesOn
import cz.olda.doday.ui.icon.EventIcon
import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * What Dnes says, decided without a phone.
 *
 * The bar is the part worth testing hardest: it is drawn across Olda's own free window, so
 * every fraction in it depends on a setting, and a bar that quietly assumed 6–22 would be wrong
 * on his phone in a way no screenshot would show.
 */
class TodayContentTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 3)
    private val choices = CalendarChoices(
        listOf(CalendarChoice(2, CalendarColor.WORK), CalendarChoice(3, CalendarColor.PERSONAL)),
    )

    private var ids = 0L

    private fun event(
        from: LocalTime,
        to: LocalTime,
        title: String = "Porada",
        day: LocalDate = today,
        allDay: Boolean = false,
        calendarId: Long = 2,
    ): EventInstance {
        val start = LocalDateTime.of(day, from)
        return EventInstance(
            eventId = ++ids,
            calendarId = calendarId,
            title = title,
            location = null,
            description = null,
            allDay = allDay,
            start = start,
            end = LocalDateTime.of(if (to > from) day else day.plusDays(1), to),
            color = 0,
            recurring = false,
            beginMillis = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
    }

    private fun content(
        vararg events: EventInstance,
        at: LocalTime = LocalTime.of(9, 0),
        window: FreeWindow = FreeWindow.Default,
    ) = todayContent(
        WidgetData(events.toList(), choices, emptyList(), window, dark = false),
        now = LocalDateTime.of(today, at),
    )

    /** Review Focus 2: his window, not a fixed 6–22. */
    @Test fun theBarIsDrawnAcrossHisOwnWindow() {
        val window = FreeWindow(LocalTime.of(5, 0), LocalTime.of(23, 0))

        val bar = content(event(LocalTime.of(8, 0), LocalTime.of(9, 0)), window = window)
            .segments.single()

        // Eighteen hours of window; eight o'clock is three of them in.
        assertEquals(3f / 18f, bar.fromFraction, 0.0001f)
        assertEquals(4f / 18f, bar.toFraction, 0.0001f)
    }

    @Test fun aDefaultWindowGivesTheDefaultFractions() {
        val bar = content(event(LocalTime.of(10, 0), LocalTime.of(11, 0))).segments.single()

        assertEquals(4f / 16f, bar.fromFraction, 0.0001f)
        assertEquals(5f / 16f, bar.toFraction, 0.0001f)
    }

    @Test fun anEventOutsideTheWindowIsNotASegment() {
        val before = event(LocalTime.of(4, 0), LocalTime.of(5, 0), "Brzy")
        val after = event(LocalTime.of(22, 30), LocalTime.of(23, 30), "Pozdě")

        assertTrue(content(before, after, at = LocalTime.of(3, 0)).segments.isEmpty())
    }

    /** An event that straddles the edge is drawn up to the edge and no further. */
    @Test fun anEventRunningPastTheWindowIsClipped() {
        val bar = content(event(LocalTime.of(21, 0), LocalTime.of(23, 0))).segments.single()

        assertEquals(15f / 16f, bar.fromFraction, 0.0001f)
        assertEquals(1f, bar.toFraction, 0.0001f)
    }

    @Test fun theGonePartGrowsWithTheClock() {
        assertEquals(0f, content(at = LocalTime.of(5, 0)).goneFraction, 0.0001f)
        assertEquals(4f / 16f, content(at = LocalTime.of(10, 0)).goneFraction, 0.0001f)
        assertEquals(1f, content(at = LocalTime.of(23, 0)).goneFraction, 0.0001f)
    }

    @Test fun nowInsideTheWindowHasATick() {
        assertEquals(4f / 16f, content(at = LocalTime.of(10, 0)).nowFraction!!, 0.0001f)
    }

    @Test fun nowOutsideTheWindowHasNoTick() {
        val window = FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0))

        assertNull(content(at = LocalTime.of(23, 30), window = window).nowFraction)
        assertNull(content(at = LocalTime.of(5, 30), window = window).nowFraction)
    }

    /** Review Focus 3: a holiday is in the count, and in neither the bar nor the capsules. */
    @Test fun allDayEventsCountInTheSubtitleButNotTheBar() {
        val holiday = event(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT, "Svátek", allDay = true)
        val porada = event(LocalTime.of(10, 0), LocalTime.of(11, 0))

        val content = content(holiday, porada)

        assertEquals(2, content.monthAndCount.second)
        assertEquals(1, content.segments.size)
        assertEquals(1, content.capsules.size)
    }

    @Test fun freeHoursMatchAgendasOwnRounding() {
        val events = listOf(event(LocalTime.of(10, 0), LocalTime.of(11, 30)))
        val now = LocalDateTime.of(today, LocalTime.of(9, 0))

        val content = todayContent(
            WidgetData(events, choices, emptyList(), FreeWindow.Default, dark = false),
            now,
        )

        assertEquals(
            freeMinutesOn(today, events, choices, now, FreeWindow.Default) / 60,
            content.freeHours,
        )
    }

    @Test fun theTwoCapsulesAreTheNextTwoThatHaveNotEnded() {
        val over = event(LocalTime.of(7, 0), LocalTime.of(8, 0), "Skončila")
        val running = event(LocalTime.of(8, 30), LocalTime.of(9, 30), "Běží")
        val later = event(LocalTime.of(13, 0), LocalTime.of(14, 0), "Později")
        val latest = event(LocalTime.of(16, 0), LocalTime.of(17, 0), "Nejpozději")

        val titles = content(over, running, later, latest).capsules.map { it.title }

        assertEquals(listOf("Běží", "Později"), titles)
    }

    /** Review Focus 4: one left today, and the other half is tomorrow's first. */
    @Test fun withOneLeftTheOtherHalfIsTomorrowsFirst() {
        val last = event(LocalTime.of(13, 0), LocalTime.of(14, 0), "Poslední")
        val tomorrowFirst = event(LocalTime.of(8, 0), LocalTime.of(9, 0), "Ráno", day = today.plusDays(1))
        val tomorrowSecond = event(LocalTime.of(15, 0), LocalTime.of(16, 0), "Odpoledne", day = today.plusDays(1))

        val capsules = content(last, tomorrowFirst, tomorrowSecond).capsules

        assertEquals(listOf("Poslední", "Ráno"), capsules.map { it.title })
        assertEquals(listOf(false, true), capsules.map { it.tomorrow })
    }

    @Test fun withNothingLeftTodayBothHalvesDoNotBecomeTomorrow() {
        val tomorrowFirst = event(LocalTime.of(8, 0), LocalTime.of(9, 0), "Ráno", day = today.plusDays(1))
        val tomorrowSecond = event(LocalTime.of(15, 0), LocalTime.of(16, 0), "Odpoledne", day = today.plusDays(1))

        val capsules = content(tomorrowFirst, tomorrowSecond, at = LocalTime.of(20, 0)).capsules

        assertEquals(listOf("Ráno"), capsules.map { it.title })
    }

    @Test fun withNothingTomorrowEitherItSaysTheRestOfTheDayIsFree() {
        val content = content(at = LocalTime.of(20, 0))

        assertTrue(content.capsules.isEmpty())
        assertEquals(REST_OF_DAY_FREE, content.emptyLabel)
    }

    @Test fun withBothHalvesFullThereIsNoEmptyLabel() {
        val one = event(LocalTime.of(13, 0), LocalTime.of(14, 0), "Jedna")
        val two = event(LocalTime.of(16, 0), LocalTime.of(17, 0), "Dvě")

        assertNull(content(one, two).emptyLabel)
    }

    @Test fun fourHourLabelsAcrossAnyWindow() {
        assertEquals(listOf(6, 11, 17, 22), content().hourLabels)
        assertEquals(
            listOf(5, 11, 17, 23),
            content(window = FreeWindow(LocalTime.of(5, 0), LocalTime.of(23, 0))).hourLabels,
        )
        assertEquals(
            listOf(8, 10, 12, 14),
            content(window = FreeWindow(LocalTime.of(8, 0), LocalTime.of(14, 0))).hourLabels,
        )
    }

    @Test fun theDayAndItsMonthAreNamedInCzech() {
        val content = content()

        assertEquals(3, content.dayNumber)
        assertEquals("Čtvrtek", content.weekday)
        assertEquals("prosinec", content.monthAndCount.first)
    }

    /** A capsule carries the numbers; the provider turns them into Czech from strings.xml. */
    @Test fun aCapsuleCarriesItsTimesItsColourAndWhatTheTapNeeds() {
        val porada = event(LocalTime.of(9, 25), LocalTime.of(10, 0), "Posilovna", calendarId = 3)

        val capsule = content(porada, at = LocalTime.of(9, 0)).capsules.single()

        assertEquals(LocalDateTime.of(today, LocalTime.of(9, 25)), capsule.start)
        assertEquals(LocalDateTime.of(today, LocalTime.of(10, 0)), capsule.end)
        assertEquals(25, capsule.soonMinutes)
        assertEquals(CalendarColor.PERSONAL.name, capsule.calendar)
        assertEquals(EventIcon.SPORT, capsule.icon)
        assertEquals(porada.eventId, capsule.eventId)
        assertEquals(porada.beginMillis, capsule.beginMillis)
    }

    /** Past the hour there is nothing to count down to, so the provider draws a span instead. */
    @Test fun aCapsuleFurtherOffHasNoCountdown() {
        val later = event(LocalTime.of(13, 30), LocalTime.of(14, 15))

        assertNull(content(later).capsules.single().soonMinutes)
        assertNotNull(content(later).capsules.single().end)
    }

    /** Tomorrow's first is never "za 25 min": it is not today, whatever the clock says. */
    @Test fun tomorrowsCapsuleNeverCountsDown() {
        val tomorrowEarly = event(
            LocalTime.of(0, 15), LocalTime.of(1, 0), "Noční", day = today.plusDays(1),
        )

        val capsule = content(tomorrowEarly, at = LocalTime.of(23, 55)).capsules.single()

        assertTrue(capsule.tomorrow)
        assertNull(capsule.soonMinutes)
    }
}
