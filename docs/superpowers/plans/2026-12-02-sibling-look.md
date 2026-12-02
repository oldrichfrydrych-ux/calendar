# Sibling look Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make Do-day read as the task app's sibling — Manrope, a cool palette built as the
counterpart of the task app's warm one, the same corner radii and a dark floating bottom bar —
while keeping its own accent and content, and add one door from Agenda into the task app.

**Architecture:** Everything lands in the existing theme files. `DoDayColors` gains the task app's
role names and seven new roles, and `ContrastTest` is what proves the values rather than the eye.
Type and shapes are one-line scale changes behind the existing `DoDayTypeSet`/`DoDayShapes`. The
jump into the task app sits behind a small interface, the way calendar storage and notifications
already do, so no domain code gains an `android.*` import. No screen's layout changes.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 (BOM 2026.11.01), JUnit 4, Compose UI test.

**Spec:** `docs/superpowers/specs/2026-12-02-sibling-look-design.md`

## Global Constraints

- One `app` module (plus the test-only `:baselineprofile`). No new module, no new library.
- Code identifiers in English; every user-facing string in `app/src/main/res/values/strings.xml`, in Czech.
- No `android.*` import and no `Context` in domain logic. Android-only work sits behind a small interface in its own file.
- Windows commands: `gradlew.bat`. Unit tests `./gradlew.bat testDebugUnitTest`; device tests `./gradlew.bat connectedDebugAndroidTest`.
- Test first: write the failing test, run it and watch it fail, implement, run it again.
- Motion comes from `ui/motion/Motion.kt` (Quick, Move, Playful). No hand-picked durations. Animations stay interruptible and the app works with animator duration scale 0.
- Commit at the end of each task with a clear message, then push.
- `docs/design.md` → Look is rewritten in Task 7 and not before: until then the document and the code disagree, which is why Task 7 is not optional.
- **Device-test lore:** a run whose failures are *all* `java.lang.IllegalStateException: No compose hierarchies found in the app.` is the phone's "Stay awake" setting fighting the runner, not the code. Re-run those classes with `-Pandroid.testInstrumentationRunnerArguments.class=<comma-separated>` and report honestly: every test passed, but not in one run. Never turn the setting off.

## Review Focus

1. **A phone carrying `font_face=INTER`, `PLEX` or `NOTO` from the trial** must come up in Manrope, not Nunito — otherwise Olda installs the update and sees no change at all. Test in Task 2.
2. **The task app absent, or present with its launcher activity disabled** — `getLaunchIntentForPackage` returns null in both cases and the button must not be drawn. Test in Task 5.
3. **Text scaled past 1.5×** on the now-dark bar: the labels come off and the four tabs go back to equal shares, and the icon colours must still read against `bar`. Test in Task 4.
4. **Animator duration scale 0** ("Remove animations"): the new Agenda button must appear and be clickable with no animation running. Test in Task 5.
5. **The widget in the dark theme** moves from `#121216` to `#1C1B23` because its base is now `card`; a widget still reading the old value is a role that drifted. Test in Task 6.

---

### Task 1: The palette

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/theme/Color.kt` (whole file)
- Modify: `app/src/main/java/cz/olda/doday/widget/WidgetPalette.kt`
- Modify: every file the compiler names after the rename (`ui/**`, `widget/**` — roughly 40 files, mechanical)
- Test: `app/src/test/java/cz/olda/doday/ui/theme/ContrastTest.kt`, `app/src/test/java/cz/olda/doday/widget/WidgetPaletteTest.kt`

**Why the widget's colours are in this task and not in Task 6:** `WidgetPaletteTest` compares the
widget's ints against `LightColors`/`DarkColors` role by role. Change one side alone and the suite
is red until the other catches up, which would leave a commit that cannot be tested. The widget's
*typeface* is independent and waits for Task 6.

**Interfaces:**
- Produces: `DoDayColors` with `paper`, `card`, `accentSoft`, `ink`, `quietInk`, `lines`, `accent`, `onAccent`, `accentText`, `holiday`, `nowLine`, `bar`, `barSelectedPill`, `onBar`, `onBarUnselected`, `barAccent`, `onBarAccent` — all `Color`, all constructor properties. `LightColors` and `DarkColors` keep their names.
- Renames consumed everywhere: `background`→`paper`, `surface`→`card`, `text`→`ink`, `textSecondary`→`quietInk`, `hairline`→`lines`.

- [ ] **Step 1: Write the failing tests in `ContrastTest.kt`**

Extend `assertTextRoles` to walk `paper`, `card` and `accentSoft` with `ink`, `quietInk` and
`nowLine`, and add:

```kotlin
@Test fun lightBarRolesAreReadable() = assertBarRoles(LightColors, "light")
@Test fun darkBarRolesAreReadable() = assertBarRoles(DarkColors, "dark")

/** The bar is a near-black field in both themes, so what sits on it is measured against it. */
private fun assertBarRoles(colors: DoDayColors, theme: String) {
    atLeast(4.5, colors.onBar, colors.bar, "$theme onBar on bar")
    atLeast(4.5, colors.onBarUnselected, colors.bar, "$theme onBarUnselected on bar")
    atLeast(4.5, colors.onBar, colors.barSelectedPill, "$theme onBar on barSelectedPill")
    atLeast(3.0, colors.barAccent, colors.bar, "$theme barAccent on bar")
    atLeast(3.0, colors.onBarAccent, colors.barAccent, "$theme onBarAccent on barAccent")
}

