# Setting a time Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Olda can set an event's date and time with Android's own pickers, make one by long-pressing Den's grid, and make one by dragging the + onto a place — with the sheet growing out of wherever it was asked for.

**Architecture:** Every piece of arithmetic is a pure function in its own small file and is unit-tested at a fixed instant; the Compose layer only calls them. The drag is wired through a mutable `DropTarget` the shell owns and hands down: Den and Týden register a position-to-`Drop` function while they are on screen, the shell drives the finger, draws the ghost and asks whatever is registered on lift.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 (`DatePicker` / `TimePicker` from the stable BOM — no new dependency), `LocalHapticFeedback`.

**Spec:** `docs/superpowers/specs/2026-11-28-setting-a-time-design.md`

## Global Constraints

- Czech user-facing text only, and only in `res/values/strings.xml`. Identifiers in English.
- No `android.*` and no `Context` in the pure arithmetic files this plan creates.
- Motion only on `Motion.quick()`, `Motion.move()`, `Motion.playful()` from `ui/motion/Motion.kt`; `VisibilityThreshold` on any `IntOffset`/`IntSize` spring.
- Nothing new in `libs.versions.toml`. `@OptIn(ExperimentalMaterial3Api::class)` locally where the pickers need it.
- `SNAP_MINUTES = 15` stays the only step constant. One rounding function, two grains: 15 minutes in Den, the hour on a Týden band.
- `resizedEnd`'s clamp to the end of the day stays exactly as it is, with its tests. The pickers may cross midnight; the finger may not.
- Everything works with "Remove animations" on (animator duration scale 0), and is judged for smoothness in a release build.
- A gesture never writes. It prefills the sheet; Olda saves.

## Review Focus

1. **A drop as the pager settles or right after a level change.** Den keeps neighbouring days composed and a level change composes Den and Týden at once, so the wrong page can answer and put the event on yesterday. Pinned in Task 5.
2. **A drop on a band that is not a time** — outside Olda's free-time window, in the gap between bands, on the label column, on the all-day marks, on the hour axis. Each must refuse, not clamp to the nearest legal time. Pinned in Task 6.
3. **All-day against a crossed midnight.** A 22:00–01:00 event switched to all-day must not become a two-day holiday, and an all-day row must show no time to pick. Pinned in Tasks 1 and 2.
4. **The sheet left open across a minute boundary.** The editor's state is keyed on a clock that ticks; nothing Olda has typed or picked may be lost when the minute turns. Pinned in Task 3.
5. **An end picked before its start, by date or by time.** Neither may produce a negative length or a failed save; the end moves. Pinned in Tasks 1 and 2.

---

