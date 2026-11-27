package cz.olda.doday.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * The stand-in for an Inbox that lives in the task app.
 *
 * `CLAUDE.md` is explicit: Do-day codes against `InboxSource` and runs on a local stand-in until
 * the task app shares its data. This is the one the screens are tested against; `LocalInbox` is
 * the one on Olda's phone, and Phase 6 replaces both with the real thing.
 */
class FakeInboxTest {

    private val zubar = InboxItem(
        id = "a",
        title = "Zubař",
        lengthMinutes = 60,
        wishedFor = LocalDateTime.of(2026, 12, 3, 9, 0),
    )

    private val gym = InboxItem(id = "b", title = "Gym", lengthMinutes = 90, wishedFor = null)

    @Test fun addedItemsComeBackOut() = runBlocking {
        val inbox = FakeInbox()

        inbox.add(zubar)
        inbox.add(gym)

        assertEquals(listOf(zubar, gym), inbox.items.first())
    }

    @Test fun removingOneLeavesTheOthers() = runBlocking {
        val inbox = FakeInbox(listOf(zubar, gym))

        inbox.remove("a")

        assertEquals(listOf(gym), inbox.items.first())
    }

    /** A captured line keeps when Olda meant it, as a wish rather than a commitment. */
    @Test fun anItemRemembersTheDayItAskedFor() = runBlocking {
        val inbox = FakeInbox(listOf(zubar))

        assertEquals(LocalDateTime.of(2026, 12, 3, 9, 0), inbox.items.first().single().wishedFor)
    }
}
