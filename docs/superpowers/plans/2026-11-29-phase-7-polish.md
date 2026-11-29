# Phase 7 — Polish Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The widget wears the app's own colours, the first run loses its jank, and every control is legible at the biggest font and hittable with a thumb.

**Architecture:** Three independent groups of tasks. The startup group goes **first** because it carries the one risk that can end it (Task 1 is a gate: if the Baseline Profile plugin refuses AGP 9.5.2, the group is abandoned by a rule written before anyone is tired). The widget group then gives the widget a palette of its own that a test pins to the app's, and the legibility group repairs Plán under a font cap and gives small controls real hit areas. Nothing here changes what any screen says, only how it is coloured, sized and reached.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 (Compose BOM 2026.11.01), AGP 9.5.2, Gradle 9.6.0, Kotlin 2.4.0, `android.graphics` for the widget's bitmap, AndroidX Benchmark 1.5.0 + UiAutomator for profile generation.

**Spec:** `docs/superpowers/specs/2026-11-29-phase-7-polish-design.md`

## Global Constraints

- One `app` module — **bent by Olda on 29 November** for a test-only `:baselineprofile` module; nothing new reaches the installed APK. `CLAUDE.md` records the bend in Task 1.
- New libraries, approved: `androidx.baselineprofile` plugin, `androidx.benchmark:benchmark-macro-junit4`, `androidx.test.uiautomator`. Plus `androidx.profileinstaller` as an explicit `implementation` of `:app` (already transitive at 1.4.0). Nothing else; ask Olda first.
- No dynamic colour anywhere, in the app or the widget.
- Code identifiers in English; every user-facing word in `res/values/strings.xml`, in Czech.
- No `android.*` imports or `Context` in domain logic. The widget is Android-only and must not import Compose.
- Motion only through `ui/motion/Motion.kt`; the app works with animations off.
- Plán shows the whole free window and never scrolls (Olda, 29 November). Where a screen cannot both fit and grow, it caps the font scale at **1.4×**.
- Unit tests are JVM-only with no Compose on the classpath: anything that touches `androidx.compose.ui.graphics.Color` is a device test in `app/src/androidTest`.
- Commands: `gradlew.bat testDebugUnitTest`, `gradlew.bat connectedDebugAndroidTest`. Don't hold the screen on with `adb shell svc power stayon true`.

## Review Focus

Five things the spec implies that no task's obvious tests would reach. Each has a test in the task that owns the code.

1. **A free window taller than the screen can draw.** 23 hours at the largest display size exceeds `PlanMinHourHeight * hours`, and Plán has no scroll — so the last hours are clipped and cannot be dropped on at all. The window must always fit. → Task 4.
2. **The dark-mode setting changed while a widget sits on the home screen.** Nothing in the app ever calls `MonthWidgetProvider.refresh`, so the widget would keep a stale bitmap until the next date change. → Task 2.
3. **A tap on a chip for a day with no free stretch at all** — a day he is away (`isAway`), or a day already over. The chip must say it cannot be placed rather than swallowing the tap. → Task 3.
4. **The generator meeting the permission gate.** A fresh install shows the gate rather than asking, so an ungranted run profiles the gate and misses the first Agenda scroll, which is the jank the measurements found. → Task 1.
5. **A font scale below 1.** A phone set to smaller text must not shrink a hit area below 48 dp nor let a cap grow text. → Tasks 4 and 5.

---

### Task 1: The generator module, and the gate that may end it

**Files:**
- Modify: `gradle/libs.versions.toml`, `settings.gradle.kts`, `app/build.gradle.kts`, `CLAUDE.md`, `docs/design.md`
- Create: `baselineprofile/build.gradle.kts`, `baselineprofile/src/main/AndroidManifest.xml`, `baselineprofile/src/main/java/cz/olda/doday/baselineprofile/StartupProfile.kt`
- Generated and committed: `app/src/release/generated/baselineProfiles/baseline-prof.txt`

**Interfaces:**
- Consumes: nothing.
- Produces: nothing other tasks use. It is first only because it may end its own group.

- [ ] **Step 1: Add the versions and libraries to `gradle/libs.versions.toml`**

