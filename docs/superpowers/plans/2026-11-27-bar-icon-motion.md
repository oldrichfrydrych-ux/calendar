# Animated tab icons Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Each tab in the floating bar answers a tap with a movement of its own, and the chosen tab's icon shows it is chosen.

**Architecture:** Two pieces. The per-icon transforms are a pure function of a spring's progress in a new `ui/shell/TabIconMotion.kt`, unit-tested the way `BarGeometry` is. `FloatingBar` drives one `Animatable` per tab through that function with `graphicsLayer`, and crossfades the outlined vector into the filled one on selection.

**Tech Stack:** Kotlin, Compose (BOM 2026.11.01 / material3 1.5.0), `material-icons-extended` 1.7.8 — `Icons.Outlined.*` beside `Icons.Rounded.*`. No new dependency.

**Spec:** `docs/superpowers/specs/2026-11-27-bar-icon-motion-design.md`

## Global Constraints

- Every animation uses Quick, Move or Playful from `ui/motion/Motion.kt`. No hand-picked durations anywhere.
- The flourish is Playful; the fill crossfade is Quick.
- At progress 1 every transform is the identity, so Android's "Remove animations" needs no special case.
- Nothing in the tap path waits for an animation: the screen changes immediately, and a second tap restarts the movement from where it is.
- The tab stays one semantics node carrying its Czech label; icons stay decorative (`contentDescription = null`).
- No new user-facing text, so no `strings.xml` change.
- Code identifiers English; `TabIconMotion.kt` holds no `android.*` import beyond `androidx.compose` value classes already used by `BarGeometry`.

## Review Focus

1. **A second tap during the first movement.** It must restart from where the icon is, never queue or jump. No test can see a `graphicsLayer`; checked by eye in a release build.
2. **A tab changed from elsewhere** — a tapped reminder navigates to Agenda. The fill morph must follow selection, which Task 2's icon tests pin wherever selection comes from. That the flourish does *not* fire is by construction — it is launched from `onClick` and nowhere else — and is not observable in a test.
3. **Animations removed.** Selection must still read: the chosen tab wears the filled icon on the next frame. Pinned in Task 2.
4. **The four movements must differ from each other** — the anti-goal is four icons doing the same shrug. Pinned in Task 1 as a pairwise comparison at the start of the movement.
5. **Spring overshoot past progress 1.** Playful goes past its target; every transform has to stay sensible there (the tray dips below rest, the clock settles back). Pinned in Task 1.

---

### Task 1: The transforms

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/shell/TabIconMotion.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/shell/TabIconMotionTest.kt`

**Interfaces:**
- Produces: `enum class TabFlourish { PAGE_TURN, SETTLE, SWEEP, LIFT }`; `data class IconTransform(val rotationX: Float = 0f, val rotationZ: Float = 0f, val scaleX: Float = 1f, val scaleY: Float = 1f, val liftDp: Float = 0f)`; `fun flourishAt(kind: TabFlourish, progress: Float): IconTransform`.
- Consumes: nothing.

- [ ] **Step 1: Write the failing unit tests.** In `TabIconMotionTest`:
  - `atRestEveryFlourishIsTheIdentity` — for every `TabFlourish`, `flourishAt(kind, 1f) == IconTransform()`.
  - `eachIconMovesDifferently` — the four transforms at `progress = 0f` are pairwise different.
  - `thePageTurnStartsTiltedAndSquashed` — `flourishAt(PAGE_TURN, 0f)` has `rotationX == -14f` and `scaleY == 0.88f`.
  - `theGridStartsSmallAndCrooked` — `flourishAt(SETTLE, 0f)` has `rotationZ == -8f`, `scaleX == 0.9f`, `scaleY == 0.9f`.
  - `theClockSweepsAFullTurn` — `flourishAt(SWEEP, 0f).rotationZ == -360f`.
  - `theTrayStartsLifted` — `flourishAt(LIFT, 0f).liftDp == -8f`.
  - `theOvershootCarriesPastRest` — at `progress = 1.1f`: `LIFT`'s `liftDp` is above 0, `SWEEP`'s `rotationZ` is above 0, and `PAGE_TURN`'s `rotationX` is above 0 — each having gone past rest rather than stopping dead.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL, unresolved reference `flourishAt`.
- [ ] **Step 3: Implement.** Each kind is one line of linear interpolation on `(1 - progress)`, so progress 1 is the identity and the spring's overshoot continues past it: `PAGE_TURN` `rotationX = -14f * (1 - p)` with `scaleY = 0.88f + 0.12f * p`; `SETTLE` `rotationZ = -8f * (1 - p)` with both scales `0.9f + 0.1f * p`; `SWEEP` `rotationZ = -360f * (1 - p)`; `LIFT` `liftDp = -8f * (1 - p)`.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: a movement per tab icon".

---

### Task 2: The bar wears them

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/Destination.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/FloatingBar.kt`
- Modify: `docs/design.md`
- Test: `app/src/test/java/cz/olda/doday/ui/shell/BarSlimmingTest.kt` (extend)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/FloatingBarLayoutTest.kt` (extend)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/AppShellReducedMotionTest.kt` (extend)

