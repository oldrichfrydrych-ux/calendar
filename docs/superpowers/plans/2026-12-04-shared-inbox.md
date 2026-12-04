# Shared Inbox Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Do-day's Někdy items and standing goals come from the task app's content provider instead of its own DataStore, so there is one Inbox and not two.

**Architecture:** A second implementation of the existing `InboxSource` interface, `ProviderInbox`, over `ContentResolver`. The URIs, columns and units are fixed in `InboxContract.kt`, built from a per-build-type authority so a debug Do-day talks to a debug task app. `InboxSource` gains one additive flow saying whether the Inbox can be reached and why not, because four different empty screens need four different Czech lines. Because the provider does not exist yet, every test here reads and writes a real `ContentProvider` declared in the androidTest manifest under its own authority — a real `ContentResolver` round trip, not a mocked one.

**Tech Stack:** Kotlin, `ContentResolver`/`ContentProvider`/`ContentObserver` (platform, no new library), DataStore for the one migration flag, JUnit + AndroidX instrumentation.

**Spec:** `docs/superpowers/specs/2026-12-04-inbox-sharing-design.md`

**Scope:** This repository only, and only the Inbox. Four things in the spec are deliberately **not** here, and a reviewer should not read their absence as a gap:

- Dated tasks in Agenda and Den — the capsule, the free-time and gap rules, and goal counting by `goal_id`. Its own plan, which waits on a short design for the capsule's look.
- **Ticking a task**, which is a write to `…/tasks` and so belongs with the tasks. Olda's headline acceptance — "a task ticked in one app is done in the other within a second" — is therefore met by that plan, not this one. This one gives him one Inbox.
- The task column constants. Task 1 defines the `…/tasks` URI, because Task 6 puts it on the watch job, but only the item, goal and version columns; the task columns arrive with the code that reads them.
- The task app's provider and its goals table: its Phase 4b, its repository, its plan. Everything here is tested against `FakeInboxProvider`, which is this plan's reading of the contract and the other side's to match.

## Global Constraints

- App id and package `cz.olda.doday`, minimum SDK 29.
- **No new library.** `ContentResolver`, `ContentObserver` and `ContentProvider` are platform.
- Permission `cz.olda.tasks.permission.SHARE_INBOX`, `protectionLevel="signature"`, declared **identically in both apps** and `<uses-permission>`'d by both.
- Authority is `<task app applicationId>.provider` — `cz.olda.tasks.provider` in release, `cz.olda.tasks.debug.provider` in debug. Never a literal in Kotlin.
- Code identifiers in English; every line Olda reads goes in `res/values/strings.xml` in Czech.
- Keep the core ready for Windows: no `android.*` in domain logic. `ProviderInbox` and `InboxContract` are Android-only by nature and live in their own files behind `InboxSource`, as `CalendarRepository` does behind `EventSource`.
- A widget may never throw: a provider that throws takes the card off the wallpaper until the phone is rebooted.
- Commands on Windows: `gradlew.bat`. Unit tests `gradlew.bat testDebugUnitTest`, device tests `gradlew.bat connectedDebugAndroidTest`.
- Commit at the end of each task with a clear message, then push.

## Review Focus

Five things the spec implies and no task above would otherwise exercise, most likely to bite first.

1. **A `period` string that is neither `WEEK` nor `MONTH`.** A later task app adding `QUARTER` must cost Olda that one goal row, not his whole Inbox. Pinned in Task 2.
2. **A goal whose title is empty or only spaces.** Progress counts events whose title *contains* the goal's, and everything contains the empty string, so the Cíle widget would read wildly ahead. Pinned in Task 2.
3. **A cursor missing a column Do-day asks for.** `getColumnIndexOrThrow` inside a flow takes down the screen reading it; version gating is meant to prevent this and must not be the only defence. Pinned in Task 4.
4. **Deleting a row that is already gone.** He deletes an item in Do-day as the task app's sync deletes the same row: a delete that affects nothing is a no-op, not an error. Pinned in Task 3.
5. **`duration_minutes` null on an item.** The spec says it arrives as 0, and a zero-length chip is what Plán's drag divides by. Pinned in Task 2.