`benchmark = "1.5.0"`, `uiautomator = "2.3.0"`; libraries `androidx-benchmark-macro-junit4` (`androidx.benchmark:benchmark-macro-junit4`), `androidx-test-uiautomator` (`androidx.test.uiautomator:uiautomator`), `androidx-profileinstaller` (`androidx.profileinstaller:profileinstaller`, version `1.4.0` to match what is already resolved); plugin `androidx-baselineprofile = { id = "androidx.baselineprofile", version.ref = "benchmark" }`.

- [ ] **Step 2: Create the module and wire it to `:app`**

`include(":baselineprofile")` in `settings.gradle.kts`, below `include(":app")`, with a comment saying this is the one exception to the self-contained note above it and what its limit is. `baselineprofile/build.gradle.kts` applies `com.android.test` and `androidx.baselineprofile`, sets `namespace = "cz.olda.doday.baselineprofile"`, `compileSdk = 37` / `compileSdkMinor = 2`, `minSdk = 29`, `targetProjectPath = ":app"`, and `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`. `:app` applies `alias(libs.plugins.androidx.baselineprofile)`, adds `implementation(libs.androidx.profileinstaller)` and `baselineProfile(project(":baselineprofile"))`.

- [ ] **Step 3: Prove the toolchain accepts it, before writing the journey**

Run: `gradlew.bat :baselineprofile:tasks --all`
Expected: the task list includes a `generate…BaselineProfile` task and the build configures without an error naming AGP or `newDsl`.

**If it fails:** set `benchmark = "1.6.0-alpha02"` and run again. If that fails too, stop the group here and do Step 9 instead: this is the decision rule from the spec, and it is not a judgement call to re-open.

- [ ] **Step 4: Write the journey**

