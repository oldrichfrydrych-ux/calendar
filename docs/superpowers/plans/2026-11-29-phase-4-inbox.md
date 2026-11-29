# Phase 4 — Inbox Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Inbox tab shows how Olda is keeping his weekly and monthly routine, counted from the calendar he already keeps, with free time as bars and one suggested slot for whatever is short.

**Architecture:** Counting and suggesting are pure functions in their own files, each unit-tested at a fixed instant — the Compose layer only calls them. Goals live behind `InboxSource` beside the captured items, so Phase 6 can hand both to the task app. The screen reads **one** calendar window covering the week, the month and four weeks of history, against a clock frozen when the tab opens.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, DataStore (the existing `LocalInbox` store).

**Spec:** `docs/superpowers/specs/2026-11-29-phase-4-inbox-design.md`

## Global Constraints

- Czech user-facing text only, and only in `res/values/strings.xml`. Identifiers in English.
- No `android.*` and no `Context` in `GoalProgress.kt`, `Suggest.kt` or the shared `fold`.
- Motion only on `Motion.quick()` / `move()` / `playful()`; no new row in the Motion table.
- No new dependency.
- `InboxSource` is the seam: nothing in the screens may reach past it for a goal.
- The free-time window comes from `CalendarSettings.freeWindow`; the bars and the gaps use it.
- A week is Monday to Sunday, via `DayFormats.weekStart()`.
- The shell's + stays the capture button on every tab. Goals are added by a row on the screen.
- A goal's progress counts events **booked** in the period, past or ahead, all-day included.
- Nothing is ever written without the editor and a calendar Olda picks.

## Review Focus

1. **A week that straddles a month** (30 November – 6 December): the one window must cover the week *and* the whole month, and a `MONTH` goal's count must not be clipped to the week. Pinned in Tasks 2 and 5.
2. **A needle that matches more than he meant** — "Gym" also catches "Gymnázium". It counts, and the expanded row must show it, because that is the only way he can tell why a number is wrong. Pinned in Tasks 2 and 6.
3. **A day he is away.** A non-routine all-day event takes no free minutes, so the bar is long and the day looks wide open; no suggestion may land there. Pinned in Task 4.
4. **Two goals wanting the same gap.** Fewest remaining first, and the second must not be offered the same hour. Pinned in Task 4.
5. **An accepted suggestion must carry his Settings reminder default**, not `EventDraft`'s inherited ten minutes — which the captured-item path gets wrong today too. Pinned in Task 8.

---