---

### Task 1: The contract and the manifest wiring

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/InboxContract.kt`
- Modify: `app/build.gradle.kts` — `buildConfigField` for the task app's application id, per build type
- Modify: `app/src/main/AndroidManifest.xml:8-10` — `<queries>` gains the debug package; add the `<permission>` and `<uses-permission>`
- Test: `app/src/androidTest/java/cz/olda/doday/data/InboxContractTest.kt` — a device test, not a unit test: `android.net.Uri` is a stub in a plain JVM test and every call returns null unless Robolectric is added, which `CLAUDE.md` would make a question for Olda.

**Interfaces:**
- Produces: `object InboxContract` with `fun tasks(authority: String): Uri`, `items`, `item(authority: String, id: Long)`, `goals`, `goal(authority: String, id: Long)`, `version` — all `(String) -> Uri` but for the two by-id ones; column-name constants `COL_ID = "_id"`, `COL_TITLE`, `COL_LENGTH_MINUTES = "length_minutes"`, `COL_TIMES_PER_PERIOD`, `COL_PERIOD`, `COL_DURATION_MINUTES`, `COL_WISHED_FOR_DATE`, `COL_WISHED_FOR_MINUTE`, `COL_UPDATED_AT`, `COL_VERSION = "version"`; `const val GOALS_FROM_VERSION = 1`; `const val PERMISSION = "cz.olda.tasks.permission.SHARE_INBOX"`; and `val DEFAULT_AUTHORITY: String` built as `BuildConfig.TASK_APP_ID + ".provider"`.

`Uri` makes this file Android-only, so it takes the authority as a parameter rather than reading `BuildConfig` inside each builder: that is what lets every test below point it at a fake authority.

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(AndroidJUnit4::class)
class InboxContractTest {
    @Test fun itBuildsEveryUriUnderTheAuthorityItIsGiven() {
        assertEquals("content://a.b.provider/items", InboxContract.items("a.b.provider").toString())
        assertEquals("content://a.b.provider/items/7", InboxContract.item("a.b.provider", 7).toString())
        assertEquals("content://a.b.provider/goals", InboxContract.goals("a.b.provider").toString())
        assertEquals("content://a.b.provider/goals/7", InboxContract.goal("a.b.provider", 7).toString())
        assertEquals("content://a.b.provider/version", InboxContract.version("a.b.provider").toString())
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
```

- [ ] **Step 2: Run the test to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.data.InboxContractTest`
Expected: FAIL — `InboxContract` unresolved.

- [ ] **Step 3: Write `InboxContract`**

Signatures in Interfaces above. `tasks` takes `from: Long? = null, to: Long? = null` and appends them as query parameters only when both are given.

- [ ] **Step 4: Add the build constant**

In `app/build.gradle.kts`, `buildConfigField("String", "TASK_APP_ID", "\"cz.olda.tasks.debug\"")` for `debug` and `"\"cz.olda.tasks\""` for `release`. Check `buildFeatures { buildConfig = true }` is on; the project already uses `BuildConfig` elsewhere.

- [ ] **Step 5: Declare the permission and widen `<queries>`**

In `app/src/main/AndroidManifest.xml`: `<permission android:name="cz.olda.tasks.permission.SHARE_INBOX" android:protectionLevel="signature" />` and a matching `<uses-permission>`, plus `<package android:name="cz.olda.tasks.debug" />` inside the existing `<queries>` at line 8. One comment on the `<permission>` saying it is declared in both apps byte for byte so install order stops mattering, and that two declarations that disagree fail the install.

- [ ] **Step 6: Run the test to watch it pass, and the unit suite to watch the build constant land**

Run: the step 2 command, then `gradlew.bat testDebugUnitTest`
Expected: PASS, 2 tests; then BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/cz/olda/doday/data/InboxContract.kt app/src/test/java/cz/olda/doday/data/InboxContractTest.kt app/build.gradle.kts app/src/main/AndroidManifest.xml
git commit -m "feat: the contract Do-day reads the task app's Inbox through"
```

