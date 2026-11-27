# Phase 3 — Create + edit — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Do-day can create, edit, resize and delete events — including one occurrence of a repeating series — from a Czech quick-add line and an editor sheet, and a line with no calendar becomes an Inbox item.

**Architecture:** A write seam first (`EventWriter` + `EditScope`, faked in `sharedTest`), because nothing can fake a write today. The quick-add parser is pure Kotlin over an ordered list of recognisers. One editor sheet serves create and edit; one scope dialog serves the sheet, the detail screen's delete and the drag in Den, driven by a single `EditScope`. The three recurring writes live in `CalendarRepository` and are the only part tested against the provider itself, on a throwaway local calendar.

**Tech Stack:** Kotlin, Compose (BOM 2026.11.01 / material3 1.5.0), Navigation Compose, DataStore, `CalendarContract`. No new dependency.

**Spec:** `docs/superpowers/specs/2026-11-27-phase-3-create-edit-design.md`

## Global Constraints

- Czech user-facing text only, and only in `res/values/strings.xml`. Identifiers in English.
- No `android.*` import and no `Context` in the parser or any other core logic.
- All motion on Quick / Move / Playful from `ui/motion/Motion.kt`; no hand-picked durations. The sheet's motion is `docs/design.md` → Motion's "Add" row: `sharedBounds` from the button to the sheet, `imePadding`, keyboard and sheet moving together.
- Smoothness judged in a release build (`gradlew.bat installRelease`); everything must work with Android's "Remove animations" on.
- No new library or permission beyond `WRITE_CALENDAR`, which is already declared in the manifest.
- A recurring event must carry `DURATION` and no `DTEND`, or the provider rejects it.
- Device tests never write to Olda's own calendars: provider writes are tested against a calendar made by `CalendarRepository.createLocalCalendar()` and removed afterwards.
- Fixed values from the spec: snap to **15 minutes**, shortest event **15 minutes**, default length **1 hour**, reminder offsets **none / at the time / 10 min / 30 min / 1 h / 1 day** with **none** the default for a new event, repeats **none / daily / weekly / monthly / yearly**, Undo window **5 seconds** during which nothing is written.
- The quick-add vocabulary is the spec's table; Czech only, no `#tag`, no English.

## Review Focus

1. **An all-day occurrence of a repeating event.** A birthday's instance time is UTC midnight, not local; an exception written with a local instant lands on the wrong day or nowhere. Pinned in Task 5.
2. **"This and following" on the *first* occurrence.** Truncating the original with `UNTIL` before its own start would leave an empty series behind; it has to become a plain series update instead. Pinned in Task 5.
3. **A time with no day at all** — `v 15 porada`, which the spec's table does not cover. It must mean today when 15:00 is still ahead and tomorrow once it has passed, never a date in the past. Pinned in Task 2.
4. **A series with `COUNT` in its rule.** A split must not leave two series that together run more times than the original. Pinned in Task 5.
5. **A calendar that is gone or read-only by the time Save is pressed** — removed in Android's settings while the sheet was open. It must report a failure, not look like a save. Pinned in Task 3.

---