### Task 1: A goal, stored

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/InboxSource.kt`
- Modify: `app/src/main/java/cz/olda/doday/data/LocalInbox.kt`
- Modify: `app/src/sharedTest/java/cz/olda/doday/data/FakeInbox.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/data/LocalInboxTest.kt` (extend)
- Test: `app/src/test/java/cz/olda/doday/data/FakeInboxTest.kt` (extend)

**Interfaces:**
- Produces: `data class Goal(val id: String, val title: String, val lengthMinutes: Int, val timesPerPeriod: Int, val period: GoalPeriod)`; `enum class GoalPeriod { WEEK, MONTH }`; on `InboxSource`: `val goals: Flow<List<Goal>>`, `suspend fun addGoal(goal: Goal)`, `suspend fun updateGoal(goal: Goal)`, `suspend fun removeGoal(id: String)`.
- Consumes: nothing.

`Goal` lives in `InboxSource.kt` beside `InboxItem`: one file for what the Inbox is made of, which is also what Phase 6 hands over. `LocalInbox` writes them as a JSON array under a `goals` key in its existing store, `period` as its `name`.

- [ ] **Step 1: Write the failing device tests.** In `LocalInboxTest`:
  - `aGoalSurvivesBeingStored` — add `Goal("g1", "Gym", 90, 2, GoalPeriod.WEEK)`, read it back through a second `LocalInbox`, every field equal.
  - `aGoalCanBeChanged` — `updateGoal` with the same id and `timesPerPeriod = 3` leaves one goal, counting three.
  - `aGoalCanBeRemoved`.
  - `goalsAndItemsDoNotDisturbEachOther` — add an item and a goal; both read back.
  In `FakeInboxTest`: `theFakeHoldsGoalsToo` — add, update, remove against `FakeInbox`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --rerun-tasks` and `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL (unresolved `Goal`).
- [ ] **Step 3: Implement** the model, the four members on `InboxSource`, their `LocalInbox` persistence and their `FakeInbox` equivalents. `toItems`-style tolerance: unreadable stored goals give an empty list rather than throwing, as the items already do.
- [ ] **Step 4:** Run both suites. Expected: PASS, every existing Inbox test included.
- [ ] **Step 5: Commit** "feat: a goal is a name, a length and how often".

---

### Task 2: Counting from his own calendar

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/format/Fold.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/quickadd/QuickAdd.kt` (its private `fold`)
- Modify: `app/src/main/java/cz/olda/doday/ui/icon/EventIcon.kt` (its private `fold`)
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/GoalProgress.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/inbox/GoalProgressTest.kt`

**Interfaces:**
- Consumes: Task 1's `Goal`, `GoalPeriod`.
- Produces: `fun String.folded(): String` in `ui/format/Fold.kt` — accents stripped, lower case, same length as the input; `fun periodOf(goal: Goal, today: LocalDate): ClosedRange<LocalDate>`; `fun counted(goal: Goal, instances: List<EventInstance>, period: ClosedRange<LocalDate>): List<EventInstance>`.

- [ ] **Step 1: Write the failing unit tests.** In `GoalProgressTest`, with 1 December 2026 (a Tuesday) as today:
  - `aWeekRunsMondayToSunday` — `periodOf` for a `WEEK` goal gives 30 November … 6 December.
  - `aMonthRunsEndToEnd` — for a `MONTH` goal, 1 … 31 December.
  - `aNeedleCatchesHisOwnTitles` — a goal named "Matematika" counts an event titled "Ráno · Matematika"; one named "Gym" counts "Gym" and "Gym s Petrem".
  - `accentsAndCaseDoNotMatter` — "gym" counts "GYM" and "Gým".
  - `anEventOutsideThePeriodDoesNotCount`.
  - `aBookedFutureEventCounts` — an event on Friday counts on Tuesday.
  - `anAllDayEventCounts`.
  - `itCountsTheEventsNotJustHowMany` — the returned list is the instances themselves, sorted by start. (Review Focus 2: this is what the screen shows him.)
  - `aNeedleThatMatchesMoreThanHeMeantStillCounts` — "Gym" counts "Gymnázium", and the returned list contains it. (Review Focus 2.)
  - `aBlankNeedleCountsNothing` — a goal with a blank title counts no events, even though every string contains "".
  - `aWeekStraddlingAMonthIsStillTheWeek` — for a `WEEK` goal with today = 1 December, an event on 30 November counts. (Review Focus 1.)
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: FAIL.
- [ ] **Step 3: Implement `Fold.kt`** and have `QuickAdd` and `EventIcon` call it instead of their own copies, then implement `periodOf` and `counted`. `folded()` keeps the length, which is what makes `QuickAdd`'s span offsets point at the right characters.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: PASS, including every `QuickAddTest` and icon test unchanged.
- [ ] **Step 5: Commit** "feat: a goal's progress, counted from the calendar he keeps".

---

### Task 3: The gaps, and the hour a goal prefers

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/Suggest.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/inbox/GapsTest.kt`

**Interfaces:**
- Consumes: `FreeWindow`, `isRoutine(instance, choices)`, `EventInstance.occursOn`.
- Produces: `fun gaps(day: LocalDate, instances: List<EventInstance>, from: LocalDateTime, window: FreeWindow): List<ClosedRange<LocalTime>>`; `fun preferredHour(past: List<EventInstance>, from: LocalDateTime): LocalTime?`.

- [ ] **Step 1: Write the failing unit tests.** In `GapsTest`, window 06:00–22:00:
  - `anEmptyDayIsOneGap` — a later day gives 06:00 … 22:00.
  - `anEventSplitsTheDay` — 16:00–18:00 gives 06:00–16:00 and 18:00–22:00.
  - `todayStartsAtTheClock` — with `from` at 14:30 on that day, the first gap starts 14:30.
  - `aDayAlreadyOverHasNoGaps`.
  - `anEventOutsideTheWindowTakesNothing` — 05:00–06:00 leaves the whole window.
  - `touchingEventsLeaveNoSliver` — 16:00–17:00 and 17:00–18:00 give two gaps, not three.
  - `preferredHourIsTheMedianOfWhatWasBooked` — starts 18:00, 18:30, 17:30 give 18:00.
  - `preferredHourTakesTheLaterMiddleOfAnEvenNumber` — 17:00 and 18:00 give 18:00.
  - `preferredHourIgnoresAllDayOccurrences` — one all-day occurrence (start 00:00) beside three evening ones does not drag it to midnight.
  - `preferredHourIgnoresWhatIsStillAhead` — only occurrences starting before `from` count.
  - `preferredHourIsNullWithNoHistory`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: FAIL.