@Test fun theNowLineHoldsOverEveryCapsule() {
    for (c in CalendarColor.entries) {
        atLeast(3.0, LightColors.nowLine, c.lightCapsule, "light nowLine over ${c.name}")
        atLeast(3.0, DarkColors.nowLine, c.darkCapsule, "dark nowLine over ${c.name}")
    }
}

/**
 * The accent is the one role that may not go on the bar: 2.51:1 there, which is why
 * `barAccent` exists. Pinned so nobody "simplifies" the two back into one.
 */
@Test fun theAccentItselfWouldNotHoldOnTheBar() {
    assertTrue(contrastRatio(LightColors.accent, LightColors.bar) < 3.0)
}
```

Do **not** assert anything about `barSelectedPill` against `bar`, or `onBar` against
`onBarUnselected`: the spec declares both deliberately untested, and the selected tab is marked by
its label and its width.

In `WidgetPaletteTest.kt`, point the existing role comparisons at the new names and add Review
Focus 5 — the widget is a card lying on the wallpaper, not a screen:

```kotlin
@Test fun theWidgetIsACardNotAScreen() {
    assertEquals(LightColors.card.toArgb(), WidgetPalette.of(dark = false).card)
    assertEquals(DarkColors.card.toArgb(), WidgetPalette.of(dark = true).card)
}
```

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat testDebugUnitTest --tests "cz.olda.doday.ui.theme.ContrastTest"`
Expected: FAIL to compile — `paper`, `nowLine`, `bar`, `barAccent` and the rest are not members of
`DoDayColors`.

- [ ] **Step 3: Rewrite `DoDayColors`, `LightColors` and `DarkColors`**

Seventeen roles. Keep one KDoc line per role saying what it is for, in the voice the file already
uses. Values, light then dark:

`paper` #F6F5FB / #121216 · `card` #FFFFFF / #1C1B23 · `accentSoft` #EFEDF8 / #2A2442 ·
`ink` #1B1B22 / #F1F0F6 · `quietInk` #5A5A68 / #A7A6B4 · `lines` #E3E1EC / #2A2933 ·
`accent` #5B3FD1 / #9F8CFF · `onAccent` #FFFFFF / #1B1430 · `accentText` #432CA6 / #C3B8FF ·
`holiday` #C62828 / #FF8A80 · `nowLine` #C63F22 / #FF7A59 · `bar` #1B1B22 / #231F2E ·
`barSelectedPill` #332D47 / #3A3350 · `onBar` #F1F0F6 / #F1F0F6 ·
`onBarUnselected` #A7A6B4 / #A7A6B4 · `barAccent` #9F8CFF / #9F8CFF ·
`onBarAccent` #1B1430 / #1B1430.

- [ ] **Step 4: Follow the compiler through the rename**

Run: `./gradlew.bat compileDebugKotlin` and fix each named site. Mechanical: no call site changes
which role it asks for, only what that role is called. The floating settings circle in
`AgendaScreen.kt` is the one judgement call — its face was `background` and becomes **`card`**, so
it stays white against the now-tinted paper.

- [ ] **Step 5: Re-value the widget's six ints**

