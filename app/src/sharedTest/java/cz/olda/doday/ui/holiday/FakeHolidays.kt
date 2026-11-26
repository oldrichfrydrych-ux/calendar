package cz.olda.doday.ui.holiday

import java.time.LocalDate

/** Holidays a test states, rather than whatever the network and the cache happen to hold. */
class FakeHolidays(private val named: Map<LocalDate, String>) : HolidaySource {

    override suspend fun named(from: LocalDate, toExclusive: LocalDate): Map<LocalDate, String> =
        named.filterKeys { !it.isBefore(from) && it.isBefore(toExclusive) }
}
