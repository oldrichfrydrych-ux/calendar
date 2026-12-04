package cz.olda.doday.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shape of every address Do-day uses to reach the task app's Inbox.
 *
 * A device test rather than a unit test: `android.net.Uri` is a stub on the JVM and every call
 * on it returns null, so this would pass against an empty implementation. Robolectric would be a
 * new library, which `CLAUDE.md` makes a question for Olda rather than a decision for me.
 *
 * Every builder takes the authority instead of reading it from `BuildConfig`, which is what lets
 * the rest of this plan's tests point at a fake provider.
 */
@RunWith(AndroidJUnit4::class)
class InboxContractTest {

    @Test fun itBuildsEveryUriUnderTheAuthorityItIsGiven() {
        assertEquals("content://a.b.provider/items", InboxContract.items("a.b.provider").toString())
        assertEquals("content://a.b.provider/items/7", InboxContract.item("a.b.provider", 7).toString())
        assertEquals("content://a.b.provider/goals", InboxContract.goals("a.b.provider").toString())
        assertEquals("content://a.b.provider/goals/7", InboxContract.goal("a.b.provider", 7).toString())
        assertEquals("content://a.b.provider/version", InboxContract.version("a.b.provider").toString())
    }

    /**
     * **Which task app this build actually dials.**
     *
     * The design doc said the task app's debug build carries `.debug`, and this build constant was
     * written to match. It does not: that repository has no `applicationIdSuffix`, so its debug
     * build *is* `cz.olda.tasks` — and that is the app holding Olda's real tasks on his phone.
     * Pointing at `cz.olda.tasks.debug.provider` meant the resolver answered null for an authority
     * nothing was behind, however right every address above was.
     *
     * Giving the task app a suffix instead would rename the package those tasks live in, which
     * loses them to a second, empty app. So the line moves here, the doc is corrected, and both
     * builds of Do-day dial the one task app that exists.
     */
    @Test fun theDebugBuildDialsTheOnlyTaskAppOnThePhone() {
        assertEquals("cz.olda.tasks.provider", InboxContract.DEFAULT_AUTHORITY)
    }

    /** The window a screen is drawing, never every dated task ever written. */
    @Test fun aTaskQueryCarriesTheDayRangeItWants() {
        assertEquals(
            "content://a.b.provider/tasks?from=20000&to=20006",
            InboxContract.tasks("a.b.provider", from = 20_000L, to = 20_006L).toString(),
        )
        assertEquals("content://a.b.provider/tasks", InboxContract.tasks("a.b.provider").toString())
    }
}