---

### Task 2: Reading items and goals

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/ProviderInbox.kt`
- Create: `app/src/androidTest/java/cz/olda/doday/data/FakeInboxProvider.kt`
- Modify: `app/src/androidTest/AndroidManifest.xml` — declare the fake provider (create the file if the project has none)
- Test: `app/src/androidTest/java/cz/olda/doday/data/ProviderInboxReadTest.kt`

**Interfaces:**
- Consumes: `InboxContract` from Task 1.
- Produces: `class ProviderInbox(context: Context, authority: String = InboxContract.DEFAULT_AUTHORITY) : InboxSource`, with `items: Flow<List<InboxItem>>` and `goals: Flow<List<Goal>>` emitting once per collection for now — Task 5 makes them re-emit on change.
- Produces: `class FakeInboxProvider : ContentProvider()` under authority `cz.olda.doday.test.inbox`, answering `MatrixCursor`s from `companion object` lists that a test sets — `var itemRows: List<Array<Any?>>`, `var goalRows`, `var version: Int?`, `var throwSecurity: Boolean`, `var omitGoalTitleColumn: Boolean` — and recording every write in `val writes: MutableList<Write>` where `data class Write(val uri: Uri, val values: ContentValues?, val method: String)`. Reset in `@Before` by a `fun reset()`.

`FakeInboxProvider` stands in for a provider that does not exist yet. It is the task app's side of the contract, written once here, and every test in this plan reads and writes it through a real `ContentResolver`.

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(AndroidJUnit4::class)
class ProviderInboxReadTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

    @Before fun clean() = FakeInboxProvider.reset()

    @Test fun itReadsAnItemWithTheWishHisLineMentioned() = runBlocking {
        FakeInboxProvider.itemRows = listOf(arrayOf(4L, "Lékárna", 30, 20_000L, 9 * 60, 1L))

        val item = inbox.items.first().single()

        assertEquals("4", item.id)
        assertEquals("Lékárna", item.title)
        assertEquals(30, item.lengthMinutes)
        assertEquals(LocalDate.ofEpochDay(20_000).atTime(9, 0), item.wishedFor)
    }

    /** Review Focus 5: a null length arrives as 0, never as a null the drag divides by. */
    @Test fun anItemWithNoLengthReadsZeroAndNoWish() = runBlocking {
        FakeInboxProvider.itemRows = listOf(arrayOf(4L, "Zubař", null, null, null, 1L))

        val item = inbox.items.first().single()

        assertEquals(0, item.lengthMinutes)
        assertNull(item.wishedFor)
    }

    @Test fun itReadsAGoalWithItsPeriod() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf(9L, "Běh", 45, 2, "WEEK", 1L))

        val goal = inbox.goals.first().single()

        assertEquals("9", goal.id)
        assertEquals("Běh", goal.title)
        assertEquals(45, goal.lengthMinutes)
        assertEquals(2, goal.timesPerPeriod)
        assertEquals(GoalPeriod.WEEK, goal.period)
    }

    /** Review Focus 1: a period from a newer task app costs that row, not the Inbox. */
    @Test fun aPeriodItDoesNotKnowSkipsThatGoalAndKeepsTheRest() = runBlocking {
        FakeInboxProvider.goalRows = listOf(
            arrayOf(9L, "Běh", 45, 2, "QUARTER", 1L),
            arrayOf(10L, "Kino", 90, 1, "MONTH", 1L),
        )

        assertEquals(listOf("Kino"), inbox.goals.first().map { it.title })
    }

    /** Review Focus 2: everything contains the empty string, so a blank title counts every event. */
    @Test fun aGoalWithABlankTitleIsNotRead() = runBlocking {
        FakeInboxProvider.goalRows = listOf(arrayOf(9L, "   ", 45, 2, "WEEK", 1L))

        assertEquals(emptyList<Goal>(), inbox.goals.first())
    }
}
```

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.data.ProviderInboxReadTest`
Expected: FAIL — `ProviderInbox` and `FakeInboxProvider` unresolved.

- [ ] **Step 3: Write `FakeInboxProvider` and declare it**

Column order in each `MatrixCursor` is the order the tests above pass: for items `_id, title, duration_minutes, wished_for_date, wished_for_minute, updated_at`; for goals `_id, title, length_minutes, times_per_period, period, updated_at`. `query` matches the URI with a `UriMatcher`, throws `SecurityException` when `throwSecurity`, and leaves out `title` from the goal cursor's columns when `omitGoalTitleColumn` — Task 4 needs that. `AUTHORITY = "cz.olda.doday.test.inbox"`.

Declare it in `app/src/androidTest/AndroidManifest.xml` with `android:exported="false"` and that authority. It ships only in the test APK.

- [ ] **Step 4: Write `ProviderInbox`'s two reads**

Query through `context.contentResolver`, map each row, close the cursor. Skip a goal row whose `period` is not a `GoalPeriod` name or whose title is blank after trimming; a null `duration_minutes` becomes 0; `wished_for_date` plus `wished_for_minute` become a `LocalDateTime` and either being null means `wishedFor` is null. Ids are the row's `Long` as its decimal string. Leave the writes and the four availability cases throwing `NotImplementedError` — Tasks 3 and 4 own them.

- [ ] **Step 5: Run it to watch it pass**

Run: the step 2 command.
Expected: PASS, 5 tests.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/cz/olda/doday/data/ProviderInbox.kt app/src/androidTest/java/cz/olda/doday/data/FakeInboxProvider.kt app/src/androidTest/java/cz/olda/doday/data/ProviderInboxReadTest.kt app/src/androidTest/AndroidManifest.xml
git commit -m "feat: Do-day reads the shared Inbox"
```