**Interfaces:**
- Consumes: Task 1's `flourishAt`, `TabFlourish`, `IconTransform`.
- Produces: `Destination.icon` becomes the outlined vector and `Destination.iconSelected` the filled one, plus `Destination.flourish: TabFlourish`; the icon node is tagged `icon-<DESTINATION>-filled` or `icon-<DESTINATION>-outlined`, and only the one with alpha above 0.01 is in the tree, as the label already does.

- [ ] **Step 1: Write the failing unit test.** In `BarSlimmingTest`: `resetGivesTheLabelsBack` — scroll past the threshold so `slim` is true, call `reset()`, `slim` is false, and a further scroll of less than the threshold does not slim it again (the travel count was cleared too). This covers the `reset()` shipped in the Phase 2 fix pass without one.
- [ ] **Step 2: Write the failing device tests.** In `FloatingBarLayoutTest`:
  - `theChosenTabWearsTheFilledIcon` — tap Kalendář; `icon-CALENDAR-filled` exists in the unmerged tree and `icon-CALENDAR-outlined` does not.
  - `anUnchosenTabWearsTheOutlinedIcon` — with Agenda chosen, `icon-PLAN-outlined` exists and `icon-PLAN-filled` does not.
  - `theIconsAreInvisibleToTalkBack` — `icon-AGENDA-filled` is absent from the merged tree and present in the unmerged one, so the tab is still one node with its Czech label.
  - In `AppShellReducedMotionTest`: `selectionStillReadsWithAnimationsRemoved` — at motion scale zero, tapping each tab leaves that tab's filled icon in the tree.
- [ ] **Step 3:** Run `gradlew.bat testDebugUnitTest` and `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: FAIL on the four new tests.
- [ ] **Step 4: Implement `Destination`.** `icon` takes the `Icons.Outlined.*` vector of the same name, `iconSelected` the `Icons.Rounded.*` one it has today, and each entry names its `flourish`: Agenda `PAGE_TURN`, Kalendář `SETTLE`, Plán `SWEEP`, Inbox `LIFT`.
- [ ] **Step 5: Implement the bar.** In `Tab`: an `Animatable` for the flourish progress, started from its current value on every tap (`onClick` first calls `onSelect`, then launches the animation, so the screen never waits); `Motion.playful()` for it, `Motion.quick()` for the selection alpha. One `graphicsLayer` on the icon applies the `IconTransform`, with `liftDp` converted through `LocalDensity`. The two vectors stack in a `Box`, each drawn only while its alpha is above 0.01, tagged as the Interfaces block says. The selected icon's 1 → 1.12 → 1 pop rides the same Playful spring as the flourish.
- [ ] **Step 6:** Run `gradlew.bat testDebugUnitTest` and `gradlew.bat connectedDebugAndroidTest --rerun`. Expected: PASS. A full device run may need a couple of class-filtered batches; see `docs/design.md` → Carried out of Phase 2.
- [ ] **Step 7: Judge it on the phone.** `gradlew.bat installRelease`, then every tab tapped several times, a re-tap of the chosen tab, two taps in quick succession, "Remove animations" on, dark theme, largest font.
- [ ] **Step 8:** Rewrite the "Switch tab" row of `docs/design.md` → Motion so it says what the bar does now, and commit "feat: the bar's icons answer a tap".