- [ ] **Step 3: Implement** both. `gaps` sorts and merges the day's timed instances clipped to the window, as `freeMinutesOn` already does, and returns what is left between them.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: where a day is actually free, and when a goal usually happens".

---

### Task 4: One slot per short goal

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/inbox/Suggest.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/inbox/SuggestTest.kt`

**Interfaces:**
- Consumes: Task 3's `gaps`, `preferredHour`; Task 2's `counted`; `snappedMinute` from `ui/day/Resize.kt`.
- Produces: `fun suggest(goal: Goal, days: List<LocalDate>, instances: List<EventInstance>, choices: CalendarChoices, taken: List<LocalDateTime>, from: LocalDateTime, window: FreeWindow): LocalDateTime?` — null when nothing fits; `fun slots(goals: List<Goal>, counted: (Goal) -> Int, instances: List<EventInstance>, choices: CalendarChoices, from: LocalDateTime, window: FreeWindow): Map<String, LocalDateTime?>` — one slot per short goal by id, which is where the cross-goal order lives so the screen does not have to know it.

The rules, in this order: never in the past, never outside the window, never a gap shorter than `lengthMinutes`; never a day holding a non-routine all-day event; the earliest day whose gaps can hold the goal at `preferredHour` wins; failing that the earliest day with any long-enough gap, preferring one starting after 17:00; within a gap the slot is `preferredHour` snapped to the quarter hour, or the gap's start when the preferred hour leaves too little room; never a slot already in `taken`.

- [ ] **Step 1: Write the failing unit tests.** In `SuggestTest`:
  - `itPrefersTheHourTheGoalUsuallyHas` — history at 18:00, Tuesday free only 09:00–12:00, Wednesday free all evening: Wednesday 18:00. (Day first, then hour, in one assertion.)
  - `withNoHistoryItTakesTheEvening` — the earliest day's first gap that fits after 17:00.
  - `withNoEveningItTakesWhatThereIs` — a day free only 09:00–11:00 gives 09:00.
  - `aGapTooShortIsNotOffered` — a 40-minute gap for a 90-minute goal is skipped.
  - `nothingThatFitsGivesNull` — every gap shorter than the goal gives null.
  - `aDayHeIsAwayGetsNothing` — a non-routine all-day event on the only free day gives null; the same day with a *routine* all-day event still gives a slot. (Review Focus 3.)
  - `itNeverOffersASlotAlreadyTaken` — the preferred hour in `taken` moves the slot to the next fit. (Review Focus 4.)
  - `aMonthGoalLooksPastThisWeek` — `days` spanning the rest of the month places a slot after Sunday when the week is full.
  - `theSlotSnapsToTheQuarterHour` — a preferred hour of 18:07 gives 18:00.
  - `aPreferredHourTooLateInItsGapFallsBackToTheGapStart` — gap 17:00–18:00, preferred 17:45, 90-minute goal → 17:00 is not long enough either, so the day is skipped; a 45-minute goal → 17:00.
  - `theGoalWithLeastRoomToMoveGetsTheGap` — two 90-minute goals, one 90-minute gap in the whole week, one goal missing one occurrence and the other missing three: `slots` gives the gap to the one missing one, and the other's slot is null. (Review Focus 4, the ordering half.)
  - `aMetGoalGetsNoSlotFromSlots` — a goal already at its target is absent from the map rather than mapped to null, so the screen cannot show it a chip by accident.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: FAIL.
- [ ] **Step 3: Implement `suggest` and `slots`.** `slots` orders the short goals by how many occurrences they are missing, fewest first, then by length, longest first, and threads each answer into the next call's `taken`.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: a slot a goal would actually fit in".

---

### Task 5: One window, one frozen clock

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/InboxWeek.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/inbox/InboxWeekTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/inbox/InboxDataTest.kt`

**Interfaces:**
- Produces: `data class InboxWeek(val days: List<LocalDate>, val from: LocalDate, val toExclusive: LocalDate)`; `fun inboxWeek(today: LocalDate): InboxWeek` — `days` is this Monday…Sunday, and `from`/`toExclusive` cover `min(monthStart, monday.minusWeeks(4))` … `max(monthEnd, sunday).plusDays(1)`.
- Consumes: `weekOf`, `CalendarStore.load`, `store.changes()`.

