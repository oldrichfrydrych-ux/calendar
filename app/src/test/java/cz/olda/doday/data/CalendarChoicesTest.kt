package cz.olda.doday.data

import cz.olda.doday.ui.theme.CalendarColor
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Which calendars Do-day shows, and in which of the seven colours.
 *
 * An allow-list, not an exclusion list: Olda's phone carries fourteen calendars, four of them
 * overlapping holiday calendars that Google adds and removes on its own. Anything Do-day has
 * not been told to show stays out of his day.
 */
class CalendarChoicesTest {

    /** Stands in for Olda's phone: the six he wants, plus the eight he does not. */
    private val phone = listOf(
        calendar(0, "local account", "LOCAL"),
        calendar(1, "České státní svátky"),
        calendar(2, "oldassss@gmail.com"),
        calendar(3, "oldassss@gmail.com", visible = false),
        calendar(4, "Křesťanské svátky"),
        calendar(5, "oldrich.frydrych@gmail.com"),
        calendar(6, "cizikova.viki@gmail.com"),
        calendar(7, "Our calendar - 💖"),
        calendar(8, "TickTick", "LOCAL"),
        calendar(9, "Holidays in Czechia"),
        calendar(10, "Holidays in Czechia", visible = false),
        calendar(11, "Holidays in Czechia"),
        calendar(12, "VŠFS - rozvrh"),
        calendar(13, "Nový optimální týden"),
    )

    private fun calendar(
        id: Long,
        name: String,
        accountType: String = "com.google",
        visible: Boolean = true,
    ) = DeviceCalendar(
        id = id,
        name = name,
        account = name,
        accountType = accountType,
        color = 0xFF888888.toInt(),
        writable = true,
        visible = visible,
    )

    @Test fun seedingShowsExactlyTheSixOldaAskedFor() {
        val seeded = seedChoices(phone)

        assertEquals(
            listOf(2L, 5L, 6L, 7L, 12L, 13L),
            seeded.shown.map { it.calendarId }.sorted(),
        )
    }

    @Test fun seedingGivesEachCalendarItsColour() {
        val seeded = seedChoices(phone)

        assertEquals(CalendarColor.WORK, seeded.colorFor(2))
        assertEquals(CalendarColor.PERSONAL, seeded.colorFor(5))
        assertEquals(CalendarColor.HOME, seeded.colorFor(6))
        assertEquals(CalendarColor.FAMILY, seeded.colorFor(7))
        assertEquals(CalendarColor.STUDY, seeded.colorFor(12))
        assertEquals(CalendarColor.TASKS, seeded.colorFor(13))
    }

    /** The four holiday calendars and TickTick are the whole reason this is an allow-list. */
    @Test fun seedingLeavesOutHolidaysAndTickTick() {
        val seeded = seedChoices(phone)

        for (id in listOf(0L, 1L, 4L, 8L, 9L, 10L, 11L)) {
            assertFalse(seeded.shows(id), "calendar $id should not be shown")
            assertNull(seeded.colorFor(id), "calendar $id should have no colour")
        }
    }

    @Test fun seedingIgnoresCase() {
        val seeded = seedChoices(listOf(calendar(99, "VŠFS - ROZVRH")))

        assertTrue(seeded.shows(99))
        assertEquals(CalendarColor.STUDY, seeded.colorFor(99))
    }

    /** Every calendar colour's own strong value has to come back as itself. */
    @Test fun nearestColourRecognisesTheSevenThemselves() {
        for (color in CalendarColor.entries) {
            assertEquals(
                color,
                nearestColor(color.lightStrong),
                "${color.name}'s own strong colour did not map to itself",
            )
        }
    }

    @Test fun reseedingLeavesStoredChoicesAloneWhileTheyStillMatch() {
        val stored = CalendarChoices(listOf(CalendarChoice(5, CalendarColor.MONEY)))

        assertEquals(stored, reseedIfStale(stored, phone))
    }

    /** Removing and re-adding a Google account renumbers every calendar. */
    @Test fun reseedingStartsOverWhenNoStoredCalendarIsLeft() {
        val stored = CalendarChoices(listOf(CalendarChoice(900, CalendarColor.MONEY)))

        assertEquals(seedChoices(phone), reseedIfStale(stored, phone))
    }

    @Test fun storedChoicesSurviveARoundTrip() {
        val choices = seedChoices(phone)

        assertEquals(choices, parseChoices(serializeChoices(choices)))
    }

    @Test fun junkInTheStoredStringIsDroppedRatherThanThrowing() {
        val parsed = parseChoices("2:WORK;nonsense;5:NOT_A_COLOUR;;7:FAMILY")

        assertEquals(listOf(2L, 7L), parsed.shown.map { it.calendarId })
        assertEquals(CalendarColor.WORK, parsed.colorFor(2))
        assertEquals(CalendarColor.FAMILY, parsed.colorFor(7))
    }

    @Test fun anEmptyStringIsNoCalendarsRatherThanAnError() {
        assertEquals(CalendarChoices(emptyList()), parseChoices(""))
    }

    /** Which calendars are routine is what decides whether a day counts as free. */
    @Test fun aRoutineTickSurvivesStorage() {
        val choices = CalendarChoices(
            listOf(
                CalendarChoice(36, CalendarColor.TASKS, routine = true),
                CalendarChoice(15, CalendarColor.PERSONAL),
            ),
        )

        assertEquals(choices, parseChoices(serializeChoices(choices)))
    }

    /**
     * The exact shape on Olda's phone today. Phase 1 wrote `id:COLOUR` and those strings are
     * stored now; reading them must not fail, and must not quietly make anything routine.
     */
    @Test fun settingsWrittenBeforeTheTickExistedStillRead() {
        val parsed = parseChoices("15:PERSONAL;6:WORK")

        assertEquals(listOf(15L, 6L), parsed.shown.map { it.calendarId })
        assertEquals(false, parsed.isRoutineCalendar(15))
        assertEquals(false, parsed.isRoutineCalendar(6))
    }

    @Test fun anUntickedCalendarIsNotRoutine() {
        val choices = CalendarChoices(listOf(CalendarChoice(36, CalendarColor.TASKS, routine = true)))

        assertEquals(false, choices.isRoutineCalendar(99))
    }
}
