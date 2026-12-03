package cz.olda.doday.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cz.olda.doday.ui.editor.NO_REMINDER
import cz.olda.doday.ui.free.FreeWindow
import cz.olda.doday.ui.free.freeWindowOf
import cz.olda.doday.ui.theme.FontChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

/**
 * The free-time window as it is actually stored on Olda's phone.
 *
 * The unit tests prove the window repairs itself; this proves the stored pair survives the trip
 * and that the two cases a real phone will meet come back sensible: one set up before this
 * change, where the keys are simply absent, and one whose stored pair cannot be counted with.
 *
 * It writes the two keys by their published names rather than through `SettingsStore`, because
 * that is the only way to be a phone that has never heard of them.
 */
@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val startKey = intPreferencesKey("free_window_start")
    private val endKey = intPreferencesKey("free_window_end")

    /** The key an older Do-day wrote its unasked-for ten minutes into. */
    private val oldReminderKey = intPreferencesKey("default_reminder")

    /** The live reminder key. Borrowed too: a test that left a number here would put a
     * reminder on every event Olda creates from then on. */
    private val reminderKey = intPreferencesKey("default_reminder_v2")

    private val borrowed = listOf(startKey, endKey, oldReminderKey, reminderKey)

    /**
     * The face he is comparing, borrowed and put back like the rest.
     *
     * A string rather than an int, so it cannot ride along in [borrowed] — and it matters more
     * than the others: a test that left this behind would change what his app looks like.
     */
    private val faceKey = stringPreferencesKey("font_face")

    private var hisFace: String? = null

    private var his: Map<Preferences.Key<Int>, Int?> = emptyMap()

    /** Olda's own settings are in this file; the test borrows these keys and puts them back. */
    @Before fun borrowThem() {
        runBlocking {
            val stored = context.store.data.first()
            his = borrowed.associateWith { stored[it] }
            hisFace = stored[faceKey]
        }
    }

    @After fun giveThemBack() {
        runBlocking {
            context.store.edit { p ->
                for (key in borrowed) his[key]?.let { p[key] = it } ?: p.remove(key)
                hisFace?.let { p[faceKey] = it } ?: p.remove(faceKey)
            }
        }
    }

    @Test fun aWindowSurvivesBeingStored() = runBlocking {
        SettingsStore(context).update { it.copy(freeWindow = freeWindowOf(5, 23)) }

        val read = SettingsStore(context).settings.first().freeWindow

        assertEquals(LocalTime.of(5, 0), read.start)
        assertEquals(LocalTime.of(23, 0), read.end)
    }

    /** A phone Do-day was installed on before the window existed. */
    @Test fun aPhoneWithNoWindowStoredGetsTheDefault() = runBlocking {
        context.store.edit { it.remove(startKey); it.remove(endKey) }

        assertEquals(FreeWindow.Default, SettingsStore(context).settings.first().freeWindow)
    }

    /**
     * The ten minutes no version of Do-day ever asked Olda about.
     *
     * Until this change `defaultReminderMinutes` was read by nothing, defaulted to 10, and was
     * written on every single save — so every phone that has ever ticked a calendar has a 10 in
     * this file. Now that the value is live, reading it would put a reminder on every event he
     * creates, which is the one thing the design says must not happen by itself.
     */
    @Test fun aTenStoredByAnOlderVersionIsNotHisChoice() = runBlocking {
        context.store.edit { it[oldReminderKey] = 10 }

        assertEquals(NO_REMINDER, SettingsStore(context).settings.first().defaultReminderMinutes)
    }

    /**
     * Where Plán writes. Stored so he is asked once and never again.
     *
     * Absent rather than a sentinel: "never asked" and "a calendar whose id happens to be 0"
     * are different answers, and the first one is what makes the sheet appear.
     */
    @Test fun thePlanCalendarSurvivesBeingStored() = runBlocking {
        SettingsStore(context).update { it.copy(planCalendarId = 42L) }

        assertEquals(42L, SettingsStore(context).settings.first().planCalendarId)
    }

    @Test fun noPlanCalendarIsNull() = runBlocking {
        SettingsStore(context).update { it.copy(planCalendarId = null) }

        assertNull(SettingsStore(context).settings.first().planCalendarId)
    }

    /**
     * The face he picked, which has to survive the app being closed.
     *
     * The whole point of the trial is living with a font for an afternoon; a choice that reset
     * on the next launch would make that impossible.
     */
    @Test fun theChosenFaceSurvivesBeingStored() = runBlocking {
        SettingsStore(context).update { it.copy(theme = it.theme.copy(face = FontChoice.NUNITO)) }

        assertEquals(FontChoice.NUNITO, SettingsStore(context).settings.first().theme.face)
    }

    /** A phone that has never been asked gets the face the app now ships in. */
    @Test fun aPhoneWithNoFaceStoredGetsManrope() = runBlocking {
        context.store.edit { it.remove(faceKey) }

        assertEquals(FontChoice.MANROPE, SettingsStore(context).settings.first().theme.face)
    }

    /**
     * The three faces the trial dropped, as they are still written in this phone's file.
     *
     * Without this, Olda installs the update carrying `font_face=INTER` from the trial, lands
     * back in Nunito, and sees no change at all until he opens Nastavení — the whole point of
     * the change invisible on the one phone it was made for. Inter, Plex and Noto were grotesks
     * at 500/600/700 and Manrope is the grotesk that replaced them, so it is the honest
     * successor rather than a reset.
     */
    @Test fun aFaceFromTheTrialBecomesManrope() = runBlocking {
        for (gone in listOf("INTER", "PLEX", "NOTO")) {
            context.store.edit { it[faceKey] = gone }

            assertEquals(
                "a phone storing $gone",
                FontChoice.MANROPE,
                SettingsStore(context).settings.first().theme.face,
            )
        }
    }

    /** A name no version of Do-day has ever had, for the same reason. */
    @Test fun aFaceNobodyKnowsFallsBackToManrope() = runBlocking {
        context.store.edit { it[faceKey] = "COMIC_SANS" }

        assertEquals(FontChoice.MANROPE, SettingsStore(context).settings.first().theme.face)
    }

    /** Minutes from midnight, 22:00 to 08:00 — a day that ends before it begins. */
    @Test fun anImpossibleStoredWindowIsRepaired() = runBlocking {
        context.store.edit { it[startKey] = 1320; it[endKey] = 480 }

        val read = SettingsStore(context).settings.first().freeWindow

        assertTrue("the day ended before it began: $read", read.end > read.start)
        assertTrue("a $read day", read.minutes >= 120)
    }

    /**
     * A change the home screen draws reaches it; one it cannot see does not.
     *
     * The predicate has its own unit tests. What this pins is **the call** — the thing that was
     * missing before Phase 7, when nothing in the app ever redrew the widget and a dark-mode
     * change left the home screen on yesterday's answer until midnight. A call nothing can see
     * is a call nobody notices has stopped happening.
     */
    @Test fun aDarkModeChangePokesTheWidget() = runBlocking {
        var pokes = 0
        val store = SettingsStore(context) { pokes++ }
        // Somewhere to change *from*. This file is Olda's own settings and another test may
        // have left dark mode on in it; a change to what is already stored is not a change,
        // and the widget is right not to be told about it.
        store.update { it.copy(theme = ThemeSettings(darkMode = DarkMode.LIGHT)) }
        pokes = 0

        store.update { it.copy(theme = ThemeSettings(darkMode = DarkMode.DARK)) }

        assertEquals("the home screen was not told", 1, pokes)
    }

    @Test fun aChangeTheWidgetCannotSeeDoesNotPokeIt() = runBlocking {
        var pokes = 0
        val store = SettingsStore(context) { pokes++ }
        // Somewhere other than the default, so the write is a real change.
        store.update { it.copy(defaultReminderMinutes = 15) }
        pokes = 0

        store.update { it.copy(defaultReminderMinutes = 30) }

        assertEquals("the widget was redrawn for something it cannot draw", 0, pokes)
    }

    /**
     * The free window was invisible to the home screen until Dnes, which draws its whole bar
     * across it. This test said the opposite before part two.
     */
    @Test fun movingTheFreeWindowPokesIt() = runBlocking {
        var pokes = 0
        val store = SettingsStore(context) { pokes++ }
        store.update { it.copy(freeWindow = freeWindowOf(6, 22)) }
        pokes = 0

        store.update { it.copy(freeWindow = freeWindowOf(7, 21)) }

        assertEquals("Dnes was left drawing yesterday's window", 1, pokes)
    }
}
