# Widgets, part one: the shared pieces and Přidat — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Answer the one question that shapes every widget's text, build the pieces all five share, give the app the two new ways in that widgets need, and ship **Přidat** — the simplest of the five — end to end on Olda's home screen.

**Architecture:** Approach B from the spec: real `RemoteViews` layouts, colours set in code from `WidgetPalette` so one layout serves both themes, and bitmaps only for shapes a layout cannot express. This plan adds no data loading at all, because Přidat reads nothing; the shared loader and the content builders belong to part two, where the four data widgets need them.

**Tech Stack:** Kotlin, `RemoteViews`, `AppWidgetProvider`, vector drawables, JUnit 4, Compose UI test (for the app-side entry points).

**Spec:** `docs/superpowers/specs/2026-12-03-widgets-design.md`

**Why two plans:** eleven tasks is long enough that the last of them would run on a compacted context, and the four data widgets all consume a loader and content builders whose signatures do not exist yet. Written after this plan lands, part two can name real types instead of predicting them. This plan still ends in working software: a widget Olda can place and tap.

## Global Constraints

- One `app` module. **No new library** and **no new permission.** Collections, when part two needs them, use `androidx.core.widget.RemoteViewsCompat`, already on the classpath.
- **Minimum SDK 29.** Everything works on Android 10. An API above 29 may be used only with a working fallback.
- Identifiers in English; every user-facing string in `app/src/main/res/values/strings.xml`, in Czech.
- No `android.*` import and no `Context` in domain logic. Android-only work sits in its own file.
- **Light or dark comes from Olda's own setting, not the phone's**, so widget colours never come from `values-night`: they are set in code from `WidgetPalette`, resolved by the same `darkTheme(...)` the month widget uses.
- **No motion.** Widgets do not animate; `CLAUDE.md`'s motion rules do not apply here.
- **The month widget must look and behave exactly as it does now.** It keeps its own code; refactoring it is out of scope beyond sharing `cookie()`.
- Windows commands: `gradlew.bat`. Unit tests `./gradlew.bat testDebugUnitTest`; device tests `./gradlew.bat connectedDebugAndroidTest`.
- Test first: write the failing test, run it, watch it fail, implement, run it again.
- Commit at the end of each task with a clear message, then push. End each task with a plain-language note to Olda: which widget to place, what it should say, what a tap should open.
- **Device-test lore:** failures that are *all* `java.lang.IllegalStateException: No compose hierarchies found in the app.` are the phone, not the code. Re-run the failing classes, in small batches, and report honestly: every test passed, but not in one run. Never run two device commands at once — they collide over `app/build/reports/androidTests` and both results are lost.

## Review Focus

1. **A widget placed before the app has ever run**, so DataStore holds nothing: the free window, dark mode and calendar choices are all defaults, and nothing may crash or divide by zero. Test in Task 3.
2. **Olda's dark-mode setting against the phone's opposite** — a widget that is light while the app is dark is in the spec's anti-goals. Test in Task 3.
3. **Tapping Přidat with calendar permission not granted**: it must open the app, which already has a permission screen, and not a dead end. Test in Task 5.
4. **The launcher's own font scaling at 2×**: Přidat's placeholder and its + must not clip or push each other out. Test in Task 5.
5. **Two widgets of the same kind on the home screen**: each one's `PendingIntent` needs a distinct request code, or one silently overwrites the other's. Test in Task 5.

---

### Task 1: The gate — does a launcher render Manrope in a widget?

Everything about how the widgets carry text depends on the answer, which is why the spec puts it first and why it cannot be guessed.

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/GateWidgetProvider.kt`, `app/src/main/res/layout/widget_gate.xml`, `app/src/main/res/xml/gate_widget_info.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- All four are **deleted again in Step 5**, whatever the answer.

**Interfaces:**
- Produces: an answer written into the spec, and nothing else. No code from this task survives.

- [ ] **Step 1: Build the throwaway widget**

Three `TextView`s reading "Čtvrtek 3. prosince", all with `android:fontFamily="@font/manrope_family"`, at `android:textFontWeight` 500, 600 and 700, on a `card`-coloured background, plus a fourth in the platform default as a reference. `textFontWeight` needs API 28; the minimum is 29, so no fallback is needed here. Register the provider in the manifest beside the month one.

- [ ] **Step 2: Put it on the phone**

