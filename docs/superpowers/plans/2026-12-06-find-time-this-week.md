# "Najdi čas tento týden" Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this
> plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fill the bottom half of Týden with the suggestion section the approved mockup has
there — a goal's ring, its count, and the time Do-day would give it — and draw those same times
dashed on the bands above, which is what the mockup's own caption promises.

**Architecture:** Nothing new is decided about *when* a goal should go: `slots` already answers
that, and the app and the widgets both read it through `ghostsFor`. This plan adds a second
answer beside the first — the same question asked again with the chosen day off the table — and
a screen that draws the pair. The section sits below the pager rather than inside it, because it
is always about *this* week however far ahead the bands are scrolled; the dashed marks sit
inside it, placed by date, so they appear on the page that holds their day and nowhere else.

**Tech Stack:** Kotlin, Compose, Material 3. No new libraries.

**Spec:** `docs/design.md` — the Screens table's Týden row, and "Carried out of the audit,
5 December", whose last paragraph names this as the next thing Týden wants. The approved mockup
is `docs/mockups/screens.png`, third phone.

## Global Constraints

- Kotlin, Compose, Material 3 from the stable Compose BOM, one `app` module.
- Code identifiers in English; user-facing text only in `res/values/strings.xml`, in Czech.
- No `android.*` imports or `Context` in domain logic: the offer rules go in `ui/inbox/Suggest.kt`
  beside the ones they reuse, and stay pure.
- All motion uses the springs in `ui/motion/Motion.kt`. No hand-picked durations.
- The app must work with animator duration scale 0.
- Touch targets 48 dp (`ThumbTarget`).

## What the mockup settles

- Heading **"Najdi čas tento týden"**, with a quiet caption to its right: **"čárkovaně v pásech"**.
- One row per goal that is behind: progress ring, title, a second line, and the times on the right.
- The first time is a **filled accent** chip; a second, when there is one, is **`accentSoft`** —
  an alternative, not a second booking.
- Rows are separated by a hairline, not carded: the mockup draws them on the paper.

## Review Focus

- A week with no goals behind at all — the section must take no room rather than draw a heading
  over nothing.
- A goal whose only fitting day is today: there is no alternative, and one chip must not become
  an empty second chip.
- The pager on a week that is not this one: the section still says "tento týden" and still
  offers this week's times, while the bands show no dashed marks because none of those days are
  on screen.
- Animator duration scale 0: the chips and the rows must still arrive.
- A long goal title beside two chips on a narrow phone: the title ellipsizes, the chips are not
  squeezed out.

---

### Task 1: The second time

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/inbox/Suggest.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/inbox/OffersForTest.kt`

**Interfaces:**
- Consumes: `slots`, `suggest`, `periodOf`, the private `holding`/`daysOf` in the same file.
- Produces:
  ```kotlin
  data class Offer(
      val goalId: String,
      val title: String,
      val lengthMinutes: Int,
      val at: LocalDateTime,
      val orElse: LocalDateTime?,
  )

  fun offersFor(
      goals: List<Goal>,
      counted: (Goal) -> Int,
      instances: List<EventInstance>,
      choices: CalendarChoices,
      now: LocalDateTime,
      window: FreeWindow = FreeWindow.Default,
  ): List<Offer>
  ```

The rule for `orElse`: the same `suggest`, over the same period, with the chosen day removed
from `days` and every goal's chosen slot held as booked. So it is never the same day, never
double-books another goal's offer, and is null when the week has nothing else to give.

- [ ] **Step 1: Write the failing tests** in `OffersForTest.kt`, the fixtures copied from
  `GhostsForTest.kt` (same `choices`, `today` = 1 December 2026, `now` = 09:00):
  - `anOfferCarriesTheSameTimeTheGhostDoes` — `offersFor(...).first().at` equals
    `ghostsFor(...).first().at`.
  - `theSecondTimeIsOnAnotherDay` — a goal with an open week gets an `orElse` whose
    `toLocalDate()` differs from `at.toLocalDate()`.
  - `aWeekWithOnlyOneOpenDayHasNoSecondTime` — every day but today packed 6–22 leaves
    `orElse` null.
  - `theSecondTimeNeverLandsOnAnotherGoalsFirst` — two goals, neither `orElse` equals any
    other goal's `at`.
  - `aGoalThatIsNotBehindMakesNoOffer` — `counted` at target yields an empty list.

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat testDebugUnitTest --tests "*OffersForTest*"`
Expected: FAIL — unresolved reference `offersFor`.

