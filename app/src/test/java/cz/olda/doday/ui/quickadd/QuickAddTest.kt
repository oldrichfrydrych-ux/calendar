package cz.olda.doday.ui.quickadd

import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * The quick-add line, against the lines Olda actually types.
 *
 * The first test is the specification: those three lines are what he gave when asked how he
 * writes, and everything the parser knows is there because one of them needed it. The clock and
 * the prefilled day arrive as parameters — the parser reads neither — so every rule below is
 * pinned to a fixed instant instead of to the day the suite happens to run.
 */
class QuickAddTest {

    /** Thursday. 30 November is the Monday after it, 3 December the Thursday after that. */
    private val now = LocalDateTime.of(2026, 11, 26, 9, 0)

    /** What the + button offered: the day on screen, at the next full hour. */
    private val prefill = LocalDateTime.of(2026, 11, 26, 10, 0)

    private fun parse(text: String, at: LocalDateTime = now, ignore: List<IntRange> = emptyList()) =
        parseQuickAdd(text, now = at, prefill = prefill, ignore = ignore)

    @Test fun theThreeLinesHeGaveUs() {
        val porada = parse("zítra v 15 porada")
        assertEquals("porada", porada.title)
        assertEquals(LocalDateTime.of(2026, 11, 27, 15, 0), porada.start)
        assertEquals(LocalDateTime.of(2026, 11, 27, 16, 0), porada.end)

        val gym = parse("gym v pondělí 18-19:30")
        assertEquals("gym", gym.title)
        assertEquals(LocalDateTime.of(2026, 11, 30, 18, 0), gym.start)
        assertEquals(LocalDateTime.of(2026, 11, 30, 19, 30), gym.end)

        val zubar = parse("zubař 3.12. v 9")
        assertEquals("zubař", zubar.title)
        assertEquals(LocalDateTime.of(2026, 12, 3, 9, 0), zubar.start)
        assertEquals(LocalDateTime.of(2026, 12, 3, 10, 0), zubar.end)
    }

    /** Two of his three lines put the title first and one puts it last. */
    @Test fun theTitleCanSitAtEitherEnd() {
        val tail = parse("zítra v 15 porada")
        val head = parse("porada zítra v 15")

        assertEquals(tail.title, head.title)
        assertEquals(tail.start, head.start)
        assertEquals(tail.end, head.end)
    }

    /**
     * A time with no day at all, which none of his three lines covers and which is the most
     * likely thing to type at a desk: it means today while that hour is still ahead.
     */
    @Test fun aTimeWithNoDayMeansTodayOrTomorrow() {
        val morning = parse("v 15 porada", at = LocalDateTime.of(2026, 11, 26, 9, 0))
        assertEquals(LocalDateTime.of(2026, 11, 26, 15, 0), morning.start)

        val afternoon = parse("v 15 porada", at = LocalDateTime.of(2026, 11, 26, 16, 0))
        assertEquals(LocalDateTime.of(2026, 11, 27, 15, 0), afternoon.start)
    }

    /** The rule is about the start instant, not the day: Monday evening means next Monday. */
    @Test fun aWeekdayAlreadyStartedMeansNextWeek() {
        val monday = LocalDate.of(2026, 11, 30)

        val early = parse("gym v pondělí 18", at = LocalDateTime.of(monday, LocalTime.of(8, 0)))
        assertEquals(LocalDateTime.of(monday, LocalTime.of(18, 0)), early.start)

        val late = parse("gym v pondělí 18", at = LocalDateTime.of(monday, LocalTime.of(19, 0)))
        assertEquals(LocalDateTime.of(monday.plusWeeks(1), LocalTime.of(18, 0)), late.start)
    }

    /**
     * A word that merely begins like a weekday is not a weekday.
     *
     * The weekday finder matched a stem and then ate the rest of the word, so "čtvrtletí" was
     * Thursday, "ve středisku" was Wednesday and "nedělat" was Sunday — and each one took a word
     * out of the title with it. The same over-eagerness the icon keywords were carried out of
     * Phase 2 for.
     */
    @Test fun aWordThatMerelyStartsLikeAWeekdayIsNotOne() {
        for (line in listOf(
            "audit za čtvrtletí",
            "schůzka ve středisku",
            "oprava patra",
            "patnáct minut na sebe",
            "nedělat nic",
            "pátrání po klíčích",
        )) {
            val read = parse(line)

            assertEquals(line, read.title, "it ate a word of the title")
            assertEquals(emptyList(), read.spans.filter { it.kind == SpanKind.DAY }, "in: $line")
        }
    }