---

### Task 3: Writing items and goals

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/ProviderInbox.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/data/ProviderInboxWriteTest.kt`

**Interfaces:**
- Consumes: `ProviderInbox` and `FakeInboxProvider` from Task 2.
- Produces: the five `InboxSource` writes on `ProviderInbox` — `add`, `remove`, `addGoal`, `updateGoal`, `removeGoal` — and nothing new in the interface.

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(AndroidJUnit4::class)
class ProviderInboxWriteTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

    @Before fun clean() = FakeInboxProvider.reset()

    @Test fun capturingAnItemInsertsItsTitleLengthAndWish() = runBlocking {
        inbox.add(InboxItem("ignored", "Lékárna", 30, LocalDate.ofEpochDay(20_000).atTime(9, 0)))

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.items(FakeInboxProvider.AUTHORITY), write.uri)
        assertEquals("Lékárna", write.values?.getAsString("title"))
        assertEquals(30, write.values?.getAsInteger("duration_minutes"))
        assertEquals(20_000L, write.values?.getAsLong("wished_for_date"))
        assertEquals(9 * 60, write.values?.getAsInteger("wished_for_minute"))
    }

    /** The id is the provider's to give: Do-day never sends one on insert. */
    @Test fun anInsertSendsNoId() = runBlocking {
        inbox.add(InboxItem("7", "Zubař", 0))

        assertFalse(FakeInboxProvider.writes.single().values!!.containsKey("_id"))
    }

    @Test fun deletingAnItemAddressesItById() = runBlocking {
        inbox.remove("4")

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.item(FakeInboxProvider.AUTHORITY, 4), write.uri)
        assertEquals("delete", write.method)
    }

    /** Review Focus 4: his delete and the task app's sync race, and nobody is told off. */
    @Test fun deletingARowThatIsAlreadyGoneIsQuiet() = runBlocking {
        FakeInboxProvider.deletedRows = 0

        inbox.remove("4")
    }

    @Test fun aNewGoalCarriesItsPeriodByName() = runBlocking {
        inbox.addGoal(Goal("ignored", "Běh", 45, 2, GoalPeriod.WEEK))

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.goals(FakeInboxProvider.AUTHORITY), write.uri)
        assertEquals("WEEK", write.values?.getAsString("period"))
        assertEquals(45, write.values?.getAsInteger("length_minutes"))
        assertEquals(2, write.values?.getAsInteger("times_per_period"))
    }

    @Test fun changingAGoalUpdatesTheRowWithItsId() = runBlocking {
        inbox.updateGoal(Goal("9", "Běh", 60, 3, GoalPeriod.MONTH))

        val write = FakeInboxProvider.writes.single()
        assertEquals(InboxContract.goal(FakeInboxProvider.AUTHORITY, 9), write.uri)
        assertEquals("update", write.method)
        assertEquals(60, write.values?.getAsInteger("length_minutes"))
    }

    @Test fun removingAGoalDeletesTheRowWithItsId() = runBlocking {
        inbox.removeGoal("9")

        assertEquals(InboxContract.goal(FakeInboxProvider.AUTHORITY, 9), FakeInboxProvider.writes.single().uri)
    }

    /** A goal the task app never had: its id is not a number, so there is nothing to address. */
    @Test fun anIdThatIsNotANumberWritesNothing() = runBlocking {
        inbox.removeGoal("local-3")

        assertEquals(emptyList<FakeInboxProvider.Write>(), FakeInboxProvider.writes)
    }
}
```

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.data.ProviderInboxWriteTest`
Expected: FAIL — `NotImplementedError` from Task 2's stubs, and `FakeInboxProvider.deletedRows` unresolved.

- [ ] **Step 3: Give `FakeInboxProvider` its writes**

`insert` records and returns the row URI for `deletedRows`-independent ids; `update` and `delete` record and return a count, `deletedRows` when set and 1 otherwise.

- [ ] **Step 4: Implement the five writes**

A write whose id is not a `Long` does nothing at all — not an exception, because a stale local id reaching here is Do-day's bug to fix, not Olda's screen to break. `wished_for_*` are omitted entirely when `wishedFor` is null.

- [ ] **Step 5: Run it to watch it pass**

Run: the step 2 command.
Expected: PASS, 8 tests.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/cz/olda/doday/data/ProviderInbox.kt app/src/androidTest/java/cz/olda/doday/data/FakeInboxProvider.kt app/src/androidTest/java/cz/olda/doday/data/ProviderInboxWriteTest.kt
git commit -m "feat: Do-day writes to the shared Inbox"
```