### Task 1: The write seam, and the permission to use it

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/EventWriter.kt`
- Create: `app/src/sharedTest/java/cz/olda/doday/data/FakeEventWriter.kt`
- Modify: `app/src/main/java/cz/olda/doday/data/CalendarRepository.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/permission/CalendarPermission.kt`
- Test: `app/src/test/java/cz/olda/doday/data/FakeEventWriterTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/permission/CalendarPermissionTest.kt` (extend)

**Interfaces:**
- Produces: `enum class EditScope { OCCURRENCE, THIS_AND_FOLLOWING, ALL }`; `interface EventWriter { suspend fun loadDraft(eventId: Long): EventDraft?; suspend fun save(draft: EventDraft, scope: EditScope, occurrenceStart: Long?): Long; suspend fun delete(eventId: Long, scope: EditScope, occurrenceStart: Long?) }`, implemented by `CalendarRepository`; `FakeEventWriter`, which records every call and answers from a map.
- Consumes: `EventDraft`, `CalendarRepository.save/delete` as they are today.

- [ ] **Step 1: Write the failing unit test.** `FakeEventWriterTest`: `itRecordsWhatItWasAskedToSave` and `itAnswersADraftItWasGiven` — the fake is what every later task's tests lean on, so it gets its own.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL, unresolved reference `FakeEventWriter`.
- [ ] **Step 3: Implement `EventWriter.kt` and `FakeEventWriter`.** `CalendarRepository` implements the interface; for this task `OCCURRENCE` and `THIS_AND_FOLLOWING` throw `NotImplementedError` — Task 5 fills them in, and a stub that silently wrote the series instead is the exact fault this phase exists to prevent.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Request the write permission.** `CalendarPermission` asks for `READ_CALENDAR` and `WRITE_CALENDAR` together (`launcher.launch(arrayOf(...))` with `RequestMultiplePermissions`), and `check()` requires both. With read already granted, the system grants write without a dialog.
- [ ] **Step 6: Extend `CalendarPermissionTest`:** `accessMeansBothReadingAndWriting` — the state reports granted only when both are held.
- [ ] **Step 7:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 8: Commit** "feat: a seam for writing, and permission to use it".

---

### Task 2: The quick-add parser

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/quickadd/QuickAdd.kt` (pure)
- Test: `app/src/test/java/cz/olda/doday/ui/quickadd/QuickAddTest.kt`

**Interfaces:**
- Produces: `enum class SpanKind { DAY, TIME, RANGE, LENGTH }`; `data class QuickAddSpan(val range: IntRange, val kind: SpanKind)`; `data class QuickAdd(val title: String, val start: LocalDateTime?, val end: LocalDateTime?, val spans: List<QuickAddSpan>)`; `fun parseQuickAdd(text: String, now: LocalDateTime, prefill: LocalDateTime, ignore: List<IntRange> = emptyList()): QuickAdd`.
- Consumes: nothing. `prefill` is the day and time the + button offered; `ignore` is the spans Olda has tapped back into plain text.

- [ ] **Step 1: Write the failing unit tests.** In `QuickAddTest`, with `now` fixed at Thursday 2026-11-26 09:00 and `prefill` at the same day 10:00:
  - `theThreeLinesHeGaveUs` — one assertion each: `zítra v 15 porada` → title "porada", start 2026-11-27T15:00, end 16:00; `gym v pondělí 18-19:30` → title "gym", start 2026-11-30T18:00, end 19:30; `zubař 3.12. v 9` → title "zubař", start 2026-12-03T09:00, end 10:00.
  - `theTitleCanSitAtEitherEnd` — the same event typed `porada zítra v 15` parses identically to `zítra v 15 porada`.
  - `aTimeWithNoDayMeansTodayOrTomorrow` — `v 15 porada` at 09:00 → today 15:00; the same line with `now` at 16:00 → tomorrow 15:00. (Review Focus 3.)
  - `aWeekdayAlreadyStartedMeansNextWeek` — `v pondělí 18` with `now` on Monday 19:00 → the following Monday; with `now` on Monday 08:00 → today.
  - `aBareDateTakesTheNextOneAhead` — `3.12.` with `now` in December 2026 after the 3rd → 2026-12-03 of the *next* year; `3. 12.` and `3.12.2026` parse the same as `3.12.`.
  - `aRangeBeatsALength` — `18-19:30 na 1 h` → end 19:30.
  - `aLengthWithoutAnEnd` — `zítra v 15 porada na 90 min` → end 16:30.
  - `onlyATitleTakesThePrefill` — `zubař` → start = `prefill`, end one hour later, title "zubař".
  - `nothingRecognisedIsAllTitle` — `oběd s Martinem u Kateřiny` → the whole line is the title, start = `prefill`.
  - `theSpansCoverWhatItUnderstood` — for `zítra v 15 porada`, the spans are DAY over `zítra` and TIME over `v 15`, and the title is what is left.
  - `anIgnoredSpanGoesBackIntoTheTitle` — parsing `zítra v 15 porada` with the DAY span in `ignore` gives title "zítra porada" and start on the prefill's day.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** Ordered recognisers over the line, each consuming its span: explicit date, relative day word, weekday name, time range, single time, length. The weekday recogniser needs the time result, so resolve the time first and re-resolve the day against it. Diacritics folded as `ui/icon/EventIcon.kt` already does.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: the Czech quick-add line".