In `WidgetPalette.kt`, rename its six roles to `card`, `ink`, `quietInk`, `accent`, `onAccent`,
`holiday` and set them from the table above — light #FFFFFF, #1B1B22, #5A5A68, #5B3FD1, #FFFFFF,
#C62828; dark #1C1B23, #F1F0F6, #A7A6B4, #9F8CFF, #1B1430, #FF8A80. No `lines`: the widget draws
no rules and gains nothing to draw here. Update the file's KDoc, which says "six roles, not nine".

- [ ] **Step 6: Run the whole unit suite**

Run: `./gradlew.bat testDebugUnitTest`
Expected: PASS, `WidgetPaletteTest` included.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/cz/olda/doday app/src/test/java/cz/olda/doday
git commit -m "feat: the palette turns cool and names its roles as the task app does"
```

---

### Task 2: Manrope, and the end of the trial

**Files:**
- Create: `app/src/main/res/font/manrope.ttf` (upstream Google Fonts `ofl/manrope/Manrope[wght].ttf`, byte-for-byte, renamed)
- Delete: `app/src/main/res/font/inter.ttf`, `ibmplexsans.ttf`, `notosans.ttf`
- Modify: `ui/theme/FontChoice.kt`, `data/Settings.kt`, `ui/theme/Theme.kt`, `ui/settings/SettingsSheet.kt`, `res/values/strings.xml`, `THIRD-PARTY-NOTICES.md`
- Test: `app/src/test/java/cz/olda/doday/ui/theme/FontChoiceTest.kt`, `TypeSetTest.kt`, `app/src/androidTest/java/cz/olda/doday/ui/theme/FontTrialTest.kt`, `app/src/androidTest/java/cz/olda/doday/data/SettingsStoreTest.kt`

**Interfaces:**
- Consumes: Task 1's roles.
- Produces: `enum class FontChoice { MANROPE, NUNITO }` — `MANROPE` first, so it is `entries.first()`. `FontChoice.weightFor(design: Int): Int` unchanged in shape; Manrope answers 500/600/700 for 700/800/900 exactly as `INTER` did. `ThemeSettings.face` defaults to `FontChoice.MANROPE`; `DoDayTheme`'s `face` parameter defaults to `FontChoice.MANROPE`.

- [ ] **Step 1: Write the failing tests**

In `FontChoiceTest.kt`, replace the four-face tests with:

```kotlin
@Test fun manropeIsTheGroteskScale() {
    assertEquals(500, FontChoice.MANROPE.weightFor(700))
    assertEquals(600, FontChoice.MANROPE.weightFor(800))
    assertEquals(700, FontChoice.MANROPE.weightFor(900))
}

@Test fun nunitoKeepsItsOwn() {
    assertEquals(900, FontChoice.NUNITO.weightFor(900))
}

@Test fun theTrialIsDownToTwo() {
    assertEquals(listOf(FontChoice.MANROPE, FontChoice.NUNITO), FontChoice.entries.toList())
}
```

In `SettingsStoreTest.kt`, the migration — this is Review Focus 1:

```kotlin
@Test fun aFaceFromTheTrialBecomesManrope() = runBlocking {
    for (gone in listOf("INTER", "PLEX", "NOTO")) {
        context.store.edit { it[faceKey] = gone }
        assertEquals(FontChoice.MANROPE, SettingsStore(context).settings.first().theme.face)
    }
}

@Test fun aPhoneWithNoFaceStoredGetsManrope() = runBlocking {
    context.store.edit { it.remove(faceKey) }
    assertEquals(FontChoice.MANROPE, SettingsStore(context).settings.first().theme.face)
}
```

`aPhoneWithNoFaceStoredGetsNunito` and `aFaceNobodyKnowsFallsBackToNunito` are replaced by these
two; `theChosenFaceSurvivesBeingStored` keeps its shape with `FontChoice.NUNITO` as the value it
round-trips.

And in `TypeSetTest.kt`, which holds the scale itself — the sizes must not move when the face
does, because the spec changes the family and the weights and nothing else:

```kotlin
@Test fun manropeTakesTheGroteskWeights() {
    val set = typeSetOf(FontChoice.MANROPE)
    assertEquals(32.sp, set.title.fontSize)
    assertEquals(FontWeight(700), set.title.fontWeight)
    assertEquals(FontWeight(500), set.small.fontWeight)
}

