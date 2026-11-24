# Phase 0 · Set-up — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Expressive Calendar becomes Do-day: new name and package, the old screens gone, the Option 2 "Soft" theme and motion tokens in place, and a four-tab app shell whose floating bar and tab switches already move the way `docs/design.md` → Motion describes.

**Architecture:** One `app` module. The existing engine (`data/`, `notify/`, `widget/`) stays. A new `ui/` holds `theme/` (colours, type, shapes), `motion/` (springs and the animations-enabled check) and `shell/` (navigation, bar, placeholder screens). Navigation Compose drives the four top-level destinations.

**Tech Stack:** Kotlin 2.4, AGP 9.2, Jetpack Compose (stable BOM), Material 3, Navigation Compose, JUnit 4, Compose UI tests.

**Spec:** `docs/design.md`

## Global Constraints

- App id and package `cz.olda.doday`, app name "Do-day", minimum SDK 29, one `app` module, Gradle Kotlin DSL.
- Code identifiers in English. Every user-facing string in `res/values/strings.xml`, in Czech.
- No dynamic colour. Keep `LICENSE`, `THIRD-PARTY-NOTICES.md` and a credit to Expressive Calendar in the README.
- Only these library changes are approved: the stable Compose BOM and the Material 3 it brings (replacing the alpha BOM and `material3:1.5.0-alpha25`), `androidx.navigation:navigation-compose`. Nothing else without asking Olda.
- Every animation uses `Motion.quick()`, `Motion.move()` or `Motion.playful()` from Task 5. No `tween(…)` with hand-picked durations.
- A task is done only when `gradlew.bat testDebugUnitTest` passes and, with the phone connected and unlocked, `gradlew.bat connectedDebugAndroidTest` passes.
- **Two devices answer `adb`** on Olda's PC (as in the task app). Run device tests with `ANDROID_SERIAL` set to the phone and check the Gradle output names `CPH2493`. The phone's screen must be unlocked.
- Commit at the end of every task and push.

## Review Focus

1. **"Remove animations" on** (animator duration scale 0) → tabs still switch, the selected pill lands on the right tab, nothing waits forever. Test in Task 6.
2. **Fast double tap on two tabs** → the pill and the content end on the second tab, no flicker back. Test in Task 6.
3. **Dark mode** → every text pair in the theme meets 4.5:1 contrast. Tested as a function in Task 4.
4. **Largest system font size** → bar labels stay on one line and don't overlap the add button. Checked in Task 7.

---

### Task 1: Rename to Do-day

**Files:**
- Modify: `app/build.gradle.kts` (`namespace`, `applicationId`, `minSdk = 29`), `settings.gradle.kts` (`rootProject.name = "Do-day"`), `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml` (`app_name` = "Do-day"), `README.md`
- Move: `app/src/main/java/app/expressivecalendar/**` → `app/src/main/java/cz/olda/doday/**`; `app/src/test/java/app/expressivecalendar/**` → `app/src/test/java/cz/olda/doday/**` (package lines updated)

- [ ] **Step 1: Baseline.** Run `gradlew.bat testDebugUnitTest`. `IcsTest` passes before anything changes.
- [ ] **Step 2: Rename** the package directories and every `package` / `import` line; set `namespace` and `applicationId` to `cz.olda.doday`; `minSdk = 29`; `app_name` = "Do-day".
- [ ] **Step 3: README.** Title "Do-day", one paragraph saying what it is, and a credit line: "Built on Expressive Calendar by Najeer-k11 (MIT), https://github.com/Najeer-k11/expressive-calendar". Remove the Play Store badges and screenshots of the old app.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest` → `IcsTest` still passes.
- [ ] **Step 5:** `gradlew.bat installDebug`. On the phone the launcher shows "Do-day (debug)" or "Do-day"; it installs beside any old Expressive Calendar because the app id changed.
- [ ] **Step 6: Commit** "chore: rename to Do-day (cz.olda.doday)" and push.

### Task 2: Remove the old screens

**Files:**
- Delete: everything under `app/src/main/java/cz/olda/doday/ui/` (CalendarApp, CalendarDock, CalendarViewModel, Components, Glass, screens, sheets, theme)
- Modify: `data/Settings.kt` (drop the `palette` setting and its `ui.theme.Palette` import; keep the other settings and their stored keys), `MainActivity.kt` (shows an empty placeholder until Task 6)
- Modify: `app/build.gradle.kts` (drop the `ExperimentalMaterial3ExpressiveApi` opt-in)

- [ ] **Step 1:** Delete `ui/`. Fix compile errors only by removing references to deleted code, never by moving old UI code elsewhere.
- [ ] **Step 2:** `MainActivity` calls `setContent { Text("Do-day") }` for now.
- [ ] **Step 3:** Keep `widget/MonthWidgetProvider.kt` compiling (it uses `R.font.google_sans_flex` until Task 4 swaps the font).
- [ ] **Step 4:** Run the unit tests; install; the app opens to the placeholder text and the widget still draws.
- [ ] **Step 5: Commit** "chore: remove Expressive Calendar screens" and push.

### Task 3: Stable libraries and Navigation Compose

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`