---

### Task 4: Four kinds of empty, and four Czech lines

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/InboxSource.kt` — add `InboxAvailability` and `val availability: Flow<InboxAvailability>`
- Modify: `app/src/main/java/cz/olda/doday/data/LocalInbox.kt`, `app/src/sharedTest/java/cz/olda/doday/data/FakeInbox.kt` — both answer `Ready`
- Modify: `app/src/main/java/cz/olda/doday/data/ProviderInbox.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` — the Inbox screen's empty state reads the line
- Test: `app/src/androidTest/java/cz/olda/doday/data/InboxAvailabilityTest.kt`

**Interfaces:**
- Produces: `enum class InboxAvailability { READY, NOT_INSTALLED, NOT_PERMITTED, NO_GOALS_YET }` and `val availability: Flow<InboxAvailability>` on `InboxSource`, defaulting to `flowOf(READY)` so `LocalInbox` and `FakeInbox` need no change beyond compiling.
- Produces: string keys `inbox_no_task_app`, `inbox_no_permission`, `inbox_goals_too_old`.

`NO_GOALS_YET` is the version gate: a task app that has shipped tasks but not goals. Do-day then behaves as if it had no goals rather than learning by exception, which is why the goal sheet can say so instead of opening onto something that cannot be saved.

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(AndroidJUnit4::class)
class InboxAvailabilityTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun clean() = FakeInboxProvider.reset()

    /** No task app on the phone: an authority nothing answers. */
    @Test fun withNoTaskAppItSaysSo() = runBlocking {
        val inbox = ProviderInbox(context, "cz.olda.nothing.provider")

        assertEquals(InboxAvailability.NOT_INSTALLED, inbox.availability.first())
        assertEquals(emptyList<Goal>(), inbox.goals.first())
    }

    /** Different signing keys — a CI build of one app beside a local build of the other. */
    @Test fun aRefusedQueryBlamesThePermissionAndNotTheInstall() = runBlocking {
        FakeInboxProvider.throwSecurity = true
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(InboxAvailability.NOT_PERMITTED, inbox.availability.first())
    }

    @Test fun aProviderWithoutGoalsYetSaysThatInstead() = runBlocking {
        FakeInboxProvider.version = 0
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(InboxAvailability.NO_GOALS_YET, inbox.availability.first())
        assertEquals(emptyList<Goal>(), inbox.goals.first())
    }

    /** Review Focus 3: a cursor short of a column must not take the screen down. */
    @Test fun aCursorMissingAColumnReadsNoGoalsRatherThanThrowing() = runBlocking {
        FakeInboxProvider.omitGoalTitleColumn = true
        FakeInboxProvider.goalRows = listOf(arrayOf(9L, 45, 2, "WEEK", 1L))
        val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

        assertEquals(emptyList<Goal>(), inbox.goals.first())
        assertEquals(InboxAvailability.READY, inbox.availability.first())
    }

    @Test fun everyLineOlderThanTheCardIsCzechAndInStrings() {
        for (id in listOf(R.string.inbox_no_task_app, R.string.inbox_no_permission, R.string.inbox_goals_too_old)) {
            assertTrue(context.getString(id).isNotBlank())
        }
    }
}
```

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.data.InboxAvailabilityTest`
Expected: FAIL — `InboxAvailability` unresolved.

- [ ] **Step 3: Add `InboxAvailability` to the interface with its default**

- [ ] **Step 4: Implement the four cases in `ProviderInbox`**

A null cursor or an unresolved authority is `NOT_INSTALLED`; a `SecurityException` is `NOT_PERMITTED`; a `version` below `InboxContract.GOALS_FROM_VERSION` is `NO_GOALS_YET`; any other throw keeps the last good list and leaves availability `READY`, because one bad refresh is not a broken Inbox. Read every column by `getColumnIndex` and treat `-1` as a row to skip, so a short cursor costs rows and not the screen.

- [ ] **Step 5: Write the three Czech lines and show them**

`inbox_no_task_app` "Úkoly a cíle jsou v aplikaci Úkoly, která tu není", `inbox_no_permission` "Obě aplikace musí být ze stejného zdroje — přeinstaluj jednu z nich", `inbox_goals_too_old` "Tahle verze Úkolů ještě cíle neumí". Wire them into the Inbox screen's existing empty state in `DoDayApp.kt`, chosen by `availability`.

- [ ] **Step 6: Run it to watch it pass, then the whole device suite**

Run: the step 2 command, then `gradlew.bat connectedDebugAndroidTest`
Expected: PASS, 5 tests; then the whole suite green — the interface changed, so `LocalInbox` and `FakeInbox` are both touched.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "feat: four kinds of empty Inbox, and four different reasons"
```

