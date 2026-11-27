package cz.olda.doday.data

import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The stand-in every later screen is tested against.
 *
 * It gets its own tests because nothing else in this phase can be tested if it lies: a sheet
 * test that passes against a fake which quietly drops the scope it was given would prove the
 * opposite of what it claims. `FakeEventSource` earned the same treatment for reading.
 */
class FakeEventWriterTest {

    private val draft = EventDraft(
        calendarId = 7,
        title = "Porada",
        start = LocalDateTime.of(2026, 12, 1, 15, 0),
        end = LocalDateTime.of(2026, 12, 1, 16, 0),
    )

    @Test fun itRecordsWhatItWasAskedToSave() = runBlocking {
        val writer = FakeEventWriter()

        writer.save(draft, EditScope.OCCURRENCE, occurrenceStart = 1_764_000_000_000)

        assertEquals(1, writer.saved.size)
        assertEquals("Porada", writer.saved.single().draft.title)
        assertEquals(EditScope.OCCURRENCE, writer.saved.single().scope)
        assertEquals(1_764_000_000_000, writer.saved.single().occurrenceStart)
    }

    @Test fun itRecordsWhatItWasAskedToDelete() = runBlocking {
        val writer = FakeEventWriter()

        writer.delete(eventId = 12, scope = EditScope.ALL, occurrenceStart = null)

        assertEquals(1, writer.deleted.size)
        assertEquals(12, writer.deleted.single().eventId)
        assertEquals(EditScope.ALL, writer.deleted.single().scope)
    }

    @Test fun itAnswersADraftItWasGiven() = runBlocking {
        val writer = FakeEventWriter(drafts = mapOf(12L to draft.copy(eventId = 12)))

        assertEquals("Porada", writer.loadDraft(12)?.title)
        assertNull(writer.loadDraft(13))
    }

    /** A screen that saves has to be able to be told the save failed. */
    @Test fun itCanBeToldToFail() = runBlocking {
        val writer = FakeEventWriter(fails = true)

        val thrown = runCatching { writer.save(draft, EditScope.ALL, null) }.exceptionOrNull()

        assertEquals(true, thrown is IllegalStateException)
        assertEquals(0, writer.saved.size)
    }
}