### Task 1: The arithmetic of moving a start and an end

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/editor/EditorTimes.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/day/Resize.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/editor/EditorTimesTest.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/day/ResizeTest.kt` (extend)

**Interfaces:**
- Produces: `fun movedStart(start: LocalDateTime, end: LocalDateTime, to: LocalDateTime): Pair<LocalDateTime, LocalDateTime>`; `fun movedEnd(start: LocalDateTime, to: LocalDateTime): LocalDateTime`; `fun allDayEnd(start: LocalDateTime, end: LocalDateTime): LocalDateTime`; `fun snappedMinute(minute: Int, step: Int = SNAP_MINUTES): Int` in `Resize.kt`.
- Consumes: `SNAP_MINUTES`, already in `Resize.kt`.

- [ ] **Step 1: Write the failing unit tests.** In `EditorTimesTest`:
  - `theEndFollowsTheStartAndKeepsTheLength` — 15:00–16:30 moved to 17:00 gives 17:00–18:30.
  - `aStartMovedPastMidnightTakesTheEndWithIt` — 22:00–23:00 moved to 23:30 gives 23:30 and 00:30 the next day.
  - `anEndBeforeTheStartIsPushedPastIt` — `movedEnd(15:00, 14:00)` on the same day gives 15:15 the same day. (Review Focus 5.)
  - `anEndEarlierInTheDayThanTheStartMeansTomorrow` — `movedEnd(22:00, 01:00)` gives 01:00 the next day.
  - `anEndTheSameAsTheStartGetsOneSnap` — `movedEnd(15:00, 15:00)` gives 15:15.
  - `anEndDateBeforeTheStartsIsPulledToIt` — `movedEnd` with a day earlier than the start's gives the start's own day.
  - `anAllDayEventNeverSpansTwoDaysByAccident` — `allDayEnd(1 Dec 22:00, 2 Dec 01:00)` ends on 1 December. (Review Focus 3.)
  In `ResizeTest`: `snappedMinuteRoundsToTheNearestStep` — 607 → 600 at the default step, 607 → 600 and 650 → 660 at a step of 60.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `EditorTimes.kt`**, and extract `snappedMinute` from `resizedEnd`, which then calls it. `resizedEnd`'s own clamp and its existing tests do not change.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS, every existing test included.
- [ ] **Step 5: Commit** "feat: the arithmetic of moving a start and an end".

---

### Task 2: The pickers behind the row's two halves

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/editor/WhenRow.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt` (the two `When` calls at :242–243, and the private `When` at :378, which this task deletes)
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorEditTest.kt` (:154, :168, :169)
- Modify: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorSheetTest.kt` (:117, :118, :173, :232)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorPickersTest.kt`

**Interfaces:**
- Consumes: Task 1's `movedStart`, `movedEnd`, `allDayEnd`.
- Produces: `@Composable fun WhenRow(label: String, at: LocalDateTime, allDay: Boolean, tag: String, onPick: (LocalDateTime) -> Unit)`, with tap targets tagged `$tag-date` and `$tag-time`; the row keeps `tag` itself for layout.
- Strings: `picker_ok`, `picker_cancel`.

**The seven assertions.** They read the start and end through `onNodeWithTag("editor-start")`, which stops carrying text once the halves are clickable. Each becomes an assertion against `editor-start-date` or `editor-start-time` — whichever half it was really about: a test checking "17." wants the date half, one checking "15:00" wants the time half.

- [ ] **Step 1: Write the failing device tests.** `EditorPickersTest`, driving `EditorSheet` directly as `EditorSheetTest` does:
  - `tappingTheTimeOpensThePicker` — tap `editor-start-time`, the dialog exists.
  - `pickingATimeMovesTheStartAndKeepsTheLength` — a 10:00–11:00 draft, pick 17:00, the rows read 17:00 and 18:00.
  - `pickingAnEndBeforeTheStartPushesItPast` — pick 09:00 as the end of a 10:00 event; the end reads 10:15. (Review Focus 5.)
  - `anAllDayEventHasNoTimeToPick` — with `allDay` on, `editor-start-time` does not exist and `editor-start-date` does. (Review Focus 3.)
  - `tappingTheDateOpensTheDatePicker` — tap `editor-start-date`, the dialog exists.
  - `aPickedTimeIsWhatGetsSaved` — pick 17:00, save with a calendar, `FakeEventWriter`'s draft starts at 17:00.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement `WhenRow.kt`** — the row, and the two dialogs that hold `TimePicker` and `DatePicker` with Do-day's own Czech buttons. Use Material's `DatePickerDialog` / `TimePickerDialog` rather than a bare `AlertDialog`: a 570 dp picker clips in a width-capped dialog in landscape. Pass explicit `TimePickerDefaults.colors(...)` and `DatePickerDefaults.colors(...)`: `Theme.kt` collapses `secondaryContainer`, `tertiaryContainer`, `surfaceContainerHigh` and `surfaceContainerHighest` all onto `accentSoft`, so the dial, its selector and the selected hour would otherwise be soft violet on soft violet. The exact shades are judged on the phone in Task 9.
- [ ] **Step 4: Wire it into the sheet**: `onPick` for the start goes through `movedStart`, for the end through `movedEnd`, and the all-day switch through `allDayEnd`.
- [ ] **Step 5: Rewrite the seven assertions** against the two new tags.
- [ ] **Step 6:** Run both suites. Expected: PASS.
- [ ] **Step 7: Commit** "feat: an event's date and time, picked".

---

### Task 3: A clock that does not throw away the sheet

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorClockTest.kt`