- [ ] **Step 3: Implement `Offer` and `offersFor` in `Suggest.kt`**

`offersFor` calls `slots` once, builds the held events from every non-null slot with the
existing private `holding`, then for each goal with a slot calls `suggest` again over
`daysOf(today, periodOf(goal, today).endInclusive)` minus the chosen day.

- [ ] **Step 4: Run them and watch them pass**

Run: `gradlew.bat testDebugUnitTest --tests "*OffersForTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/inbox/Suggest.kt app/src/test/java/cz/olda/doday/ui/inbox/OffersForTest.kt
git commit -m "feat: a goal gets a second time to fall back on"
```

---

### Task 2: The ring, shared

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/inbox/GoalRing.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/inbox/GoalRow.kt` (drop its private `Ring`)

**Interfaces:**
- Produces: `@Composable fun GoalRing(done: Int, target: Int, modifier: Modifier = Modifier)` —
  the arc `GoalRow` already draws, moved out whole so Týden draws the same one.

- [ ] **Step 1: Move `Ring` into `GoalRing.kt` as `GoalRing`**, unchanged but for the name and
  a `modifier` parameter, and have `GoalRow` call it.

- [ ] **Step 2: Run the suite to prove nothing moved**

Run: `gradlew.bat testDebugUnitTest`
Expected: PASS, the same count as before.

No new test: this step adds no behaviour. Task 3's device test is what holds the ring on Týden.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/inbox/GoalRing.kt app/src/main/java/cz/olda/doday/ui/inbox/GoalRow.kt
git commit -m "refactor: one ring, drawn for both screens"
```

---

### Task 3: The section

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/week/FindTime.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/week/FindTimeTest.kt`

**Interfaces:**
- Consumes: `Offer` (Task 1), `GoalRing` (Task 2), `Goal`, `ThumbTarget`, `DoDayShape.chip`.
- Produces:
  ```kotlin
  @Composable
  fun FindTime(
      offers: List<Offer>,
      goalOf: (String) -> Goal?,
      doneOf: (String) -> Int,
      onAccept: (Offer, LocalDateTime) -> Unit,
      modifier: Modifier = Modifier,
      contentPadding: PaddingValues = PaddingValues(0.dp),
  )
  ```

Strings to add:
```xml
<string name="week_find_time">Najdi čas tento týden</string>
<string name="week_find_time_hint">čárkovaně v pásech</string>
```

Tags: `find-time` on the section, `find-time-${goalId}` on a row, `find-time-at-${goalId}` on
the first chip, `find-time-else-${goalId}` on the second.

- [ ] **Step 1: Write the failing device tests** in `FindTimeTest.kt`:
  - `aGoalBehindGetsARowWithItsFirstTime`
  - `aSecondTimeDrawsASecondChip`
  - `noSecondTimeDrawsNoSecondChip`
  - `nothingBehindDrawsNoHeading` — `find-time` does not exist.
  - `tappingATimeOffersIt` — the tapped `LocalDateTime` reaches `onAccept`.
  - `tappingTheSecondTimeOffersThatOne`

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest --tests "*FindTimeTest*"`
Expected: FAIL — unresolved reference `FindTime`.

- [ ] **Step 3: Implement `FindTime.kt`** — a `LazyColumn`, the heading and hint in one `Row`,
  then a row per offer: `GoalRing`, title and count in a weighted `Column`, the chips in a
  `Row`. Empty `offers` draws nothing at all. Rows separated by a `HorizontalDivider` in
  `colors.lines`. The count line reuses `R.string.inbox_goal_count_*` through `czechCount`.

- [ ] **Step 4: Run them and watch them pass**

Run: `gradlew.bat connectedDebugAndroidTest --tests "*FindTimeTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/week/FindTime.kt app/src/main/res/values/strings.xml app/src/androidTest/java/cz/olda/doday/ui/week/FindTimeTest.kt
git commit -m "feat: Týden says where this week's goals could go"
```