@Test fun bothFacesShareEverySize() {
    val manrope = typeSetOf(FontChoice.MANROPE)
    val nunito = typeSetOf(FontChoice.NUNITO)
    assertEquals(nunito.title.fontSize, manrope.title.fontSize)
    assertEquals(nunito.body.lineHeight, manrope.body.lineHeight)
}
```

The existing four-face assertions (`fourFacesAreFourFamilies` and its neighbours) come down to
two.

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat testDebugUnitTest --tests "cz.olda.doday.ui.theme.*"`
Expected: FAIL to compile — `FontChoice.MANROPE` does not exist.

- [ ] **Step 3: Download Manrope and verify it is upstream**

The variable font from the Google Fonts repository, one `wght` axis. Record its version and the
copyright line from the binary's own name table — not from memory — for the notices file.

- [ ] **Step 4: Cut `FontChoice` down to two and move the defaults**

`MANROPE(R.font.manrope, quiet = 500, solid = 600, loud = 700)` and `NUNITO` unchanged. Then the
three defaults: `ThemeSettings.face`, `DoDayTheme`'s parameter, and `SettingsStore`'s
`enumOr(...)` fallback. The migration in Step 1's test needs no mapping table — a stored name that
is no longer a `FontChoice` falls back, and the fallback is now Manrope.

- [ ] **Step 5: Update the picker's strings and the notices**

`settings_font_manrope` "Manrope"; delete `settings_font_inter`, `settings_font_plex`,
`settings_font_noto`. Rewrite `settings_font_hint` for two faces. In `THIRD-PARTY-NOTICES.md`
replace the three OFL entries with one for Manrope and change "four font binaries" to two.

- [ ] **Step 6: Run the unit suite and the device trial test**

Run: `./gradlew.bat testDebugUnitTest`
Then: `./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.theme.FontTrialTest,cz.olda.doday.data.SettingsStoreTest`
Expected: PASS. `FontTrialTest` asserts distinct widths per face — with two faces its
`distinct().size` assertions become 2, and `goingBackToNunitoGivesNunitoBack` keeps its job.

- [ ] **Step 7: Commit**

```bash
git add app/src/main app/src/test app/src/androidTest THIRD-PARTY-NOTICES.md
git commit -m "feat: Manrope, the task app's typeface, and three trial faces out of the APK"
```

---

### Task 3: The shape scale

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/theme/Shape.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/theme/ShapeTest.kt` (create)

**Interfaces:**
- Produces: `DoDayShapes` with `extraSmall` 8, `small` 12, `medium` 16, `large` 20, `extraLarge` 22. `DoDayShape.card` becomes 22 dp; `DoDayShape.capsule` is untouched.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun theScaleMatchesTheTaskApp() {
    assertEquals(listOf(8.dp, 12.dp, 16.dp, 20.dp, 22.dp), DoDayShapes.radii())
}

/** A sheet's top corner comes from extraLarge, and may not be rounder than a card. */
@Test fun aSheetIsNoRounderThanACard() {
    assertEquals(22.dp, DoDayShapes.extraLarge.radius())
    assertEquals(22.dp, DoDayShape.card.radius())
}

/** The capsule is the calendar's signature and this change does not touch it. */
@Test fun theCapsuleIsUntouched() {
    assertEquals(CornerSize(50), DoDayShape.capsule.topStart)
}
```

`radii()` and `radius()` are test-local helpers reading a `RoundedCornerShape`'s top-start size;
write them in the test file, not in production code. If `DoDayShape.capsule` is not a percentage
corner, assert whatever it is today — the point is that this test fails if someone changes it.

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew.bat testDebugUnitTest --tests "cz.olda.doday.ui.theme.ShapeTest"`
Expected: FAIL — `extraLarge` is 28 dp and `medium`/`large` resolve to `DoDayShape.chip`/`card`.

- [ ] **Step 3: Set the five roles to the figures above**

Keep `DoDayShape.capsule` as it is — it is the calendar's signature and the spec protects it.

- [ ] **Step 4: Run it and the suite**

Run: `./gradlew.bat testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/theme/Shape.kt app/src/test/java/cz/olda/doday/ui/theme/ShapeTest.kt
git commit -m "feat: the corners match the task app's scale"
```

---

### Task 4: The dark bottom bar

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/FloatingBar.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/FloatingBarColorsTest.kt` (create)

**Interfaces:**
- Consumes: Task 1's `bar`, `barSelectedPill`, `onBar`, `onBarUnselected`, `barAccent`, `onBarAccent`.
- Produces: no new API. The bar's surface is `bar` in both themes; the selected pill `barSelectedPill`; the selected tab's icon and label `onBar`; the other icons `onBarUnselected`; the add button `barAccent` with its glyph in `onBarAccent`.