**The bug.** `EditorSheet` is given `now` from the shell's `rememberNow()`, which produces a new value at every minute boundary, and passes it to `rememberEditorState(prefill, now, editing)` — which is keyed on it. So the turn of a minute builds a fresh `EditorState` and the sheet forgets what is in it.

**Interfaces:**
- Produces: nothing new. `EditorSheet` keeps its `now` parameter and freezes it internally for the life of one opening, so the parser still reads "zítra" against the clock the sheet opened at.

- [ ] **Step 1: Write the failing device test.** `EditorClockTest.aMinutePassingDoesNotEmptyTheSheet` — render `EditorSheet` with `now` from a `mutableStateOf`, type "porada" into `editor-line`, advance that state by one minute, `waitForIdle`, and assert `editor-title` still reads "porada". (Review Focus 4.)
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL — the title is empty.
- [ ] **Step 3: Implement.** Freeze the clock per opening: `val opened = remember(visible, editing) { now }` and pass `opened` to `rememberEditorState`. Keep the comment above `rememberEditorState` and add why `now` is not a key.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 5: Commit** "fix: the turn of a minute no longer empties the editor".

---

### Task 4: A long press in Den's grid

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/day/GridDrop.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/day/HourGrid.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/day/GridDropTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/day/LongPressCreateTest.kt`

**Interfaces:**
- Consumes: Task 1's `snappedMinute`.
- Produces: `fun minuteAtY(y: Float, hourPx: Float, step: Int = SNAP_MINUTES): Int?` in `GridDrop.kt` — snapped minutes from midnight, null outside the grid; `HourGrid(onPickTime: (Int) -> Unit = {})`; `DayScreen(onPickTime: (LocalDateTime) -> Unit = {})`.

- [ ] **Step 1: Write the failing unit tests.** `GridDropTest`, with `hourPx = 64f`:
  - `theTopOfTheGridIsMidnight` — y = 0 gives 0.
  - `aPositionSnapsToTheQuarterHour` — y for 14:37 gives 870 (14:30).
  - `aboveTheGridIsNoTime` — y = -1f gives null.
  - `belowTheGridIsNoTime` — y for 24:30 gives null.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `minuteAtY`.**
- [ ] **Step 4: Write the failing device tests.** `LongPressCreateTest`, through the shell:
  - `aLongPressOnTheGridOpensTheEditorAtThatTime` — long press at the grid's 14:30, `screen-editor` exists and `editor-start-time` reads 14:30.
  - `aLongPressOnAnEventOpensTheEventInstead` — long press on a capsule; `screen-editor` does not exist. (The capsule's own `clickable` consumes the down, so the grid's detector never sees it.)
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 6: Implement**: `detectTapGestures(onLongPress = …)` on `HourGrid`'s outer `Box`, above the capsule layer; `DayScreen` turns the minutes into a `LocalDateTime` on the day it shows; the shell holds `droppedAt: LocalDateTime?`, uses it as the first source in the `prefill` chain at `DoDayApp.kt:494`, and clears it in `closeEditor()` beside `capturedItem`.
- [ ] **Step 7:** Run both suites. Expected: PASS.
- [ ] **Step 8: Commit** "feat: a long press in Den makes an event at that time".

---

### Task 5: The drop target, and dragging the + in Den

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/shell/DropTarget.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/FloatingBar.kt` (`AddButton`)
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/shell/DropTargetTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/DragAddTest.kt`

**Interfaces:**
- Consumes: Task 4's `minuteAtY` and `droppedAt`.
- Produces: `data class Drop(val at: LocalDateTime, val bounds: Rect)`; `class DropTarget` with `fun register(owner: Any, answer: (Offset) -> Drop?)`, `fun unregister(owner: Any)` — which clears only if that owner still holds the slot — and `fun drop(at: Offset): Drop?`; `val LocalDropTarget = staticCompositionLocalOf { DropTarget() }`, provided by the shell; `AddButton(onDragStart: (Offset) -> Unit, onDrag: (Offset) -> Unit, onDragEnd: () -> Unit)` with offsets in window coordinates.

- [ ] **Step 1: Write the failing unit tests.** `DropTargetTest`:
  - `nothingRegisteredAcceptsNothing` — `drop(Offset.Zero)` is null.
  - `theRegisteredTargetAnswers`.
  - `aSecondRegistrationTakesTheSlot` — the later owner answers.
  - `anOldOwnerLeavingDoesNotClearTheNewOne` — register A, register B, `unregister(A)`, and B still answers. (Review Focus 1 — this is the pager and the level change in one assertion.)
  - `theCurrentOwnerLeavingClearsIt`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `DropTarget.kt`.**
- [ ] **Step 4: Write the failing device tests.** `DragAddTest`, through the shell:
  - `draggingThePlusOntoTheGridOpensTheEditorAtThatTime` — long-press the + , drag to the grid's 14:30, lift; `editor-start-time` reads 14:30.
  - `theGhostFollowsTheFinger` — mid-drag, `drag-ghost` exists; after the lift it does not.
  - `aTapOnThePlusStillJustOpensTheSheet` — the anti-goal, pinned: a plain click gives an editor prefilled from the day, not from a position.
  - `draggingOntoAgendaOpensNothing` — drag to Agenda's list and lift; `screen-editor` does not exist.
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 6: Implement.** `AddButton` handles its tap and its long-press-drag in one `pointerInput`, with the ripple re-added by hand — two detectors on one node is how a tap gets eaten. The shell provides the `DropTarget`, holds `dragging: Offset?`, draws a ghost tagged `drag-ghost` the height of one hour in its own overlay, and on lift asks `drop()`. `DayScreen` registers a target built from the grid's bounds and `minuteAtY`, from the settled page only, with `register`/`unregister` keyed on the page's own identity.
- [ ] **Step 7:** Run both suites. Expected: PASS.
- [ ] **Step 8: Commit** "feat: drag the + onto a time in Den".

---

### Task 6: Dragging onto a Týden band

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/week/BandDrop.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/week/DayBand.kt` (so a band says where its time track is)
- Modify: `app/src/main/java/cz/olda/doday/ui/week/WeekScreen.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/week/BandDropTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/DragAddTest.kt` (extend)