---

### Task 3: The editor sheet, for a new one-off event

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/editor/EditorState.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorSheetTest.kt`

**Interfaces:**
- Consumes: Tasks 1 and 2; `SettingsSource`, `CalendarStore.calendarsWithChoices`, `rememberNow`.
- Produces: `@Composable fun EditorSheet(visible: Boolean, writer: EventWriter, ...)` tagged `screen-editor`; fields tagged `editor-title`, `editor-line`, `editor-start`, `editor-end`, `editor-allday`, `editor-repeat`, `editor-reminder`, `editor-calendar`, `editor-place`, `editor-notes`, `editor-save`; `fun prefillFor(level: CalendarLevel?, day: LocalDate, now: LocalTime): LocalDateTime`.
- Strings: `editor_title_new`, `editor_line_hint`, `editor_save`, `editor_calendar`, `editor_calendar_none`, `editor_place`, `editor_notes`, `editor_all_day`, `editor_failed`.

- [ ] **Step 1: Write the failing device tests.** In `EditorSheetTest`, with a `FakeEventWriter`:
  - `theSheetOpensFromTheAddButton` — tap `add`, `screen-editor` is displayed.
  - `aTypedLineFillsTheFields` — type `zítra v 15 porada`, the title field reads "porada" and the start field reads tomorrow 15:00.
  - `theCalendarStartsEmpty` — `editor-calendar` shows `editor_calendar_none`.
  - `savingWithACalendarWritesTheEvent` — pick the one writable calendar, save: the fake recorded one draft with that calendar id, scope `ALL`, and the sheet closed.
  - `onlyWritableCalendarsAreOffered` — with one writable and one read-only `DeviceCalendar` ticked, the picker lists one.
  - `aSaveThatFailsSaysSo` — a writer that throws: `editor_failed` is displayed and the sheet stays open. (Review Focus 5.)
  - `theDayComesFromWhereYouWere` — opened over Měsíc with 17 December selected, the start field reads 17 December.
  - `tappingARecognisedWordGivesItBackToTheTitle` — type `zítra v 15 porada`, tap the coloured `zítra`: the title field reads "zítra porada" and the start field falls back to the prefilled day. This is the sheet's half of the behaviour `docs/design.md` → Motion already promises; Task 2 covers the parser's half.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement the sheet.** Quick-add line at the top re-parsing on every change, the fields under it, `editor-save` enabled whenever the title is non-blank. Rises from + as `docs/design.md` → Motion says. Repeat and reminder fields are drawn but left for Task 4; the calendar-less save is Task 9.
- [ ] **Step 4: Wire it into `DoDayApp`** — `onAdd` opens it, `addEnabled = true` at last, and `prefillFor` reads the shell's `level` and `selectedDay`.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 6: Commit** "feat: the editor sheet".

---

### Task 4: Czech words, and the repeat and reminder fields

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/CalendarRepository.kt` (`Repeat`)
- Modify: `app/src/main/java/cz/olda/doday/data/Settings.kt` (`reminderLabel`)
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/data/RepeatTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorSheetTest.kt` (extend)

**Interfaces:**
- Produces: `Repeat` carries `@StringRes val labelRes: Int` instead of its English `label`; `fun reminderOffsets(): List<Int>` = `listOf(-1, 0, 10, 30, 60, 1440)` with `-1` meaning none.
- Strings: `repeat_none`, `repeat_daily`, `repeat_weekly`, `repeat_monthly`, `repeat_yearly`, `reminder_none`, `reminder_at_time`, `reminder_minutes`, `reminder_hour`, `reminder_day`.

- [ ] **Step 1: Write the failing unit test.** `RepeatTest`: `everyRepeatHasACzechLabel` — every entry's `labelRes` is non-zero and distinct; `aComplexRuleStillReadsAsItsFrequency` — `fromRrule("FREQ=WEEKLY;BYDAY=TU,TH")` is `WEEKLY`, which is what makes Task 5's raw-rule carrying necessary.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** Replace `Repeat.label` with `labelRes`, delete the English strings, add the Czech ones; same for `reminderLabel`. Both have no call sites today, so nothing else moves.
- [ ] **Step 4: Extend `EditorSheetTest`:** `aNewEventHasNoReminder` — `editor-reminder` reads `reminder_none`; `theRepeatFieldOffersTheFiveChoices`; `savingKeepsWhatWasChosen` — pick weekly and 30 minutes, save, the fake's draft has `Repeat.WEEKLY` and `reminderMinutes == 30`.
- [ ] **Step 5:** Run `gradlew.bat testDebugUnitTest` and `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 6: Commit** "feat: Czech repeats and reminders in the sheet".