- [ ] **Step 1: Write the failing test**

A device test, because this is what the eye checks and the colours come from a composition local:

```kotlin
/** The bar's own field, in the LIGHT theme, is the near-black `bar` and not white. */
@Test fun theBarIsDarkInTheLightTheme() {
    // render DoDayTheme(darkTheme = false) { … }, then:
    assertEquals(LightColors.bar, pixelAtCentreOf("bottom-bar"))
}

/** The plain accent is 2.51:1 on that field, so the add button must wear `barAccent`. */
@Test fun theAddButtonWearsBarAccent() {
    assertEquals(LightColors.barAccent, pixelAtCentreOf("bottom-bar-add-face"))
}

/** Review Focus 3: at 1.6× the labels come off and the colours still read. */
@Test fun pastOneAndAHalfTimesTextTheLabelsComeOff() {
    // fontScale 1.6f: no tab shows its label, and four tabs take equal shares
}
```

`pixelAtCentreOf(tag)` is a test-local helper: `onNodeWithTag(tag).captureToImage()` and read the
middle pixel. Assert through the tags the bar already has and add one only where there is none;
check `FloatingBar.kt` for the current tag names before writing the test rather than trusting the
ones above.

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.shell.FloatingBarColorsTest`
Expected: FAIL — the light bar is `card`-white and the add button is `accent`.

- [ ] **Step 3: Point the bar at its six roles**

The structure does not change: the selected tab keeps its label and its extra width, the other
three stay icons alone, and the 1.5× rule in `BarGeometry.kt`/`BarSlimming.kt` is untouched. The
shadow under the bar stays; on a dark bar it reads as depth rather than as a halo.

- [ ] **Step 4: Run it and the suite**

Run the class again, then `./gradlew.bat testDebugUnitTest`.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/shell app/src/androidTest/java/cz/olda/doday/ui/shell
git commit -m "feat: the bottom bar goes dark, like the task app's"
```

---

### Task 5: The door into the task app

**Files:**
- Create: `app/src/main/java/cz/olda/doday/task/TaskAppDoor.kt` (the interface and its Android implementation — one small file, Android-only, in its own package)
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/java/cz/olda/doday/ui/agenda/AgendaScreen.kt`, `res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/task/TaskAppDoorTest.kt` (create), `app/src/androidTest/java/cz/olda/doday/ui/agenda/TaskAppButtonTest.kt` (create)

**Interfaces:**
- Produces:
  ```kotlin
  interface TaskAppDoor {
      /** True when there is something to open. False hides the control entirely. */
      val isOpen: Boolean
      /** Opens the task app. Does nothing when [isOpen] is false. */
      fun open()
  }
  ```
  plus `fun taskAppDoor(context: Context): TaskAppDoor`, whose implementation asks
  `context.packageManager.getLaunchIntentForPackage(TASK_APP_PACKAGE)` once, and
  `const val TASK_APP_PACKAGE = "cz.olda.tasks"`.
- Consumes: Task 1's `card` and `quietInk` for the circle, mirroring `SettingsButton`.

- [ ] **Step 1: Write the failing tests**

The JVM test takes a fake package manager, so "not installed" is testable without uninstalling
anything — this is Review Focus 2:

```kotlin
@Test fun aDoorWithNoIntentIsShut()        // isOpen == false when the lookup returns null
@Test fun aDoorWithAnIntentIsOpen()
@Test fun aShutDoorStartsNothing()         // open() on a shut door launches no intent
```

The device test, on Olda's phone where `cz.olda.tasks` is installed:

```kotlin
@Test fun theButtonIsThereWhenTheTaskAppIs()      // tag "agenda-taskapp" exists
@Test fun aShutDoorDrawsNoButton()                // with a shut fake door, the tag does not exist
@Test fun theButtonWorksWithAnimationsOff()       // Review Focus 4, animator scale 0
```

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat testDebugUnitTest --tests "cz.olda.doday.task.*"`
Expected: FAIL to compile — no `TaskAppDoor`.

- [ ] **Step 3: Write `TaskAppDoor.kt`**

The interface, the Android implementation over `PackageManager`, and the constant. Keep it under
fifty lines and keep `Context` inside this file.

- [ ] **Step 4: Declare the package in the manifest**

```xml
<queries>
    <package android:name="cz.olda.tasks" />
</queries>
```