---

### Task 5: Keeping up, within a second

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/ProviderInbox.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/data/ProviderInboxWatchTest.kt`

**Interfaces:**
- Consumes: Tasks 2 and 4.
- Produces: no new signature — `items` and `goals` become flows that re-emit when the provider notifies, built with `callbackFlow` registering one `ContentObserver` per kind with `notifyForDescendants = true` and unregistering on close.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun aChangeInTheTaskAppReachesTheFlow() = runBlocking {
    FakeInboxProvider.goalRows = listOf(arrayOf(9L, "Běh", 45, 2, "WEEK", 1L))
    val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

    val seen = mutableListOf<List<Goal>>()
    val job = launch { inbox.goals.collect { seen += it } }
    withTimeout(2_000) { while (seen.isEmpty()) delay(10) }

    FakeInboxProvider.goalRows = listOf(
        arrayOf(9L, "Běh", 45, 2, "WEEK", 1L),
        arrayOf(10L, "Kino", 90, 1, "MONTH", 1L),
    )
    context.contentResolver.notifyChange(InboxContract.goals(FakeInboxProvider.AUTHORITY), null)

    withTimeout(2_000) { while (seen.last().size < 2) delay(10) }
    job.cancel()
}

/** An observer left registered on a screen he has left is a leak that keeps the flow alive. */
@Test fun theObserverGoesWhenNobodyIsListening() = runBlocking {
    val inbox = ProviderInbox(context, FakeInboxProvider.AUTHORITY)
    val seen = mutableListOf<List<Goal>>()
    val job = launch { inbox.goals.collect { seen += it } }
    withTimeout(2_000) { while (seen.isEmpty()) delay(10) }

    job.cancelAndJoin()
    val afterCancel = seen.size
    context.contentResolver.notifyChange(InboxContract.goals(FakeInboxProvider.AUTHORITY), null)
    delay(300)

    assertEquals(afterCancel, seen.size)
}
```

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.data.ProviderInboxWatchTest`
Expected: FAIL — the flow emits once and never again.

- [ ] **Step 3: Rebuild both flows on `callbackFlow`**

- [ ] **Step 4: Run it to watch it pass**

Run: the step 2 command.
Expected: PASS, 2 tests.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/data/ProviderInbox.kt app/src/androidTest/java/cz/olda/doday/data/ProviderInboxWatchTest.kt
git commit -m "feat: the Inbox keeps up with the task app"
```

