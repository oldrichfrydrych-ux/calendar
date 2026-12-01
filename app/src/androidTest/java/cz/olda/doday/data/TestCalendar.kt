package cz.olda.doday.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import androidx.test.platform.app.InstrumentationRegistry

/**
 * A calendar that exists only for the length of one test.
 *
 * The device suite runs on Olda's own phone, against his own Google accounts. A test that
 * created or deleted events there would be editing his life to check a `COUNT`, so every test
 * that has to touch the provider makes one of these, writes into it, and takes it away again.
 *
 * Owned through the sync-adapter URI with `ACCOUNT_TYPE_LOCAL`, which is the documented way for
 * an app to own a calendar — and the only way to be allowed to delete it afterwards.
 */
private const val ACCOUNT = "Do-day test"

private val needed = listOf(
    "android.permission.READ_CALENDAR",
    "android.permission.WRITE_CALENDAR",
)

/**
 * Asks for calendar access the only way a test can, and says whether it has it.
 *
 * The debug build is a package of its own, which nobody has ever granted anything — the
 * permission screen is tapped on the release build Olda actually uses. And this phone will not
 * let a test ask: `pm grant` is refused outright, because ColorOS does not let the shell user
 * hold `GRANT_RUNTIME_PERMISSIONS`, and `UiAutomation.grantRuntimePermission` — the typed call
 * that goes through the system rather than through `pm`, and what `GrantPermissionRule` leans
 * on — is refused with it. Both are tried below, in that order, because a phone whose shell can
 * grant should need nobody to do anything.
 *
 * What this phone does allow is `install -g`, which grants at install time rather than after
 * it. That is `grantTheCalendar` in `app/build.gradle.kts`, which runs before every device
 * suite, together with `leaveApksInstalledAfterRun` in `gradle.properties` so the install the
 * instrumentation does next is an update and keeps the grant. Between them the eighteen tests
 * that need the provider run on a phone that has never seen this app.
 *
 * This still answers honestly, and the tests still skip rather than fail where it cannot be
 * had — on a phone where none of the three work, the suite says so instead of going red.
 */
fun grantCalendarAccess(): Boolean {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    if (needed.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
        return true
    }
    // The typed call first: it goes through the system rather than through the shell's own
    // `pm`, so a phone that refuses one may still allow the other.
    for (permission in needed) {
        runCatching { instrumentation.uiAutomation.grantRuntimePermission(context.packageName, permission) }
    }
    if (needed.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
        return true
    }
    for (permission in needed) {
        val output = instrumentation.uiAutomation
            .executeShellCommand("pm grant ${context.packageName} $permission")
        // Draining it is what waits for the command to have finished.
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }
    return needed.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
}

private val Context.syncUri: Uri
    get() = Calendars.CONTENT_URI.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

fun Context.createTestCalendar(): Long {
    val values = ContentValues().apply {
        put(Calendars.ACCOUNT_NAME, ACCOUNT)
        put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        put(Calendars.NAME, ACCOUNT)
        put(Calendars.CALENDAR_DISPLAY_NAME, ACCOUNT)
        put(Calendars.CALENDAR_COLOR, 0xFF7C6BD6.toInt())
        put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
        put(Calendars.OWNER_ACCOUNT, ACCOUNT)
        put(Calendars.SYNC_EVENTS, 1)
        put(Calendars.VISIBLE, 1)
    }
    return ContentUris.parseId(requireNotNull(contentResolver.insert(syncUri, values)))
}

/** Takes the calendar and everything written into it away again. */
fun Context.removeTestCalendar(calendarId: Long) {
    contentResolver.delete(
        ContentUris.withAppendedId(syncUri, calendarId),
        null,
        null,
    )
}