A sibling of `<application>`, not inside it. Without it the lookup returns null on API 30 and up
even when the task app is installed — which is every phone this runs on.

- [ ] **Step 5: Put the button beside the settings circle**

In `AgendaScreen.kt`, the existing `AnimatedVisibility(visible = !slim, …)` at
`Alignment.TopEnd` gains a `Row` holding the new circle then `SettingsButton`, with the task-app
circle first so settings stays where Olda's thumb already knows it. The new circle copies
`SettingsButton`'s shape exactly — 44 dp of `card`, `touchTarget()` outside it, `Icons.Rounded`
checklist glyph in `quietInk` — with test tags `agenda-taskapp` and `agenda-taskapp-face`. It is
not drawn at all when the door is shut. New string: `task_app_open` "Otevřít Úkoly".

- [ ] **Step 6: Run both suites**

Run: `./gradlew.bat testDebugUnitTest`
Then: `./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.ui.agenda.TaskAppButtonTest`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add app/src/main app/src/test app/src/androidTest
git commit -m "feat: one door from Agenda into the task app"
```

---

### Task 6: The widget's typeface

**Files:**
- Create: `app/src/main/res/font/manrope_family.xml`
- Delete: `app/src/main/res/font/nunito_family.xml`
- Modify: `app/src/main/java/cz/olda/doday/widget/MonthWidgetProvider.kt:156-158`

**Interfaces:**
- Consumes: Task 2's `R.font.manrope`. The widget's colours were done in Task 1.

- [ ] **Step 1: Write the family XML**

`manrope_family.xml` declaring the instances the provider asks for. The platform `Typeface` path
cannot use Compose's `FontVariation`, which is why this XML exists at all: naming a weight alone
would leave the variable file at its default 400 and let the renderer fake the difference.

- [ ] **Step 2: Point the provider at it and drop the weights**

`R.font.manrope_family` in place of `R.font.nunito_family`, and the two `Typeface.create` weights
come down from **800/700 to 600/500** — the grotesk scale from the spec. Unconditionally Manrope:
the widget does not read `font_face`, and the spec says why.

- [ ] **Step 3: Run the suite**

Run: `./gradlew.bat testDebugUnitTest`
Expected: PASS. There is no unit test for a `Typeface` the JVM cannot load; the check is Step 4,
and this run is only to prove nothing else broke.

- [ ] **Step 4: Look at the home screen**

`./gradlew.bat installDebug`, then the widget in both themes: the month's name and the date
numbers in Manrope rather than Nunito, today's cookie violet with its number readable on it, a
holiday red, and the card no longer near-black in the dark theme. This is the task's real
verification — say what you saw.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget app/src/main/res/font
git commit -m "feat: the widget joins the family"
```

---

### Task 7: The documents say what the app looks like

**Files:**
- Modify: `docs/design.md` (→ Look, and the Components paragraph about the bottom bar)

**Interfaces:**
- Consumes: the final values from Tasks 1–6.

- [ ] **Step 1: Rewrite `docs/design.md` → Look**

The colour table becomes the seventeen roles with their measured ratios; the Type line becomes
Manrope at 500/600/700; Shapes gets the 8–22 scale with cards at 22; Components says the bottom
bar is dark in both themes. Delete the whole "**Under trial, 1 December**" paragraph and the open
question "Which face the app keeps" — both are answered.

- [ ] **Step 2: Record the authority rule**

One line under Look: the mockups keep authority over layout and structure; colour, typeface and
radii come from this document, as Olda accepted on 2 December. Without it the next reader finds a
document that contradicts `docs/mockups/screens.png` and no note saying which wins.

- [ ] **Step 3: Add the door and the picker to the document**

Agenda's description gains the task-app circle. The Nastavení row keeps its line, now as a
two-face picker that is still meant to be deleted.

- [ ] **Step 4: Check the figures against the code**

Every hex in the table has to match `Color.kt`, and every ratio has to match what `ContrastTest`
asserts. Read both; do not copy from this plan.

- [ ] **Step 5: Commit and push**

```bash
git add docs/design.md
git commit -m "docs: the document describes the sibling look"
git push
```

---

## After the last task

- `./gradlew.bat installRelease` and judge the smoothness and the new colours in a release build,
  never in debug.
- A full `connectedDebugAndroidTest`, with the Stay-awake re-run rule above.
- The APK should be about 3.6 MB: Nunito plus Manrope, with Inter, Plex and Noto gone.