- [ ] **Step 1: Write the failing unit tests.** In `InboxWeekTest`, today = 1 December 2026:
  - `theWeekIsMondayToSunday` — 30 November … 6 December, seven days.
  - `theWindowCoversTheMonthAndFourWeeksBack` — `from` is 2 November (four weeks before 30 November), `toExclusive` is 1 January.
  - `aWeekStraddlingAMonthIsCoveredWhole` — today = 2 December with the week starting 30 November: `from` is on or before 30 November and `toExclusive` after 31 December. (Review Focus 1.)
  - `aWeekAtTheEndOfAMonthReachesIntoTheNext` — today = 31 December 2026: `toExclusive` is after the Sunday that follows.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --rerun-tasks`. Expected: FAIL.
- [ ] **Step 3: Implement `inboxWeek`**, and in `DoDayApp` load that one window for the Inbox tab, keyed on the window and the ticks, re-read on `store.changes()`, with the clock frozen when the tab is entered — `val inboxNow = remember(selected) { now }`, by the same reasoning `EditorSheet` freezes its own.
- [ ] **Step 4: Write the failing device test.** `InboxDataTest.theScreenCountsWhatIsInTheStore` — a `FakeEventSource` holding two "Gym" events this week and a `FakeInbox` holding the Gym goal; the Inbox tab shows "2 ze 2". And `aSavedEventIsCountedAtOnce` — the source gains a third and emits a change; the row re-reads.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL, then PASS after the wiring.
- [ ] **Step 6: Commit** "feat: the Inbox asks the calendar once".

---

### Task 6: The screen

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/FreeBars.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/GoalRow.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/inbox/InboxScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/androidTest/java/cz/olda/doday/ui/inbox/InboxTest.kt` (`anEmptyInboxSaysSo`)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/inbox/InboxGoalsTest.kt`

**Interfaces:**
- Consumes: Tasks 2-5, and Task 4's `slots` for every chip on the screen.
- Produces: `@Composable fun FreeBars(days: List<LocalDate>, minutesOf: (LocalDate) -> Int)`; `@Composable fun GoalRow(goal: Goal, done: List<EventInstance>, slot: LocalDateTime?, expanded: Boolean, onExpand: () -> Unit, onAccept: (LocalDateTime) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit)`; tags `goal-<id>`, `goal-slot-<id>`, `goal-count-<id>`, `goal-counted-<eventId>`, `goal-edit-<id>`, `goal-delete-<id>`, `bar-<date>`, `inbox-new-goal`.
- Strings: `inbox_free_this_week`, `inbox_regularly`, `inbox_someday`, `inbox_new_goal`, `inbox_no_slot`, `inbox_goal_count_one/few/many`.

- [ ] **Step 1: Write the failing device tests.** `InboxGoalsTest`, driving the shell as `InboxTest` does:
  - `aGoalShowsItsCount` — one "Gym" event this week against a goal of two: `goal-count-g1` reads "1 ze 2 tento týden".
  - `aGoalRowOpensToWhatCounted` — tap `goal-g1`; `goal-counted-<id>` for the counted event exists. (Review Focus 2.)
  - `aShortGoalShowsItsSlot` — `goal-slot-g1` exists and reads a weekday and an hour.
  - `aMetGoalShowsNoSlot` — two of two: `goal-slot-g1` does not exist and neither does the "nevejde se" line.
  - `aGoalWithNowhereToGoSaysSo` — a week with no gap long enough: `goal-slot-g1` does not exist and `R.string.inbox_no_slot` is displayed.
  - `theBarsAreOnePerDayOfTheWeek` — seven `bar-<date>` nodes.
  - `theSomedayListIsStillThere` — a captured item's row and its delete.
  - `theScreenIsThereWithNothingCaptured` — no items: the bars and *Pravidelně* are still displayed. (`anEmptyInboxSaysSo` becomes "the *Někdy* section says so".)
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement `FreeBars`** — one bar per day, height or width from `minutesOf`, scaled to the longest, not clickable.
- [ ] **Step 4: Implement `GoalRow`** — the ring (`done.size` over `goal.timesPerPeriod`) animating its fill on `Motion.move()`, the count through `CzechCount`, the chip or the "nevejde se" line, and the expansion on `expandVertically(Motion.move(IntSize.VisibilityThreshold)) + fadeIn(Motion.quick())` - the Settings sheet's own calendar-row pattern - carrying the counted events with **Upravit** and **Smazat**.
- [ ] **Step 5: Rebuild `InboxScreen`** as the three sections plus the `inbox-new-goal` row, dropping its early return on an empty list.
- [ ] **Step 6:** Run both suites. Expected: PASS.
- [ ] **Step 7: Commit** "feat: the Inbox shows how the week is going".

---

### Task 7: Adding and changing a goal

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/GoalSheet.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/inbox/InboxScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/inbox/GoalSheetTest.kt`