---

### Task 5: The three recurring writes

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/CalendarRepository.kt`
- Create: `app/src/main/java/cz/olda/doday/data/RecurrenceSplit.kt` (pure)
- Test: `app/src/test/java/cz/olda/doday/data/RecurrenceSplitTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/data/RecurringWriteTest.kt`

**Interfaces:**
- Produces: `fun truncatedRrule(rawRrule: String, lastStart: LocalDateTime, zone: ZoneId): String` — the original rule with `UNTIL` set just before `lastStart`, `COUNT` removed if present and replaced by nothing (the tail series carries the remainder); `fun occurrenceIsFirst(seriesStart: LocalDateTime, occurrenceStart: LocalDateTime): Boolean`. `CalendarRepository.save`/`delete` honour all three `EditScope`s.
- Consumes: Task 1's `EditScope`.

- [ ] **Step 1: Write the failing unit tests.** `RecurrenceSplitTest`:
  - `untilReplacesCountSoTheSeriesDoesNotRunTwice` — `FREQ=WEEKLY;COUNT=10` truncated keeps `FREQ=WEEKLY`, gains an `UNTIL`, and has no `COUNT`. (Review Focus 4.)
  - `untilIsJustBeforeTheOccurrence` — the `UNTIL` instant is earlier than the occurrence's start and in UTC basic format.
  - `aComplexRuleKeepsItsParts` — `FREQ=WEEKLY;BYDAY=TU,TH;INTERVAL=2` keeps `BYDAY` and `INTERVAL`.
  - `theFirstOccurrenceIsRecognised` — `occurrenceIsFirst` is true when the instants match, false otherwise. (Review Focus 2.)
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `RecurrenceSplit.kt` and the three writes.** `ALL` updates the series as today. `OCCURRENCE` writes an exception for `occurrenceStart`. `THIS_AND_FOLLOWING` truncates the original with `truncatedRrule` and inserts a second series starting at the occurrence, carrying `rawRrule` across verbatim unless the draft's `repeat` differs from `Repeat.fromRrule(rawRrule)`; when `occurrenceIsFirst`, it updates the series in place instead and writes no second one. Verify the exception route against the provider before coding it: `Events.CONTENT_EXCEPTION_URI` with the series id appended is the documented one for a non-sync-adapter app.
- [ ] **Step 4: Write the failing device tests.** `RecurringWriteTest`, every case against a calendar from `createLocalCalendar()` and removed in an `@After`:
  - `anOccurrenceChangesAloneAndTheSeriesStands` — a weekly 18:00 series, the third occurrence moved to 19:00: that week reads 19:00 and the others still read 18:00.
  - `anAllDayOccurrenceLandsOnItsOwnDay` — a yearly all-day event, one occurrence retitled, still on the same date and still all-day. (Review Focus 1.)
  - `followingSplitsTheSeriesInTwo` — occurrences before the split keep the old time, that one and later have the new one, and the count of occurrences over a year is unchanged.
  - `followingOnTheFirstOccurrenceJustUpdatesTheSeries` — no second series exists afterwards. (Review Focus 2.)
  - `deletingOneOccurrenceLeavesTheRest`, `deletingTheFollowingTruncates`, `deletingAllRemovesTheSeries`.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 6: Commit** "feat: edit one occurrence, the rest, or all of them".

---

### Task 6: Editing from the detail screen

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/editor/ScopeDialog.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/event/EventDetailScreen.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `docs/design.md`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorEditTest.kt`