---

### Task 6: The widgets read it too

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/widget/WidgetData.kt:78` — goals from `ProviderInbox`, not `LocalInbox`
- Modify: `app/src/main/java/cz/olda/doday/widget/WidgetWatch.kt` — the job's trigger URIs
- Test: `app/src/androidTest/java/cz/olda/doday/widget/WidgetInboxTest.kt`

**Interfaces:**
- Consumes: `ProviderInbox` from Tasks 2–5, `InboxContract` from Task 1.
- Produces: nothing new. `scheduleCalendarWatch` gains the three provider URIs beside `CalendarContract.CONTENT_URI`.

- [ ] **Step 1: Write the failing test**

```kotlin
/** A widget may never throw: no task app is an empty card, not a card off the wallpaper. */
@Test fun withNoTaskAppTheLoaderStillAnswers() = runBlocking {
    assertNotNull(loadWidgetData(context, today, today.plusDays(1), goalsAuthority = "cz.olda.nothing.provider"))
}

@Test fun itTakesItsGoalsFromTheSharedInbox() = runBlocking {
    FakeInboxProvider.goalRows = listOf(arrayOf(9L, "Běh", 45, 2, "WEEK", 1L))

    val data = requireNotNull(
        loadWidgetData(context, today, today.plusDays(1), goalsAuthority = FakeInboxProvider.AUTHORITY),
    )

    assertEquals(listOf("Běh"), data.goals.map { it.title })
}

@Test fun theWatchJobWakesOnTheInboxToo() {
    scheduleCalendarWatch(context)

    val uris = scheduledTriggerUris(context)
    assertTrue(uris.contains(InboxContract.items(InboxContract.DEFAULT_AUTHORITY)))
    assertTrue(uris.contains(InboxContract.goals(InboxContract.DEFAULT_AUTHORITY)))
}
```

`loadWidgetData` gains `goalsAuthority: String = InboxContract.DEFAULT_AUTHORITY`, the same injection `granted` already uses in `WidgetDataTest`. `scheduledTriggerUris` reads the pending job from `JobScheduler.getPendingJob(WATCH_JOB_ID)`.

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.widget.WidgetInboxTest`
Expected: FAIL — `goalsAuthority` unresolved and the job carries one URI.

- [ ] **Step 3: Take the loader's goals from the provider**

- [ ] **Step 4: Add the three URIs to the watch job**

`JobInfo.TriggerContentUri` with `FLAG_NOTIFY_FOR_DESCENDANTS` for items, goals and tasks, beside the calendar's. Keep the existing settle window — a sync that rewrites fifty rows should wake the cards once.

- [ ] **Step 5: Run it to watch it pass, then every widget test**