**Interfaces:**
- Consumes: Task 5's `DropTarget`, `Drop`; `FreeWindow` and `freeWindowOf` from `ui/free/FreeWindow.kt`; `snappedMinute`.
- Produces: `fun minuteOnBand(x: Float, trackLeft: Float, trackWidth: Float, window: FreeWindow): Int?` — snapped to the hour, null outside the track; `DayBand(onTrackPlaced: (Rect) -> Unit = {})` reporting the track's rectangle in window coordinates.

- [ ] **Step 1: Write the failing unit tests.** `BandDropTest`, with `trackLeft = 62f`, `trackWidth = 320f`, the default 06:00–22:00 window:
  - `theLeftOfTheTrackIsTheWindowsStart` — x = 62f gives 360.
  - `aPositionSnapsToTheWholeHour` — the x for 14:40 gives 840 (14:00).
  - `theRightOfTheTrackIsTheWindowsEnd` — x = 382f gives 1320.
  - `leftOfTheTrackIsNoTime` and `rightOfTheTrackIsNoTime` — the label column and past the end both give null. (Review Focus 2.)
  - `aWiderWindowSpreadsTheSameTrack` — at `freeWindowOf(5, 23)` the middle of the track is 14:00.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `minuteOnBand`**, and have `DayBand` report its track — the row after the label column (`scaledWidth(LabelWidth, fontScale)`) and the marks slot (`MarksWidth`), which is the same geometry `bandBlocks`' fractions are drawn against.
- [ ] **Step 4: Write the failing device tests.** In `DragAddTest`:
  - `draggingThePlusOntoABandOpensTheEditorAtThatHour` — in Týden, drag to the middle of Wednesday's band and lift; the editor's date is Wednesday and its time is a whole hour.
  - `draggingOntoTheGapBetweenBandsOpensNothing`. (Review Focus 2 at the screen.)
- [ ] **Step 5:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 6: Implement**: `WeekScreen` registers a target over the seven bands, answering from whichever band's rectangle contains the finger, and passing the window it was given.
- [ ] **Step 7:** Run both suites. Expected: PASS.
- [ ] **Step 8: Commit** "feat: drag the + onto a day of the week".

---

