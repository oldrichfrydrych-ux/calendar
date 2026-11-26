package cz.olda.doday.ui.format

import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.test.assertEquals

/**
 * Every date Olda reads is formatted here, and his phone is set to en-CZ: English language,
 * Czech region. So the default locale is set to US for the whole class — an implementation that
 * reaches for `Locale.getDefault()` has to fail here rather than pass on a Czech machine and
 * surprise him with "Monday 1 December" inside a Czech app.
 */
class DayFormatsTest {

    private lateinit var original: Locale

    @Before fun useAnEnglishDefault() {
        original = Locale.getDefault()
        Locale.setDefault(Locale.of("en", "US"))
    }

    @After fun restoreTheDefault() {
        Locale.setDefault(original)
    }

    @Test fun dayHeaderIsCzech() {
        assertEquals("úterý 1. prosince", DayFormats.dayHeader(LocalDate.of(2026, 12, 1)))
    }

    @Test fun weekdayShortIsCzech() {
        assertEquals("út", DayFormats.weekdayShort(LocalDate.of(2026, 12, 1)))
        // A Monday too, so the two-letter form is pinned for more than one day.
        assertEquals("po", DayFormats.weekdayShort(LocalDate.of(2026, 11, 30)))
    }

    @Test fun dayOfMonthHasNoLeadingZero() {
        assertEquals("1", DayFormats.dayOfMonth(LocalDate.of(2026, 12, 1)))
    }

    @Test fun timeIsTwentyFourHourAndPadded() {
        assertEquals("09:05", DayFormats.time(LocalTime.of(9, 5)))
    }

    @Test fun timeRangeUsesAnEnDashWithSpaces() {
        assertEquals("15:00 – 16:30", DayFormats.timeRange(LocalTime.of(15, 0), LocalTime.of(16, 30)))
    }

    @Test fun monthTitleIsCzech() {
        assertEquals("prosinec 2026", DayFormats.monthTitle(LocalDate.of(2026, 12, 1)))
    }

    @Test fun dayTitleIsTheWeekdayAndTheNumber() {
        assertEquals("Úterý 1.", DayFormats.dayTitle(LocalDate.of(2026, 12, 1)))
        assertEquals("Pondělí 30.", DayFormats.dayTitle(LocalDate.of(2026, 11, 30)))
    }

    /** "prosinec", not the "of December" form a date inside a sentence takes. */
    @Test fun monthNameIsTheMonthOnItsOwn() {
        assertEquals("prosinec", DayFormats.monthName(LocalDate.of(2026, 12, 1)))
    }

    @Test fun theWeekStartsOnMonday() {
        assertEquals(DayOfWeek.MONDAY, DayFormats.weekStart())
    }
}