Run: `./gradlew.bat installDebug`
Expected: `Installed on 1 device.` **The phone must be reachable over adb for this task.** If `adb devices` is empty, stop: this task cannot be faked, and the four tasks after it do not depend on it.

- [ ] **Step 3: Ask Olda**

He places "Gate" on the home screen and says whether the three weights are Manrope and differ from each other and from the reference line. Nobody else can answer this: a screenshot read by a tool cannot tell Manrope from a grotesk at 13 sp with confidence, and the launcher — not the app — decides.

- [ ] **Step 4: Record the answer in the spec**

Write it into `docs/superpowers/specs/2026-12-03-widgets-design.md` under *Approaches*, as a dated line. **If the launcher does not render Manrope, stop and ask him** which the spec's two fallbacks he wants — system sans for widget text, or text drawn into the bitmap where it matters — and record that too. Part two's layouts follow this line.

- [ ] **Step 5: Delete the throwaway widget and commit**

```bash
git rm app/src/main/java/cz/olda/doday/widget/GateWidgetProvider.kt app/src/main/res/layout/widget_gate.xml app/src/main/res/xml/gate_widget_info.xml
git add app/src/main/AndroidManifest.xml docs/superpowers/specs/2026-12-03-widgets-design.md
git commit -m "docs: whether a launcher renders Manrope in a widget"
```

---

### Task 2: One source for the suggestions

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/inbox/Suggest.kt`, `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt:541-565`
- Test: `app/src/test/java/cz/olda/doday/ui/inbox/GhostsForTest.kt` (create)

**Interfaces:**
- Produces, in `Suggest.kt` beside `slots`:
  ```kotlin
  fun ghostsFor(
      goals: List<Goal>,
      counted: (Goal) -> Int,
      instances: List<EventInstance>,
      choices: CalendarChoices,
      now: LocalDateTime,
      window: FreeWindow = FreeWindow.Default,
  ): List<Ghost>
  ```
  Every goal that `slots` gave a time, in `slots`' own order, as `Ghost(goalId, title, at, lengthMinutes)`. It knows nothing about dismissals — those live only in the shell's memory, so the widgets cannot and must not see them.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun aGoalWithASlotBecomesAGhostAtThatTime()
@Test fun aGoalWithNoSlotIsNotAGhost()              // counted >= timesPerPeriod
@Test fun theGhostsKeepTheOrderSlotsChose()         // most behind first, then longest
@Test fun aGhostCarriesTheGoalsOwnLength()
@Test fun noGoalsMeansNoGhosts()
```

Each builds `Goal`s and `EventInstance`s directly and asserts against `slots(...)` called with the same arguments, so the two can never disagree about a time.

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat testDebugUnitTest --tests "cz.olda.doday.ui.inbox.GhostsForTest"`
Expected: FAIL to compile — `ghostsFor` does not exist.

- [ ] **Step 3: Write `ghostsFor`**

It calls `slots` and maps the result. Pure Kotlin in a file that already has no `android.*`.

- [ ] **Step 4: Make the shell use it**

In `DoDayApp`, `goalSlots` and `ghosts` become one `remember` over `ghostsFor(...)`. Two call sites read from the result instead of the map: the ghost list keeps its `dismissed` filter, and `slotFor` becomes `ghosts.firstOrNull { it.goalId == goal.id }?.at` over the **unfiltered** list, so the Inbox still shows a time for a goal whose ghost he waved away — which is what it does today.

- [ ] **Step 5: Run the whole suite**

Run: `./gradlew.bat testDebugUnitTest`
Expected: PASS.

- [ ] **Step 6: Check the shell did not change behaviour, on the phone**

Run: `./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.agenda.AgendaGhostTest,cz.olda.doday.ui.day.GhostTest,cz.olda.doday.ui.inbox.InboxGoalsTest,cz.olda.doday.ui.plan.PlanTapTest`
Expected: PASS. These four are the suggestion's existing behaviour from four angles; this task must not move any of them.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui app/src/test/java/cz/olda/doday/ui/inbox
git commit -m "refactor: one function builds the suggestions, for the app and the home screen"
```

---