    /** And the real ones still are, in both the forms Czech uses after "v". */
    @Test fun theRealWeekdaysAreStillRead() {
        val tuesday = LocalDate.of(2026, 12, 1)
        val at = LocalDateTime.of(tuesday, LocalTime.of(9, 0))

        for ((line, expected) in listOf(
            "gym v pondělí 18" to tuesday.plusDays(6),
            "gym v úterý 18" to tuesday,
            "gym ve středu 18" to tuesday.plusDays(1),
            "gym ve čtvrtek 18" to tuesday.plusDays(2),
            "gym v pátek 18" to tuesday.plusDays(3),
            "gym v sobotu 18" to tuesday.plusDays(4),
            "gym v neděli 18" to tuesday.plusDays(5),
            "gym pondělí 18" to tuesday.plusDays(6),
            "gym středa 18" to tuesday.plusDays(1),
        )) {
            val read = parse(line, at = at)

            assertEquals(LocalDateTime.of(expected, LocalTime.of(18, 0)), read.start, "in: $line")
            assertEquals("gym", read.title, "in: $line")
        }
    }

    @Test fun aBareDateTakesTheNextOneAhead() {
        val afterTheThird = LocalDateTime.of(2026, 12, 10, 9, 0)

        assertEquals(
            LocalDateTime.of(2027, 12, 3, 9, 0),
            parse("zubař 3.12. v 9", at = afterTheThird).start,
        )
        assertEquals(parse("zubař 3.12. v 9").start, parse("zubař 3. 12. v 9").start)
        assertEquals(parse("zubař 3.12. v 9").start, parse("zubař 3.12.2026 v 9").start)
    }

    /** The more specific of the two wins, and the length is dropped. */
    @Test fun aRangeBeatsALength() {
        assertEquals(LocalTime.of(19, 30), parse("18-19:30 na 1 h").end?.toLocalTime())
    }

    @Test fun aLengthWithoutAnEnd() {
        val event = parse("zítra v 15 porada na 90 min")

        assertEquals("porada", event.title)
        assertEquals(LocalDateTime.of(2026, 11, 27, 16, 30), event.end)
    }

    /**
     * A number inside "na … h" is a length, not an hour of the day.
     *
     * The parser reads a bare number as an hour so that "gym v pondělí 18" works, and 12 is a
     * plausible hour — so the length has to be claimed first or a twelve-hour block becomes
     * noon.
     */
    @Test fun aLengthIsNotAnHourOfTheDay() {
        val event = parse("porada zítra na 12 h")

        assertEquals("porada", event.title)
        assertEquals(12L, java.time.Duration.between(event.start, event.end).toHours())
    }

    /** And a small number in a title stays in the title, because nothing else claims it. */
    @Test fun aNumberInATitleStaysInTheTitle() {
        val event = parse("Blok 2 zítra v 15")

        assertEquals("Blok 2", event.title)
        assertEquals(LocalDateTime.of(2026, 11, 27, 15, 0), event.start)
    }

    @Test fun onlyATitleTakesThePrefill() {
        val event = parse("zubař")

        assertEquals("zubař", event.title)
        assertEquals(prefill, event.start)
        assertEquals(prefill.plusHours(1), event.end)
    }

    /** A line it cannot read is not an error: the whole line is the title. */
    @Test fun nothingRecognisedIsAllTitle() {
        val event = parse("oběd s Martinem u Kateřiny")

        assertEquals("oběd s Martinem u Kateřiny", event.title)
        assertEquals(prefill, event.start)
    }

    /** The spans are what the sheet colours, so they have to say exactly what was read. */
    @Test fun theSpansCoverWhatItUnderstood() {
        val text = "zítra v 15 porada"

        val read = parse(text).spans.map { it.kind to text.substring(it.range) }

        assertEquals(listOf(SpanKind.DAY to "zítra", SpanKind.TIME to "v 15"), read)
    }

    /**
     * Tapping a coloured word gives it back to the title, which `docs/design.md` → Motion
     * promises. The parse then runs again without it.
     */
    @Test fun anIgnoredSpanGoesBackIntoTheTitle() {
        val text = "zítra v 15 porada"
        val day = parse(text).spans.first { it.kind == SpanKind.DAY }.range

        val event = parse(text, ignore = listOf(day))

        assertEquals("zítra porada", event.title)
        assertEquals(LocalDateTime.of(2026, 11, 26, 15, 0), event.start)
    }
}