**Interfaces:**
- Consumes: Task 1's `Goal`; `Picked`/`Choice` from `ui/common/Picked.kt`.
- Produces: `@Composable fun GoalSheet(visible: Boolean, editing: Goal?, onSave: (Goal) -> Unit, onDismiss: () -> Unit)`; tags `goal-sheet`, `goal-sheet-title`, `goal-sheet-length`, `goal-sheet-times`, `goal-sheet-period`, `goal-sheet-save`.
- Strings: `goal_title`, `goal_length`, `goal_times`, `goal_period`, `goal_period_week`, `goal_period_month`, `goal_save`.

- [ ] **Step 1: Write the failing device tests.** `GoalSheetTest`:
  - `aNewGoalCanBeAdded` — tap `inbox-new-goal`, type "Gym", pick 90 minutes, pick twice, pick week, save: the `FakeInbox` holds it with those values and a non-blank id.
  - `aBlankTitleCannotBeSaved` — `goal-sheet-save` is not enabled with an empty title.
  - `zeroTimesCannotBeSaved` — the count choices start at one. (A ring divided by zero.)
  - `anExistingGoalOpensFilledIn` — tap `goal-edit-g1`: the sheet shows "Gym", 90, 2, week.
  - `changingAGoalKeepsItsId` — save after a change: one goal, same id, new values.
  - `aGoalCanBeDeleted` — `goal-delete-g1` leaves no goals.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement `GoalSheet`** — four `Picked` rows and a text field, in the shape `EditorSheet` and `SettingsSheet` already use; lengths 15/30/45/60/90/120 minutes, counts 1–7, week or month.
- [ ] **Step 4: Wire it** into `InboxScreen` for the new-goal row and for a row's Upravit, and `removeGoal` for Smazat.
- [ ] **Step 5:** Run both suites. Expected: PASS.
- [ ] **Step 6: Commit** "feat: a goal he can type, change and delete".

---

### Task 8: Accepting a slot

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/inbox/AcceptSlotTest.kt`

**Interfaces:**
- Consumes: Task 6's `onAccept`; `EditorSheet(editing = …, defaultReminderMinutes = …)`.
- Produces: nothing new. The accepted slot becomes an `EventDraft` with no id, the goal's title, the slot as start and `start + lengthMinutes` as end.

**The reminder default.** A prefilled draft currently reaches `EditorState` as `editing`, which takes `editing.reminderMinutes` — `EventDraft`'s own default of ten — so his Settings default is bypassed. The captured-Inbox-item path has the same bug. Both are fixed here, in one place: a draft with no `eventId` takes the Settings default.

- [ ] **Step 1: Write the failing device tests.** `AcceptSlotTest`:
  - `acceptingASlotOpensTheEditorOnIt` — tap `goal-slot-g1`: the editor shows the goal's title, the slot's time, and an end one length later.
  - `acceptingASlotWritesNothingByItself` — after the tap, `FakeEventWriter.saved` is empty.
  - `savingItMakesTheEvent` — pick a calendar, save: the draft has the goal's title and the slot's start.
  - `anAcceptedSlotTakesHisDefaultReminder` — with 30 minutes stored in settings, the saved draft carries 30, not 10. (Review Focus 5.)
  - `aCapturedItemTakesHisDefaultReminderToo` — the same assertion through the Inbox item path. (Review Focus 5.)
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement** the accept path and the reminder fix.
- [ ] **Step 4:** Run both suites. Expected: PASS.
- [ ] **Step 5: Commit** "feat: accepting a slot, with the reminder he actually set".

---

### Task 9: Check on the phone

**Files:**
- Modify: `docs/design.md`

- [ ] **Step 1: His real goals.** Add Gym, "10 minut pro sebe" and "Týdenní audit" with their real lengths and counts, and check the counts against what he knows he did this week.
- [ ] **Step 2: A wrong count.** Open a row that looks wrong and see which events it counted; narrow the goal's name and watch the count change.
- [ ] **Step 3: The slots.** Judge each suggestion: is it a time he would choose, in a gap that is really free? Accept one and check the event, its length and its reminder.
- [ ] **Step 4: A day away.** Put a non-routine all-day event on a free day and confirm no slot is offered there.
- [ ] **Step 5: The bars**, against Týden's figure for the same week.
- [ ] **Step 6: A release build** — the ring's animation, the expansion, the bars.
- [ ] **Step 7: Update `docs/design.md`** — the Inbox row in the Screens table, the Roadmap's Phase 4 line, and a carried list: no "Najít čas", no tappable bars, no dragging (Phase 5), no streaks, and the suggester being stricter about all-day events than the free-hours figure beside it. Commit "docs: Phase 4 checked on the phone".