### Task 3: `WidgetPalette` grows

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/widget/WidgetPalette.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/widget/WidgetPaletteTest.kt`

**Interfaces:**
- Produces: `WidgetPalette` with its six roles plus `accentSoft`, `accentText`, `lines` and `nowLine`, all `Int`; and
  ```kotlin
  internal class WidgetCalendarColours(val strong: Int, val capsule: Int, val onCapsule: Int)
  internal fun WidgetPalette.calendar(name: String, dark: Boolean): WidgetCalendarColours
  ```
  keyed by `CalendarColor.name` as a plain `String`, because `CalendarColor` holds Compose `Color`s and the widget must not import Compose. An unknown name returns the `TASKS` colours rather than throwing: a widget that crashes is a widget that vanishes from the home screen.

- [ ] **Step 1: Write the failing tests**

Extend `WidgetPaletteTest` — it already holds every role to the app's own value, and this is the same seam:

```kotlin
@Test fun theNewRolesAreTheAppsOwn()          // accentSoft, accentText, lines, nowLine, both themes
@Test fun everyCalendarColourIsTheAppsOwn()   // for (c in CalendarColor.entries): strong, capsule, onCapsule, both themes
@Test fun aCalendarNameNobodyKnowsDoesNotThrow()   // Review Focus 1's cousin: returns TASKS, no exception
```

And, for Review Focus 1 and 2, in `app/src/androidTest/java/cz/olda/doday/widget/WidgetThemeTest.kt` (create):

```kotlin
@Test fun aPhoneWithNothingStoredGetsTheLightPalette()   // settings defaults, no crash
@Test fun thePaletteFollowsOldasSettingNotThePhones()    // DarkMode.DARK + light phone -> dark palette
```

The second resolves through the same `darkTheme(...)` the app uses, with the stored setting faked and the phone's `uiMode` left alone.

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.widget.WidgetPaletteTest,cz.olda.doday.widget.WidgetThemeTest`
Expected: FAIL to compile — `accentSoft` and `calendar` are not members.

- [ ] **Step 3: Add the roles and the calendar table**

Twenty-one calendar ints per theme, written out as the existing six are, with the file's KDoc updated: it says "six roles, not seventeen" and will now be wrong.

- [ ] **Step 4: Run them and the unit suite**

Expected: PASS both.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget app/src/androidTest/java/cz/olda/doday/widget
git commit -m "feat: the widget palette carries every role the new widgets need"
```

---

### Task 4: Two new ways into the app

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/MainActivity.kt`, `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/shell/WidgetEntryTest.kt` (create)

**Interfaces:**
- Produces, beside the reminder's extras and in the same style:
  ```kotlin
  const val EXTRA_OPEN_EDITOR = "cz.olda.doday.extra.OPEN_EDITOR"   // Boolean
  const val EXTRA_OPEN_TAB = "cz.olda.doday.extra.OPEN_TAB"         // Destination.name
  ```
  `DoDayApp` gains `openEditor: Boolean = false` and `openTab: Destination? = null`, handled through **both** `onCreate` and `onNewIntent`, exactly as `openEvent` already is — a widget tapped while Do-day is already running arrives through the second one, and that is the common case.
- Opening an event needs nothing new: the spec reuses the reminder's `EXTRA_EVENT_ID` / `EXTRA_BEGIN` / `EXTRA_ALL_DAY` and `reminderEvent()`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun theEditorExtraOpensTheEditorWithTheQuickAddLineFocused()
@Test fun theTabExtraOpensThatTab()                      // Destination.INBOX
@Test fun aTabNameNobodyKnowsOpensAgendaAndDoesNotCrash() // "KALENDAR_2" -> home, no exception
@Test fun theSameExtraArrivingWhileRunningStillOpensIt()  // through onNewIntent
```

- [ ] **Step 2: Run them and watch them fail**

Expected: FAIL — no such extras, nothing opens.

- [ ] **Step 3: Read the extras and pass them down**

`MainActivity` reads them before the first frame the way it already reads the stored theme, and hands them to `DoDayApp`. An unknown tab name falls back to the home tab rather than throwing — a widget must never be able to crash the app it opens.

- [ ] **Step 4: Run them and the unit suite**

Expected: PASS both.

- [ ] **Step 5: Commit**

```bash
git add app/src/main app/src/androidTest/java/cz/olda/doday/shell
git commit -m "feat: a widget can open the editor or a tab"
```

---

### Task 5: Přidat

The simplest of the five, and the one that proves the painting, the tap targets and Task 4's plumbing all work together.

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/AddWidgetProvider.kt`, `app/src/main/res/layout/widget_add.xml`, `app/src/main/res/xml/add_widget_info.xml`, `app/src/main/res/drawable/widget_pill.xml`, `app/src/main/res/drawable/widget_circle.xml`
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/widget/AddWidgetTest.kt` (create)

**Interfaces:**
- Consumes: Task 3's `WidgetPalette` and Task 4's `EXTRA_OPEN_EDITOR`.
- Produces: the pattern the other four follow — a provider that builds `RemoteViews`, tints shape drawables through `setColorFilter`, and is testable by `views.apply(context, FrameLayout(context))`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun itSaysWhatToType()            // the placeholder string is on the view
@Test fun itIsDrawnInTheAppsColours()   // pill = accentSoft, + circle = accent, both themes
@Test fun itOpensTheEditor()            // the PendingIntent carries EXTRA_OPEN_EDITOR
@Test fun bothPartsOpenTheEditor()      // the pill and the + , not only one of them
@Test fun itStillOpensTheAppWithoutCalendarPermission()   // Review Focus 3
@Test fun nothingClipsAtDoubleTheFontSize()               // Review Focus 4
@Test fun twoOfThemDoNotShareOnePendingIntent()           // Review Focus 5
```