- [ ] **Step 1:** Replace the alpha Compose BOM with the latest stable Compose BOM, remove the pinned `material3 = "1.5.0-alpha25"` so Material 3 comes from the BOM, and delete the comments that explain the alpha choice.
- [ ] **Step 2:** Add `androidx.navigation:navigation-compose` (latest stable, 2.8 or later for predictive back and shared elements).
- [ ] **Step 3:** Build, run the unit tests, install. Nothing visible changes.
- [ ] **Step 4: Commit** "build: stable Compose BOM, add Navigation Compose" and push.

### Task 4: Option 2 theme

**Files:**
- Create: `ui/theme/Color.kt`, `ui/theme/CalendarColors.kt`, `ui/theme/Contrast.kt`, `ui/theme/Type.kt`, `ui/theme/Shape.kt`, `ui/theme/Theme.kt`
- Add: `app/src/main/res/font/nunito.ttf` (the variable Nunito from Google Fonts, `ofl/nunito/Nunito[wght].ttf`, renamed); delete `res/font/google_sans_flex.ttf`
- Modify: `widget/MonthWidgetProvider.kt` (use `R.font.nunito`), `THIRD-PARTY-NOTICES.md` (Nunito, SIL OFL 1.1)
- Test: `app/src/test/java/cz/olda/doday/ui/theme/ContrastTest.kt`

**Interfaces:**
- `data class DoDayColors(background, surface, accentSoft, text, textSecondary, hairline, accent, onAccent, accentText: Color)` with `LightColors` and `DarkColors`.
- `enum class CalendarColor(lightStrong, lightCapsule, lightOnCapsule, darkStrong, darkCapsule, darkOnCapsule: Color)` with `WORK, PERSONAL, STUDY, TASKS, FAMILY, MONEY, HOME`.
- `fun contrastRatio(a: Color, b: Color): Double` — WCAG formula, pure Kotlin.
- `@Composable fun DoDayTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)` providing `LocalDoDayColors` and the Nunito typography; no dynamic colour.

