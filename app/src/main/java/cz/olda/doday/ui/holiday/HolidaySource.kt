package cz.olda.doday.ui.holiday

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cz.olda.doday.data.HolidayKind
import cz.olda.doday.data.HolidayRepository
import cz.olda.doday.data.SettingsStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Which days in a range are holidays, and what they are called.
 *
 * An interface so the screens can be shown a known holiday in a test rather than whatever the
 * network and the disk cache happen to hold on the day the test runs.
 */
interface HolidaySource {

    suspend fun named(from: LocalDate, toExclusive: LocalDate): Map<LocalDate, String>
}

/**
 * The real one: Do-day's own holiday source, not Google's calendars.
 *
 * Phase 1 hid the four overlapping holiday calendars Google had put on Olda's phone, which left
 * the days themselves unmarked. `HolidayRepository` already fetches from Nager.Date and caches
 * to disk; this is the first thing in the app itself to read it.
 *
 * Public holidays only. The observances — Mother's Day, name days — are not days off and would
 * paint half the month red.
 */
class DeviceHolidays(private val context: Context) : HolidaySource {

    private val repository = HolidayRepository(context)

    override suspend fun named(from: LocalDate, toExclusive: LocalDate): Map<LocalDate, String> {
        val countries = SettingsStore(context).settings.first().effectiveCountries
        val years = from.year..toExclusive.minusDays(1).year
        return countries
            .flatMap { country -> years.flatMap { year -> repository.holidays(country, year) } }
            .filter { it.kind == HolidayKind.PUBLIC }
            .filter { !it.date.isBefore(from) && it.date.isBefore(toExclusive) }
            // The Czech name, since that is what the rest of the app speaks.
            .associate { it.date to it.localName.ifBlank { it.name } }
    }
}

/** The app's own holiday source. */
@Composable
fun rememberHolidays(): HolidaySource {
    val context = LocalContext.current.applicationContext
    return remember(context) { DeviceHolidays(context) }
}

/**
 * The holidays in a range, fetched when the range changes.
 *
 * Empty until the answer arrives: an unmarked day for a moment is better than a wrong one, and
 * the fetch can reach the network on a year the cache has not seen.
 */
@Composable
fun rememberHolidaysIn(
    source: HolidaySource,
    from: LocalDate,
    toExclusive: LocalDate,
): State<Map<LocalDate, String>> = produceState(emptyMap(), source, from, toExclusive) {
    value = runCatching { source.named(from, toExclusive) }.getOrDefault(emptyMap())
}