Each applies the provider's `RemoteViews` to a real `FrameLayout` and reads the result, as the spec's testing section prescribes. The last builds the views for two different widget ids and compares request codes.

- [ ] **Step 2: Run them and watch them fail**

Expected: FAIL to compile — no `AddWidgetProvider`.

- [ ] **Step 3: Build the widget**

A `card` background at 22 dp (`widget_pill.xml`, `widget_circle.xml` as plain `<shape>`s, tinted in code), the `accentSoft` pill with a pencil and the placeholder, and the 56 dp accent + circle. Strings: picker name "Přidat událost", a one-line Czech description, and the placeholder "zítra v 15 porada #práce". Register the receiver; `add_widget_info.xml` declares `targetCellWidth`/`Height` 4×1 with `minWidth`/`minHeight` as the API 29 fallback, `previewLayout` on API 31+ for the real thing. On 29 and 30 `previewImage` points at `@mipmap/ic_launcher`, which is what those launchers fall back to anyway — hand-drawn preview art for two API levels Olda does not run is work nobody will see, and he can ask for it if he disagrees.

- [ ] **Step 4: Run them, then the whole unit suite**

Expected: PASS both.

- [ ] **Step 5: Put it on the phone and look**

Run: `./gradlew.bat installRelease` — judge the look in a release build, never in debug, as `CLAUDE.md` requires.
Then: place **Přidat** on the home screen, in the light theme and the dark one. The pill reads "zítra v 15 porada #práce" in `quietInk` on lilac; the + is a violet circle. Tapping either opens Do-day with the editor up and the keyboard on the quick-add line. Say what you saw.

- [ ] **Step 6: Commit**

```bash
git add app/src/main app/src/androidTest/java/cz/olda/doday/widget
git commit -m "feat: Přidat, the first of the new widgets"
```

---

### Task 6: The documents

**Files:**
- Modify: `docs/design.md`, `docs/superpowers/specs/2026-12-03-widgets-design.md`

- [ ] **Step 1: Write what exists into `docs/design.md`**

The widget section gains Přidat beside Měsíc, with its size and what a tap does. The roadmap row and the Open questions entry say which widgets are built and which are part two's.

- [ ] **Step 2: Mark the spec's task order**

Tasks 1–5 of the spec's own order are done; note which plan carries the rest.

- [ ] **Step 3: Check the figures against the code**

Every colour, size and string in the new documentation must match the resource files. Read both; do not copy from this plan.

- [ ] **Step 4: Commit and push**

```bash
git add docs
git commit -m "docs: Přidat is on the home screen"
git push
```

---

## After the last task

- A full `connectedDebugAndroidTest`, with the re-run rule above.
- **Part two is written from here**, with Task 2's `ghostsFor`, Task 3's palette and Task 4's extras as real signatures: the shared loader, the per-widget content builders, the thirteen event icons as drawables, the shared `cookie()`, Další, Dnes, Cíle, Agenda, and the refresh plumbing.
- **The thirteen icon drawables and the shared `cookie()` are deliberately not here.** The spec groups them with the shared pieces, but Přidat draws neither — it has a pencil and a +. Thirteen drawables that nothing consumes yet would be thirteen chances to be wrong before anything could show them.