`StartupProfile.kt`: a class with `@get:Rule val rule = BaselineProfileRule()` and one `@Test fun journey()` calling `rule.collect(packageName = "cz.olda.doday")`. Inside the block: `pressHome()`, `startActivityAndWait()`, then grant the calendar if the gate is up — find the gate by its own tag (`ui/permission/CalendarPermissionScreen`'s button) and accept the system dialog through UiAutomator, because this phone refuses `pm grant`. Then wait for Agenda, fling its list twice, and visit Den, Týden and Plán through the tab bar's `tab-CALENDAR` / `tab-PLAN` tags. Waits are `wait(Until.hasObject(...), 5_000)`, never sleeps.

- [ ] **Step 5: Give the module the wake machinery**

`WakefulRunner` and the `wakeTheDevice` / `restoreDeviceSettings` tasks live in `app/build.gradle.kts` keyed to that project's own `connected*AndroidTest` tasks, so the new module's long run gets none of them. Copy the two task registrations into `baselineprofile/build.gradle.kts`, keyed to its own instrumentation task. A generation run that dozes half way through produces a profile of nothing.

- [ ] **Step 6: Generate the profile with the phone connected**

Run: `gradlew.bat :app:generateReleaseBaselineProfile`
Expected: BUILD SUCCESSFUL, and `app/src/release/generated/baselineProfiles/baseline-prof.txt` exists.

- [ ] **Step 7: Check the profile covers the journey, not the gate**

Run: `grep -c "cz/olda/doday/ui/agenda" app/src/release/generated/baselineProfiles/baseline-prof.txt`
Expected: a count above zero. Zero means the run never got past the permission gate (Review Focus 4) — fix Step 4's granting, do not accept the profile.

- [ ] **Step 8: Measure what it bought, and write the numbers down**

Install the release build, `adb shell cmd package compile --reset cz.olda.doday`, then three `am start -W` cold starts and one Agenda fling read through `dumpsys gfxinfo`. Add the after-numbers beside the spec's before-numbers in `docs/design.md` → Carried out of Phase 7.

- [ ] **Step 9 (only if Step 3 ended the group): record it and move on**

Write the measurements from the spec into `docs/design.md` → Roadmap as the Phase 7 start-up answer, say the bar was already met and why the profile was dropped, revert the module and the catalog entries, and leave `CLAUDE.md` alone. Then go to Task 2.

- [ ] **Step 10: Record the bend in `CLAUDE.md`**

Change the Fixed choices line to say one `app` module plus a test-only `:baselineprofile` module whose only job is generating the profile, and that nothing else may join it.

- [ ] **Step 11: Commit**

```bash
git add gradle/libs.versions.toml settings.gradle.kts app/build.gradle.kts baselineprofile CLAUDE.md docs/design.md app/src/release/generated
git commit -m "perf: a baseline profile from a generator that can be re-run"
```

---

### Task 2: The widget in the app's own colours

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/WidgetPalette.kt`, `app/src/main/java/cz/olda/doday/widget/WidgetRefresh.kt`
- Modify: `app/src/main/java/cz/olda/doday/widget/MonthWidgetProvider.kt` (`draw`'s dark read and the `Colors` class, lines ~225–265), `app/src/main/java/cz/olda/doday/ui/theme/Color.kt`, `app/src/main/java/cz/olda/doday/ui/month/MonthCell.kt:39-40,109`, `app/src/main/java/cz/olda/doday/ui/settings/SettingsSheet.kt`, `docs/design.md`
- Test: `app/src/androidTest/java/cz/olda/doday/widget/WidgetPaletteTest.kt`, `app/src/test/java/cz/olda/doday/widget/WidgetRefreshTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `DoDayColors.holiday: Color` (a tenth role); `WidgetPalette(val background: Int, val text: Int, val textSecondary: Int, val accent: Int, val onAccent: Int, val holiday: Int)` with `WidgetPalette.of(dark: Boolean): WidgetPalette`; `fun widgetNeedsRefresh(before: CalendarSettings, after: CalendarSettings): Boolean`.

- [ ] **Step 1: Write the failing palette test**

```kotlin
@Test fun theWidgetUsesTheAppsOwnColours() {
    val light = WidgetPalette.of(dark = false)
    assertEquals(LightColors.background.toArgb(), light.background)
    assertEquals(LightColors.text.toArgb(), light.text)
    assertEquals(LightColors.textSecondary.toArgb(), light.textSecondary)
    assertEquals(LightColors.accent.toArgb(), light.accent)
    assertEquals(LightColors.onAccent.toArgb(), light.onAccent)
    assertEquals(LightColors.holiday.toArgb(), light.holiday)
}

@Test fun andItsOwnDarkOnes() {
    val dark = WidgetPalette.of(dark = true)
    assertEquals(DarkColors.background.toArgb(), dark.background)
    assertEquals(DarkColors.holiday.toArgb(), dark.holiday)
}
```

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.widget.WidgetPaletteTest`
Expected: FAIL — `WidgetPalette` and `DoDayColors.holiday` do not exist.

- [ ] **Step 3: Promote the holiday red into the palette**

Add `holiday: Color` to `DoDayColors` with a KDoc saying it is the red a holiday's date wears and that the widget reads it too; `LightColors.holiday = Color(0xFFC62828)`, `DarkColors.holiday = Color(0xFFFF8A80)` — the values already in `MonthCell.kt`. Delete `HolidayRed`/`HolidayRedDark` and read `colors.holiday` at `MonthCell.kt:109`. Add the row to `docs/design.md` → Look.

- [ ] **Step 4: Write `WidgetPalette` and make the test pass**

Six roles, `of(dark)` returning the light or dark set as `Int`s, with the hex literals written out — the widget must not import Compose, which is exactly why Step 1's test exists.

Run: the command from Step 2. Expected: PASS.

- [ ] **Step 5: Draw with it**

In `MonthWidgetProvider`: delete the `Colors` class with both its dynamic-colour branch and its teal fallback, and take colours from `WidgetPalette.of(dark)`. The mapping: card `background`, month name and date numbers `text`, weekday letters `textSecondary` (weekends included — they lose the colour of their own), the today cookie `accent` with its number `onAccent`, event dots `accent`, a public holiday's **number** `holiday` with the pill behind it gone, and an observance's dot `textSecondary` so it is still there and is not mistaken for an event. Nothing else about the drawing changes.

- [ ] **Step 6: Take dark mode from the app, not the phone**

`draw` reads `Configuration.UI_MODE_NIGHT_MASK` today. `load` already reads `SettingsStore(context).settings.first()`, so carry `theme.darkMode` through `Data` and resolve it with `darkTheme(mode, systemDark)` from `ui/theme/Theme.kt` — one rule for the app and the home screen.

- [ ] **Step 7: Write the failing refresh test**

```kotlin
@Test fun aDarkModeChangeReachesTheWidget() {
    val before = CalendarSettings()
    val after = before.copy(theme = ThemeSettings(darkMode = DarkMode.DARK))
    assertTrue(widgetNeedsRefresh(before, after))
}

@Test fun aChangeTheWidgetCannotSeeDoesNot() {
    val before = CalendarSettings()
    assertFalse(widgetNeedsRefresh(before, before.copy(defaultReminderMinutes = 30)))
}
```

- [ ] **Step 8: Run it, then write `widgetNeedsRefresh` in `WidgetRefresh.kt`**

True when `theme.darkMode`, `calendarChoices`, `calendarsConfigured` or `holidayCountries` differ — the four the widget draws from. Call it where Nastavení saves, and call `MonthWidgetProvider.refresh(context)` when it answers true.

Run: `gradlew.bat testDebugUnitTest --tests "cz.olda.doday.widget.WidgetRefreshTest"`. Expected: PASS.

- [ ] **Step 9: Strike the stale note in `docs/design.md`**

Line ~184 says the widget colours itself from `android.R.color.system_*` and that Phase 7 restyles it. Strike it through and say what it does now, in the style of the other closed notes.

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget app/src/main/java/cz/olda/doday/ui/theme/Color.kt app/src/main/java/cz/olda/doday/ui/month/MonthCell.kt app/src/main/java/cz/olda/doday/ui/settings/SettingsSheet.kt app/src/test/java/cz/olda/doday/widget app/src/androidTest/java/cz/olda/doday/widget docs/design.md
git commit -m "feat: the widget wears the app's own colours"
```

---

### Task 3: A tap on a chip plans it

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/plan/PlanGaps.kt`, `app/src/main/java/cz/olda/doday/ui/plan/PlanStrip.kt`, `app/src/main/java/cz/olda/doday/ui/plan/PlanScreen.kt`, `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`, `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/ui/plan/PlanGapsTest.kt`, `app/src/androidTest/java/cz/olda/doday/ui/plan/PlanTapTest.kt`

**Interfaces:**
- Consumes: `planGaps`, `holds`, `plannedDraft`, and `DoDayApp`'s existing `plan(row, at, calendarId, goalId)`.
- Produces: `fun firstFit(gaps: List<PlanGap>, lengthMinutes: Int): Int?`; `PlanStrip(rows, modifier, chip, onTap: (Plannable) -> Unit, canPlace: (Plannable) -> Boolean)`; and on `PlanScreen`, `onTapRow: (Plannable, LocalDateTime) -> Unit`, which is what `PlanStrip`'s `onTap` becomes once the screen has added the day and the minute.

- [ ] **Step 1: Write the failing test for `firstFit`**

```kotlin
@Test fun firstFitTakesTheEarliestStretchThatHoldsIt() {
    val gaps = listOf(PlanGap(360, 400), PlanGap(600, 800))
    assertEquals(600, firstFit(gaps, 90))
}

@Test fun firstFitRefusesWhenNothingHoldsIt() {
    assertNull(firstFit(listOf(PlanGap(360, 400)), 90))
}

@Test fun firstFitRefusesAnEmptyDay() {
    assertNull(firstFit(emptyList(), 30))
}
```

- [ ] **Step 2: Run them to watch them fail**

Run: `gradlew.bat testDebugUnitTest --tests "cz.olda.doday.ui.plan.PlanGapsTest"`
Expected: FAIL — unresolved reference `firstFit`.

- [ ] **Step 3: Implement `firstFit` in `PlanGaps.kt`**

The first gap that `holds` the length, at its own `startMinute`. Its KDoc says why the earliest rather than the best: a tap is "put it somewhere sensible", and the drag is there for "put it exactly here".

- [ ] **Step 4: Run them again**

Expected: PASS.

- [ ] **Step 5: Write the failing device tests**

In `PlanTapTest`, with the same `shell(...)` helper shape `PlanDragTest` uses (its own `FakeSettings(CalendarSettings(planCalendarId = 2L))`, so it never reads the phone's store), walking to tomorrow:

```kotlin
@Test fun tappingAChipPlansItInTheFirstStretchThatHoldsIt()
// one 60-minute item, a day with 6:00-7:30 free before a long meeting:
// tap plan-chip-a → a capsule exists at 6:00 and the Undo bar is on screen.

@Test fun tappingAChipThatCannotBePlacedDoesNothing()
// a 90-minute item on that same day: plan-chip-a carries plan-chip-full-a,
// the tap writes nothing, and no Undo bar appears.

@Test fun aDayHeIsAwayPlacesNothing()
// an all-day non-routine event on the day: every chip is marked full.
```

The third is Review Focus 3.

- [ ] **Step 6: Run them to watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.plan.PlanTapTest`
Expected: FAIL — the chips have no click, so nothing is written.

- [ ] **Step 7: Give the chip a tap and a full state**

`PlanStrip` takes `onTap` and `canPlace`. A chip that can be placed gets `clickable(role = Role.Button)`; one that cannot keeps the tag `plan-chip-<id>`, adds `plan-chip-full-<id>`, drops to the dimmed look the gaps already use, and takes no click. The word for it goes in `strings.xml` (Czech), beside `plan_nothing_free`.

- [ ] **Step 8: Wire it in `PlanScreen` and the shell**

`PlanScreen` computes `canPlace` from the gaps it already has (`firstFit(gaps, row.lengthMinutes) != null`) and calls a new `onTapRow: (Plannable, LocalDateTime) -> Unit` with the day on screen and that minute. In `DoDayApp`, that goes to the same `plan(row, at, where)` the drag ends in — Undo bar, the Někdy item leaving the store, `PlanCalendarSheet` asking its one question if `planCalendar` is null, exactly as `onCarryEnd` does it. No new writer, no editor.

- [ ] **Step 9: Run both suites**

Run: `gradlew.bat testDebugUnitTest` and the Step 6 command.
Expected: PASS, and `PlanDragTest` still green — the drag's path is untouched.

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/plan app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt app/src/main/res/values/strings.xml app/src/test/java/cz/olda/doday/ui/plan/PlanGapsTest.kt app/src/androidTest/java/cz/olda/doday/ui/plan/PlanTapTest.kt
git commit -m "feat: a chip can be tapped as well as carried"
```

---

### Task 4: Plán at the biggest font, and a window that always fits

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/layout/ScaledWidth.kt`, `app/src/main/java/cz/olda/doday/ui/month/MonthCell.kt:54,80`, `app/src/main/java/cz/olda/doday/ui/plan/PlanHeight.kt`, `app/src/main/java/cz/olda/doday/ui/plan/PlanTimeline.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/plan/PlanHeightTest.kt`, `app/src/androidTest/java/cz/olda/doday/ui/plan/PlanBigFontTest.kt`

**Interfaces:**
- Consumes: `planHourHeight(available: Dp, window: FreeWindow): Dp`.
- Produces: `const val MOST_FONT_SCALE = 1.4f` in `ui/layout/ScaledWidth.kt`; `planHourHeight` unchanged in signature, changed in rule.

- [ ] **Step 1: Write the failing height test**

```kotlin
/** Olda's own window, on his own phone: the mockup's 38 dp. */
@Test fun anHourFillsTheSpaceTheWindowHas() {
    assertEquals(34.dp, planHourHeight(544.dp, FreeWindow(LocalTime.of(6, 0), LocalTime.of(22, 0))))
}

/** Review Focus 1: a window too tall for the screen must still fit on it. */
@Test fun aWindowTallerThanTheScreenStillFitsOnIt() {
    val window = FreeWindow(LocalTime.MIDNIGHT, LocalTime.of(23, 0))
    val hours = window.minutes / 60
    val tall = planHourHeight(400.dp, window) * hours
    assertTrue("the window needs $tall of 400.dp", tall <= 400.dp)
}
```

- [ ] **Step 2: Run them to watch the second one fail**

Run: `gradlew.bat testDebugUnitTest --tests "cz.olda.doday.ui.plan.PlanHeightTest"`
Expected: FAIL — `PlanMinHourHeight` is a floor, so 23 hours ask for 644 dp of 400 and the bottom of the day is clipped off a screen that cannot scroll.

- [ ] **Step 3: Make the window fit**

`planHourHeight` returns `available / hours` with no floor; the `hours <= 0` guard stays. `PlanMinHourHeight` keeps its name and value but stops being a floor: its KDoc says it is the smallest hour a thumb can comfortably mean, that a window wide enough to go under it is drawn smaller anyway, and that aiming survives it because what a finger aims at is a gap's outline and the drop snaps to the quarter. Rewrite `planHourHeight`'s KDoc too — the current prose promises a scroll that does not exist and Olda's decision is that it never will.

- [ ] **Step 4: Run them again**

Expected: PASS.

- [ ] **Step 5: Write the failing big-font test**

`PlanBigFontTest` renders `PlanScreen` inside `CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f))`:

```kotlin
@Test fun theLastHourIsStillOnScreenAtDoubleTheFontSize()
// plan-hour-21's bottom is inside plan-timeline's bounds.

@Test fun theWholeWindowIsStillDroppableAtDoubleTheFontSize()
// the last gap's bounds are inside the grid's, so a drop on it answers.

@Test fun aSmallerFontDoesNotShrinkTheHours()
// fontScale = 0.85f: the hour height is what fontScale 1 gives. Review Focus 5.
```

- [ ] **Step 6: Run them to watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.plan.PlanBigFontTest`
Expected: FAIL — the hour labels and the "Volno 2 h" cedulka grow with the font and push past the hour they belong to.

- [ ] **Step 7: Cap the font where Plán cannot grow**

Move `MOST_SCALE` out of `MonthCell.kt` into `ui/layout/ScaledWidth.kt` as `MOST_FONT_SCALE`, with a KDoc saying it is the house answer for a screen that must fit and cannot scroll, and that Olda chose it on 29 November over making Plán scroll. `MonthCell` reads it from there. `PlanTimeline` draws its hour labels and gap sayings inside a `LocalDensity` whose `fontScale` is `coerceAtMost(MOST_FONT_SCALE)`, and nothing below 1 (Review Focus 5).

- [ ] **Step 8: Run both suites**

Run: `gradlew.bat testDebugUnitTest` and the Step 6 command, plus `PlanDragTest` and `PlanScreenTest`.
Expected: PASS throughout — the drag's geometry reads the same hour height it always did.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/layout app/src/main/java/cz/olda/doday/ui/month/MonthCell.kt app/src/main/java/cz/olda/doday/ui/plan app/src/test/java/cz/olda/doday/ui/plan/PlanHeightTest.kt app/src/androidTest/java/cz/olda/doday/ui/plan/PlanBigFontTest.kt
git commit -m "fix: the free window fits the screen, and the font stops growing before it"
```

---

### Task 5: Hit areas a thumb can mean

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/layout/TouchTarget.kt`
- Modify: `ui/plan/PlanScreen.kt:245`, `ui/week/WeekScreen.kt:178`, `ui/month/MonthScreen.kt:270`, `ui/agenda/AgendaScreen.kt:161`, `ui/event/EventDetailScreen.kt:202`, `ui/agenda/GhostRow.kt:93,108`, `ui/day/GhostCapsule.kt:99,114`, `ui/settings/CalendarRow.kt:149,166`, `ui/day/HourGrid.kt:273`, `docs/design.md`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/layout/TouchTargetTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `fun Modifier.touchTarget(): Modifier` in `ui/layout/TouchTarget.kt` — reserves 48 dp around a control without changing what it draws.

- [ ] **Step 1: Write the failing test**

One test per offender, each asserting the tagged node's width and height are at least 48 dp: `plan-back`, `plan-forward`, their twins on Týden and Měsíc, Agenda's settings button, the detail screen's back, `ghost-accept-<id>` and `ghost-dismiss-<id>` in both Agenda and Den, Nastavení's per-calendar edit and delete. Plus the two that cannot be 48 dp and say so:

```kotlin
@Test fun theHandleTakesHalfOfATallCapsuleAndNoMoreOfAShortOne()
// a two-hour capsule: the handle's height is 48.dp.
// a twenty-minute capsule: the handle is at most half the capsule, and
// tapping the capsule's upper half still opens the event.

@Test fun aSmallerFontDoesNotShrinkThem()
// fontScale = 0.85f: plan-back is still at least 48.dp. Review Focus 5.
```

- [ ] **Step 2: Run it to watch it fail**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.layout.TouchTargetTest`
Expected: FAIL, naming the 40 dp arrows, the 44 dp buttons, the 28 and 24 dp ghost buttons and the 14 dp handle.

- [ ] **Step 3: Write `Modifier.touchTarget()`**

`sizeIn(minWidth = 48.dp, minHeight = 48.dp)` with the drawn content centred inside it, so the paint is unchanged and only the reserved box grows. Its KDoc says why 48: it is Android's own minimum and the spec's anti-goal is targets that change the look.

- [ ] **Step 4: Apply it to the eleven controls**

Each is a `Box` with a `clickable` and a `size(…)`. The `size` stays where it draws the circle or the icon's background; `touchTarget()` goes outside it, before the `clickable`. Where a row's own height would grow past its design, give the row the smaller drawn size and the control the reserved one.

- [ ] **Step 5: The handle's own rule**

`HourGrid`'s handle is inside a clipped capsule, so its hit area can only grow inwards. Give it `min(48.dp, capsuleHeight / 2)`, with the 14 dp strip still what gets drawn: a tall capsule gets a real target, a short one keeps its own tap, and the editor stays the way to change a short event — which is the call the spec already made.

- [ ] **Step 6: Run it**

Run: the Step 2 command, then `gradlew.bat connectedDebugAndroidTest`
Expected: PASS, and nothing else in the suite broken — in particular `MoveEventTest` and `HapticsTest`, which aim at the handle.

- [ ] **Step 7: Rewrite the roadmap's accessibility row**

`docs/design.md` → Roadmap, Phase 7's "Done when" says "TalkBack reaches every action". Replace it with what Olda decided on 29 November — legible at the biggest font, every control hittable, nothing reachable by dragging alone — and add a line to the Phase 7 notes saying the screen reader is out, not owed, and why.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui app/src/androidTest/java/cz/olda/doday/ui/layout docs/design.md
git commit -m "fix: every control is a thumb wide"
```

---

### Task 6: The rest of the app at the biggest font

Task 4 fixed the screen most likely to break. This one looks at the others, which nobody has
tried at 200 %: what breaks cannot be listed before it is seen, which is why this task is a test
first and a list of repairs second. The pattern for each repair is already fixed — a row that can
grow, grows; a screen that must fit caps at `MOST_FONT_SCALE`.

**Files:**
- Test: `app/src/androidTest/java/cz/olda/doday/ui/layout/BigFontTest.kt`
- Modify: whichever of `ui/agenda/`, `ui/editor/`, `ui/shell/FloatingBar.kt`, `ui/week/`, `ui/inbox/` the test finds wanting.

**Interfaces:**
- Consumes: `MOST_FONT_SCALE` and `scaledWidth` from `ui/layout/ScaledWidth.kt` (Task 4), `Modifier.touchTarget()` (Task 5).
- Produces: nothing.

- [ ] **Step 1: Write the audit test**

`BigFontTest` renders each screen inside `CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f))` and asserts, per screen, that the words a decision needs are whole rather than cut: Agenda's event rows (title and time), the editor sheet's rows and its save button, the tab bar's labels, Týden's day bands, the Inbox's goal rows. "Whole" is `assertTextEquals` against the string the screen was given, so an ellipsis fails it; for the bar and the sheet it is also that the control is still inside the root's bounds.

- [ ] **Step 2: Run it and read what it says**

Run: `gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.layout.BigFontTest`
Expected: some of them fail. The failures are the task's actual subject; note each one in the commit message.

- [ ] **Step 3: Repair each failure**

A row whose height is fixed in dp and holds text gets room to grow, or its column widened through `scaledWidth`. A screen that cannot grow — the bar, and anything that must stay on one line to mean what it says — caps at `MOST_FONT_SCALE`. No truncation: the spec's anti-goal is text cut off mid-word.

- [ ] **Step 4: Run it until it passes, then the whole suite**

Run: the Step 2 command, then `gradlew.bat testDebugUnitTest` and `gradlew.bat connectedDebugAndroidTest`
Expected: PASS throughout.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui app/src/androidTest/java/cz/olda/doday/ui/layout/BigFontTest.kt
git commit -m "fix: the rest of the app at twice the font size"
```