Run: the step 2 command, then `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=cz.olda.doday.widget`
Expected: PASS both.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "feat: the home screen reads the shared Inbox"
```

---

### Task 7: Throw the switch, and move the goals he already typed

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/InboxMove.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/calendar/CalendarStoreProvider.kt:90` — `rememberInbox()` returns `ProviderInbox`
- Test: `app/src/androidTest/java/cz/olda/doday/data/InboxMoveTest.kt`

**Interfaces:**
- Consumes: everything above.
- Produces: `suspend fun moveGoalsOnce(context: Context, from: InboxSource, to: InboxSource, flag: DataStore<Preferences> = context.inboxStore): Int` — returns how many it moved, 0 when it did nothing. The flag is `booleanPreferencesKey("goals_moved")` in Do-day's existing `inbox` store, beside the goals it is moving.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun itMovesEveryLocalGoalThroughTheProviderOnce() = runBlocking {
    val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
    val provider = ProviderInbox(context, FakeInboxProvider.AUTHORITY)

    assertEquals(1, moveGoalsOnce(context, local, provider, flag = testStore))
    assertEquals("Běh", FakeInboxProvider.writes.single().values?.getAsString("title"))
}

@Test fun itNeverRunsTwice() = runBlocking {
    val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
    val provider = ProviderInbox(context, FakeInboxProvider.AUTHORITY)
    moveGoalsOnce(context, local, provider, flag = testStore)

    assertEquals(0, moveGoalsOnce(context, local, provider, flag = testStore))
}

/** No provider, no move, and no flag — so it tries again next time he starts the app. */
@Test fun withNoTaskAppItMovesNothingAndStaysUnflagged() = runBlocking {
    val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
    val absent = ProviderInbox(context, "cz.olda.nothing.provider")

    assertEquals(0, moveGoalsOnce(context, local, absent, flag = testStore))
    assertEquals(1, moveGoalsOnce(context, local, ProviderInbox(context, FakeInboxProvider.AUTHORITY), flag = testStore))
}

/** The kept copy is a safety copy. Nothing here deletes it. */
@Test fun itLeavesTheLocalGoalsWhereTheyAre() = runBlocking {
    val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))
    moveGoalsOnce(context, local, ProviderInbox(context, FakeInboxProvider.AUTHORITY), flag = testStore)

    assertEquals(1, local.goals.first().size)
}

/** A provider that has not shipped goals yet is not the moment to move them. */
@Test fun itWaitsForAProviderThatKnowsGoals() = runBlocking {
    FakeInboxProvider.version = 0
    val local = FakeInbox(initialGoals = listOf(Goal("l1", "Běh", 45, 2, GoalPeriod.WEEK)))

    assertEquals(0, moveGoalsOnce(context, local, ProviderInbox(context, FakeInboxProvider.AUTHORITY), flag = testStore))
}
```

`testStore` is a `DataStore` of this test's own, never Do-day's real `inbox` store — a device run that dies part way through must not leave Olda's own flag set. Build it the way `SettingsStoreTest` borrows its keys.

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.data.InboxMoveTest`
Expected: FAIL — `moveGoalsOnce` unresolved.

- [ ] **Step 3: Write `moveGoalsOnce`**

Returns 0 without setting the flag unless `to.availability.first() == READY`.

- [ ] **Step 4: Switch `rememberInbox()` and call the move**

`rememberInbox()` returns `ProviderInbox(context)`. The move runs once from a `LaunchedEffect` keyed on the application context, with `LocalInbox(context)` as `from`.

- [ ] **Step 5: Run it to watch it pass, then everything**

Run: the step 2 command, then `gradlew.bat testDebugUnitTest` and `gradlew.bat connectedDebugAndroidTest`
Expected: PASS; both suites green. Report the totals.

- [ ] **Step 6: Install the release build and check the smoothness rule**

Run: `gradlew.bat installRelease`
Expected: BUILD SUCCESSFUL. Note in the commit that on a phone whose task app is debug-signed and whose Do-day is release-signed, the permission is refused and `NOT_PERMITTED` is the correct screen — that is Task 4 working, not a bug.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "feat: one Inbox, and the goals he typed come with it"
```