### Task 7: The sheet grows out of where it was asked for

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/FloatingBar.kt` (the + reports its own centre)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorGrowthTest.kt`

**Interfaces:**
- Consumes: Task 5's drag state.
- Produces: `EditorSheet(anchor: Offset? = null)` — where to grow from, in window coordinates: the + button's centre for a tap, the ghost's last place for a drag, null for anything else (the Inbox, the detail screen's Upravit), which keeps today's slide.

- [ ] **Step 1: Write the failing device tests.** `EditorGrowthTest`:
  - `anAnchoredSheetStartsSmallerThanItEnds` — with `mainClock.autoAdvance = false`, measure `screen-editor`'s height one frame in, advance past the spring, measure again: the first is less than the second. This is the whole of the growth, in one assertion.
  - `theSheetArrivesWithAnimationsOff` — one frame in and no advance, `screen-editor` is displayed and its fields are readable. (Review Focus 5; `AppShellReducedMotionTest` is the pattern.)
  - `anUnanchoredSheetStillSlides` — opened from the Inbox, with no anchor, it is displayed at rest; nothing about the old path changes.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement** a `graphicsLayer` scale on the sheet with `transformOrigin` computed from `anchor` against the sheet's own bounds, driven by `animateFloatAsState(Motion.move())`. A bottom-anchored sheet growing from an arbitrary point is not a shared element, which is why `docs/design.md`'s `sharedBounds` note is wrong and gets corrected in Task 9.
- [ ] **Step 4: Pass the anchor**: the + reports its centre through `onGloballyPositioned`; the shell hands that for a tap and the ghost's last offset for a drag.
- [ ] **Step 5:** Run both suites. Expected: PASS.
- [ ] **Step 6: Commit** "feat: the editor grows out of the button, at last".

---

### Task 8: A tick per step

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (the drag)
- Modify: `app/src/main/java/cz/olda/doday/ui/day/HourGrid.kt` (the resize)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/day/HapticsTest.kt`

**Nothing in the app vibrates today.** `docs/design.md` promises the resize "a tick per step" and it was never built; the drag needs the same thing, so both are built here with `LocalHapticFeedback` — no permission, nothing in the manifest.

**Interfaces:**
- Consumes: Tasks 5 and 6's drag.
- Produces: no new API; both gestures call `performHapticFeedback(HapticFeedbackType.TextHandleMove)` when the snapped value changes, and never when it does not.

- [ ] **Step 1: Write the failing device tests.** `HapticsTest`, with a counting `HapticFeedback` provided through `CompositionLocalProvider(LocalHapticFeedback provides …)`:
  - `draggingAcrossTwoQuarterHoursTicksTwice`.
  - `movingInsideOneQuarterHourDoesNotTick`.
  - `resizingAcrossAQuarterHourTicks`.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL.
- [ ] **Step 3: Implement** in both gestures.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: a tick per snapped step, as the spec always said".

---

### Task 9: Check on the phone

**Files:**
- Modify: `docs/design.md`

- [ ] **Step 1: The pickers.** Change an event from 15:00 to 17:00 — the length holds. Pick an end before the start. Toggle all-day on an event that crosses midnight.
- [ ] **Step 2: The long press.** In Den, long-press at about half past two; the editor says 14:30. Long-press a capsule; the event opens instead.
- [ ] **Step 3: The drag.** Drag the + onto a time in Den, onto a band in Týden, and onto Agenda and Měsíc, where it must spring back. Judge the ghost and the ticks.
- [ ] **Step 4: The growth**, in a release build — tapping + and dropping the ghost, and the sheet with the keyboard up.
- [ ] **Step 5: Animations off.** With Android's "Remove animations" on, both gestures still land on the right time.
- [ ] **Step 6: Leave the sheet open** across a minute boundary with something typed in it.
- [ ] **Step 7: Update `docs/design.md`** — the Motion table's "Add" row (it is a `graphicsLayer` scale from an anchor, not `sharedBounds`), a new "Drag +" row, the Screens table's Den row, and a carried list for what this leaves: no edge auto-scroll while dragging, no long press in Týden, and no dragging of an existing event, which is still Phase 5's. Commit "docs: setting a time, checked on the phone".