Light values are the table in `docs/design.md` → Look (`onAccent` = #FFFFFF). Proposed dark values, confirmed on the phone in Task 7:

| Role | Dark |
| --- | --- |
| background | #121216 |
| surface | #1C1B23 |
| accentSoft | #2A2442 |
| text | #F1F0F6 |
| textSecondary | #A7A6B4 |
| hairline | #2A2933 |
| accent | #9F8CFF |
| onAccent | #1B1430 |
| accentText | #C3B8FF |

| Calendar | Dark strong | Dark capsule | Dark text on capsule |
| --- | --- | --- | --- |
| WORK | #8FB0FF | #22345E | #DCE6FF |
| PERSONAL | #6FD39A | #173D2A | #CDEFD9 |
| STUDY | #FFAA77 | #4A2A17 | #FFE0CC |
| TASKS | #B8A8FF | #2E2652 | #E6DEFF |
| FAMILY | #FF8CC0 | #4A1E33 | #FFD9EA |
| MONEY | #F2C14E | #43340A | #FFE7A8 |
| HOME | #D9A784 | #3D2C21 | #F3E4D8 |

- [ ] **Step 1: Failing test.** `ContrastTest` asserts, for both themes: `text`, `textSecondary` and `accentText` on `background` ≥ 4.5; `accentText` on `accentSoft` ≥ 4.5; `onAccent` on `accent` ≥ 3.0 (icons); every calendar's on-capsule colour on its capsule ≥ 4.5; and `contrastRatio(Color.Black, Color.White)` ≈ 21.
- [ ] **Step 2:** Run it, see it fail (nothing exists yet).
- [ ] **Step 3: Implement** the colours, `contrastRatio`, typography (Nunito with `FontVariation` weights 700, 800, 900; title 32/900, heading 17/900, body 16/800 and 15/700, small 13/700, tabular figures for times) and shapes (cards and sheets 24 dp, chips 20 dp).
- [ ] **Step 4:** Run the tests → pass. Install; the placeholder text now uses Nunito.
- [ ] **Step 5: Commit** "feat: Option 2 theme (colours, Nunito, shapes)" and push.

### Task 5: Motion tokens

**Files:**
- Create: `ui/motion/Motion.kt`, `ui/motion/AnimationsEnabled.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/motion/MotionTest.kt`

**Interfaces:**
- `object Motion` with constants `QUICK_DAMPING = 1f`, `QUICK_STIFFNESS = 1500f`, `MOVE_DAMPING = 0.9f`, `MOVE_STIFFNESS = 400f`, `PLAYFUL_DAMPING = 0.65f`, `PLAYFUL_STIFFNESS = 400f`, and `fun <T> quick(visibilityThreshold: T? = null): SpringSpec<T>`, `move(…)`, `playful(…)` built with `spring(…)`.
- `@Composable fun rememberAnimationsEnabled(): Boolean` — false when `Settings.Global.ANIMATOR_DURATION_SCALE` is 0. Android-only, its own file. Compose already ends animations instantly at scale 0; this check is for later things that must change behaviour, such as an infinite pulse.

- [ ] **Step 1: Failing test.** `MotionTest` checks each spec's `dampingRatio` and `stiffness` against the constants and that the constants match the table in `docs/design.md` → Motion.
- [ ] **Step 2:** Run → fail. **Step 3:** Implement. **Step 4:** Run → pass.
- [ ] **Step 5: Commit** "feat: motion tokens (Quick, Move, Playful)" and push.

### Task 6: App shell with the floating bar

**Files:**
- Create: `ui/shell/Destination.kt`, `ui/shell/DoDayApp.kt`, `ui/shell/FloatingBar.kt`, `ui/shell/PlaceholderScreen.kt`
- Modify: `MainActivity.kt` (`setContent { DoDayTheme { DoDayApp() } }`, edge-to-edge), `AndroidManifest.xml` (`android:enableOnBackInvokedCallback="true"` on the application), `res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/AppShellTest.kt`

**Interfaces:**
- `enum class Destination(route: String, labelRes: Int, icon)` with `AGENDA`, `CALENDAR`, `PLAN`, `INBOX`; labels "Agenda", "Kalendář", "Plán", "Inbox".
- Every top-level screen carries `Modifier.testTag("screen-${destination.name}")`. The add button's content description is the string `add` = "Přidat".

**What it looks like and how it moves** (`docs/design.md` → Look, Motion):
- White floating pill bar, 16 dp from the sides and the bottom, 64 dp high, soft shadow, above the system navigation bar.
- The selected tab is an accent-soft pill with icon and label; the others are icon-only with content descriptions. The add button is an accent circle at the right end.
- Changing tab: the pill slides to the new tab with `Motion.move()` and its label fades in with `Motion.quick()`; the content swaps with `AnimatedContent`: old content fades out quickly, new content fades in while scaling from 0.98 to 1 with `Motion.move()`.
- The pill's position animates through `graphicsLayer`/offset lambdas, not padding, so the bar never re-lays out mid-animation.
- Back from any tab other than Agenda returns to Agenda; back on Agenda leaves the app (system back-to-home preview).
- Placeholder screens show their title (32/900) and a line "Brzy" in secondary text.

- [ ] **Step 1: Failing tests.** `AppShellTest`: (a) the app starts on Agenda (`screen-AGENDA` shown, its tab selected); (b) tapping each tab shows its screen and marks it selected; (c) tapping Kalendář then Inbox quickly ends on Inbox, with the clock paused and then advanced; (d) with `composeTestRule.mainClock.autoAdvance = false`, after one frame the content is mid-transition, and after advancing 1,000 ms it has settled; (e) the add button with "Přidat" is displayed.
- [ ] **Step 2:** Run on the phone → fail.
- [ ] **Step 3: Implement** the destinations, bar, navigation host and placeholders.
- [ ] **Step 4:** Run unit and device tests → pass.
- [ ] **Step 5:** `gradlew.bat installRelease`. On the phone, switching tabs feels instant and the pill glides; tapping fast between tabs never flickers.
- [ ] **Step 6: Commit** "feat: app shell with animated floating bar" and push.

### Task 7: Check on the phone

**Files:**
- Modify: `docs/design.md` (dark colours confirmed or adjusted; Open questions updated)

- [ ] **Step 1: Dark theme.** Olda switches the phone to dark mode and looks at the bar and a placeholder screen. Adjust the dark values if he asks; `ContrastTest` must still pass.
- [ ] **Step 2: Remove animations.** Olda turns on Settings → Accessibility → "Remove animations" (wording varies by phone). Tabs still switch, the pill jumps straight to the right place. Turn it off again.
- [ ] **Step 3: Largest font.** At the largest system font size the bar labels stay on one line and clear of the add button.
- [ ] **Step 4:** Record the confirmed dark colours in `docs/design.md`; tick the dark-theme open question.
- [ ] **Step 5: Commit** "docs: Phase 0 checked on the phone" and push.

**Phase 0 is done when** the app with the new name, theme and bar runs on Olda's phone and tabs switch with their animation, in light and dark, with and without "Remove animations".