**Interfaces:**
- Produces: `@Composable fun ScopeDialog(visible: Boolean, onPick: (EditScope) -> Unit, onDismiss: () -> Unit)` tagged `scope-dialog`, options tagged `scope-OCCURRENCE`, `scope-THIS_AND_FOLLOWING`, `scope-ALL`; `fun EventDraft.onOccurrence(occurrenceStart: LocalDateTime): EventDraft` — the series draft shifted to the tapped instant, keeping its length.
- Strings: `scope_title`, `scope_occurrence`, `scope_following`, `scope_all`, `detail_edit`.

- [ ] **Step 1: Write the failing unit test.** In a new `app/src/test/java/cz/olda/doday/ui/editor/OnOccurrenceTest.kt`: `theDraftMovesToTheOccurrenceAndKeepsItsLength` — a 90-minute series starting 2026-09-01T18:00 shifted to 2026-12-02T18:00 has that start and an end at 19:30.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `onOccurrence` and `ScopeDialog`.**
- [ ] **Step 4: Write the failing device tests.** `EditorEditTest`:
  - `theEditButtonOpensTheSheetWithTheEventInIt` — a one-off event: the fields hold its title, time and place, and there is no quick-add line (`editor-line` does not exist).
  - `aRepeatingEventOpensOnTheOccurrenceYouTapped` — a weekly series started in September, opened from its December occurrence: the start field reads the December date.
  - `savingARepeatingEventAsksWhichOnes` — `scope-dialog` appears with `scope-OCCURRENCE` pre-selected, and picking it passes `OCCURRENCE` and the occurrence's instant to the writer.
  - `savingAOneOffEventAsksNothing` — no dialog, scope `ALL`.
  - `dismissingTheDialogWritesNothing`.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 6:** Add an "Edit" row to `docs/design.md` → Motion: the sheet grows out of the detail screen's edit button, as it grows out of +.
- [ ] **Step 7: Commit** "feat: editing an event, and the question that goes with it".

---

### Task 7: Deleting, with Undo

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/event/EventDetailScreen.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/editor/HeldDelete.kt` (pure)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/ui/editor/HeldDeleteTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/DeleteTest.kt`

**Interfaces:**
- Produces: `class HeldDelete(private val holdMillis: Long = 5_000)` with `fun hold(request: DeleteRequest)`, `fun undo()`, and `suspend fun run(write: suspend (DeleteRequest) -> Unit)`; `data class DeleteRequest(val eventId: Long, val scope: EditScope, val occurrenceStart: Long?)`.
- Strings: `detail_delete`, `delete_undone`, `delete_undo`.

- [ ] **Step 1: Write the failing unit tests.** `HeldDeleteTest`, on a test dispatcher: `nothingIsWrittenBeforeTheWindowPasses`; `undoInsideTheWindowWritesNothingAtAll`; `theWriteHappensOnceTheWindowPasses`; `asecondDeleteReplacesTheFirst`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `HeldDelete`.**
- [ ] **Step 4: Write the failing device tests.** `DeleteTest`: `deletingAskesWhichOccurrencesForASeries`; `theRowFoldsAwayAtOnceAndUndoBringsItBack` — after Undo the writer recorded nothing; `withoutUndoTheDeleteGoesThrough` — after the window, exactly one delete with the chosen scope.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 6: Commit** "feat: deleting an event, undoably".

---

### Task 8: Dragging an event's length in Den

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/day/HourGrid.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/day/Resize.kt` (pure)
- Test: `app/src/test/java/cz/olda/doday/ui/day/ResizeTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/day/ResizeDragTest.kt`

**Interfaces:**
- Produces: `fun resizedEnd(startMinute: Int, draggedToMinute: Int): Int` — snapped to 15, never less than 15 minutes after the start, never past midnight; `fun canResize(instance: EventInstance): Boolean` — false for all-day and multi-day events.
- Consumes: Tasks 1, 5, 6 (`ScopeDialog`).

- [ ] **Step 1: Write the failing unit tests.** `ResizeTest`: `itSnapsToQuarterHours`; `itNeverGoesShorterThanAQuarterHour`; `itStopsAtMidnight`; `allDayAndMultiDayCannotBeResized`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `Resize.kt`.**
- [ ] **Step 4: Write the failing device tests.** `ResizeDragTest`: `draggingTheEdgeShowsTheNewLength` — the capsule's height grows while the finger is down and nothing is written; `lettingGoOfARepeatingEventAsks` — `scope-dialog` appears after the lift; `cancellingPutsItBack` — the capsule's height returns and the writer recorded nothing; `aOneOffEventSavesOnLift`.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 6: Commit** "feat: drag an event's edge to change its length".

---

### Task 9: The Inbox slice

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/InboxSource.kt`
- Create: `app/src/main/java/cz/olda/doday/data/LocalInbox.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/InboxScreen.kt`
- Create: `app/src/sharedTest/java/cz/olda/doday/data/FakeInbox.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/data/FakeInboxTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/inbox/InboxTest.kt`