---

### Task 4: The dashed marks

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/week/WeekBands.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/week/DayBand.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/week/WeekBandsTest.kt` (add)

**Interfaces:**
- Produces:
  ```kotlin
  data class BandGhost(val goalId: String, val start: Float, val end: Float)

  fun bandGhosts(
      day: LocalDate,
      ghosts: List<Ghost>,
      window: FreeWindow = FreeWindow.Default,
  ): List<BandGhost>
  ```
  and a `ghosts: List<BandGhost> = emptyList()` parameter on `DayBand`.

- [ ] **Step 1: Write the failing tests** in `WeekBandsTest.kt`:
  - `aGhostOnThisDayIsPlacedByItsTime` — a ghost at 17:00 for 60 minutes in a 6–22 window
    starts at 11/16 and ends at 12/16.
  - `aGhostOnAnotherDayIsNotOnThisBand`
  - `aGhostIsClippedToTheWindow` — one running past the window's end stops at 1f.

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat testDebugUnitTest --tests "*WeekBandsTest*"`
Expected: FAIL — unresolved reference `bandGhosts`.

- [ ] **Step 3: Implement `BandGhost`/`bandGhosts`** beside `bandBlocks`, sharing its private
  `fraction`, and draw them in `DayBand`'s `Layout` as a dashed-bordered capsule in
  `colors.accent`, tagged `band-ghost-$goalId`, measured over the band's whole height so a mark
  is readable beside a two-lane day.

- [ ] **Step 4: Run them and watch them pass**

Run: `gradlew.bat testDebugUnitTest --tests "*WeekBandsTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/week/WeekBands.kt app/src/main/java/cz/olda/doday/ui/week/DayBand.kt app/src/test/java/cz/olda/doday/ui/week/WeekBandsTest.kt
git commit -m "feat: a suggestion shows dashed on the week's band"
```

---

### Task 5: Wiring it to the screen

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/week/WeekScreen.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/week/WeekScreenTest.kt` (add)

**Interfaces:**
- `WeekScreen` gains `offers: List<Offer> = emptyList()`, `ghosts: List<Ghost> = emptyList()`,
  `goalOf`, `doneOf` and `onAccept`, all defaulted so every existing test still compiles.
- `DoDayApp` passes `offersFor(...)` filtered by `dismissed` (the same filter `ghosts` already
  gets), `ghosts`, `goalCounts` and `acceptGhost`.

- [ ] **Step 1: Write the failing device tests** in `WeekScreenTest.kt`:
  - `theSectionSitsUnderTheBandsAndAboveTheBar` — `find-time`'s bottom is above the content
    padding's bottom, compared by bounds, not by `assertIsDisplayed`.
  - `aSuggestionIsDashedOnItsOwnDaysBand` — `band-ghost-<goalId>` exists on the right band.
  - `swipingToAnotherWeekKeepsTheSection` — after a swipe left, `find-time` is still there and
    `band-ghost-<goalId>` is gone.

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest --tests "*WeekScreenTest*"`
Expected: FAIL — no `find-time` node.

- [ ] **Step 3: Restructure `WeekScreen`** — the pager wraps its content's height, the section
  takes the rest with `weight(1f)` and carries `contentPadding`, which moves off `WeekPage`.
  Thread `ghosts` into `WeekPage` and each `DayBand`.

- [ ] **Step 4: Run them and watch them pass**

Run: `gradlew.bat connectedDebugAndroidTest --tests "*WeekScreenTest*"`
Expected: PASS

- [ ] **Step 5: Run everything**

Run: `gradlew.bat testDebugUnitTest` then `gradlew.bat connectedDebugAndroidTest`
Expected: PASS, no failures.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "feat: Týden fills its bottom half with where goals could go"
```

---

### Task 6: Write it down

**Files:**
- Modify: `docs/design.md`

- [ ] **Step 1: Mark the Týden row built** in the Screens table, and close the audit's last
  paragraph with what was built and the two calls made along the way (the second chip, and the
  dashed marks arriving with it).

- [ ] **Step 2: Commit**

```bash
git add docs/design.md
git commit -m "docs: Týden has its suggestions"
```