**Interfaces:**
- Produces: `data class InboxItem(val id: String, val title: String, val lengthMinutes: Int, val wishedFor: LocalDateTime?)`; `interface InboxSource { val items: Flow<List<InboxItem>>; suspend fun add(item: InboxItem); suspend fun remove(id: String) }`; `LocalInbox(context)` keeping them in DataStore; `@Composable fun InboxScreen(...)` tagged `screen-INBOX`, rows `inbox-<id>`.
- Strings: `inbox_empty`, `inbox_captured`, `inbox_delete`.

- [ ] **Step 1: Write the failing unit test.** `FakeInboxTest`: `addedItemsComeBackOut`, `removingOneLeavesTheOthers`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `InboxSource`, `FakeInbox` and `LocalInbox`.**
- [ ] **Step 4: Write the failing device tests.** `InboxTest`:
  - `aLineWithNoCalendarBecomesAnInboxItem` — type `zubař 3.12. v 9`, save with the calendar empty: the writer recorded nothing, the Inbox holds one item with that title and its wished-for day.
  - `theInboxListsWhatWasCaptured` — the item's row is displayed where the placeholder used to be.
  - `tappingAnItemOpensTheSheetWithItInIt`, and picking a calendar there writes the event and empties the Inbox.
  - `anItemCanBeDeleted`.
- [ ] **Step 5: Implement the screen and the sheet's calendar-less save**, replacing the `Destination.INBOX` placeholder.
- [ ] **Step 6:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 7: Commit** "feat: a line with no calendar goes to the Inbox".

---

### Task 10: Reminders obey the ticks

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/notify/ReminderNotifications.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/notify/ReminderChoicesTest.kt`

**Interfaces:**
- Consumes: `SettingsStore.settings`, `CalendarChoices.shows(calendarId)`.
- Produces: nothing later tasks rely on.

- [ ] **Step 1: Write the failing device test.** `ReminderChoicesTest`: `anUntickedCalendarDoesNotNotify` and `aTickedOneStillDoes` — driving `postDue` with alerts from two calendars, one ticked and one not, and asserting which notifications were posted.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement.** Add `CALENDAR_ID` to the alert query's projection, read `CalendarChoices` from `SettingsStore`, and drop alerts from calendars Do-day does not show. `ReminderReceiver` has no scope, so the suspending read runs under `goAsync`.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 5: Commit** "fix: an unticked calendar cannot buzz".

---

### Task 11: Check on the phone

**Files:**
- Modify: `docs/design.md`

- [ ] **Step 1: The three lines.** Type each of Olda's three examples into the quick-add box and save; each must produce the event he meant with no correction.
- [ ] **Step 2: A week of creating.** Everything new goes in through Do-day, Google Calendar untouched for writing.
- [ ] **Step 3: One Tuesday of a routine.** Edit, resize and delete single occurrences of a weekly event, then open Google Calendar and confirm the series is intact — the other app reading the same provider is the only honest check.
- [ ] **Step 4: Capture.** A line with no calendar reaches the Inbox and can be turned into an event from there.
- [ ] **Step 5: Quiet.** An unticked calendar does not buzz; a new event has no reminder unless he asked for one.
- [ ] **Step 6: The awkward settings.** "Remove animations" on, largest font, dark theme, in a release build.
- [ ] **Step 7:** Update `docs/design.md`: strike what Phase 3 closed from "Carried out of Phase 1" (editing and deleting, the reminders allow-list), record what Phase 3 leaves behind, and commit "docs: Phase 3 checked on the phone".
