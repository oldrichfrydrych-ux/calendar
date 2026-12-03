# Widgets, part two: the data layer and the three static widgets — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the widgets one place to read the day from, and ship **Další**, **Dnes** and **Cíle** — the three that draw numbers and never scroll — each staying current when the calendar, the clock or Nastavení changes.

**Architecture:** One suspending loader does all the Android I/O; one pure content builder per widget turns its result plus `now` into plain data; the provider only paints that data into `RemoteViews`. The pure half is unit-tested hard, because that is where every number the home screen shows is decided, and it is the half that cannot be tested on a phone that will not stay awake.

**Tech Stack:** Kotlin, `RemoteViews`, `AppWidgetProvider`, `JobScheduler` content triggers, inexact `AlarmManager`, vector drawables, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-03-widgets-design.md`

**Part one gave us** (all on `main`, 1ccccc1): `ghostsFor(goals, counted, instances, choices, now, window): List<Ghost>`; `WidgetPalette.of(dark)` with every role and `calendar(name): WidgetCalendarColours`; `fallbackDark(mode, systemDark)`; `systemDarkOf(context)`; `oldasDarkSetting(context)` (suspending); `WIDGET_PROVIDERS` + `refreshWidgets(context)`; `EXTRA_OPEN_EDITOR` / `EXTRA_OPEN_TAB` with `opensEditor()` / `opensTab()`; `widgetRequestCode(kind, appWidgetId)` and `WidgetKind`; and Přidat as the pattern for a provider, its layout and its tests.

**Why Agenda is not here.** Everything in this plan is a static `RemoteViews` tree: text, images and tap targets. Agenda is a scrolling `ListView` fed by `RemoteCollectionItems`, with a `PendingIntent` template per row — a different mechanism, the one the spec writes most about, and the one most likely to go wrong on API 29. It gets a plan of its own once this one lands and the loader it consumes is real.

## Global Constraints

- One `app` module. **No new library** — collections, when part three needs them, use `androidx.core.widget.RemoteViewsCompat`, already on the classpath. **No new permission**; `JobScheduler` content triggers and inexact alarms need none.
- **Minimum SDK 29.** An API above 29 only with a working fallback.
- Identifiers in English; every user-facing string in `app/src/main/res/values/strings.xml`, in Czech.
- **No `android.*` import and no `Context` in a content builder.** That is what makes them unit-testable, and it is the rule `CLAUDE.md` already sets for the core.
- **Light or dark comes from Olda's own setting**, through `oldasDarkSetting`. Never `values-night`.
- **No motion.** Widgets do not animate.
- **The month widget and Přidat keep working exactly as they do.** Měsíc keeps its own loader; sharing `cookie()` is the only thing this plan takes from it.
- **Every widget is a card**: the `card` colour, 22 dp corners, flat with no shadow, like Měsíc and Přidat. And every one gets its Czech picker name, a one-line Czech description, `previewLayout` on API 31+, and `previewImage="@mipmap/ic_launcher"` for 29 and 30 — the same decision Přidat made and for the same reason.
- **Without calendar access every one of the three says "Povol Do-day přístup ke kalendáři"** and a tap opens the app, where the permission screen lives. Přidat is the only widget exempt, because it reads nothing.
- **A widget must never throw.** A provider that crashes is a widget that vanishes off the wallpaper. Unknown values fall back; `onUpdate` catches.
- **Text is clipped by the launcher's cell, not by what the layout measures.** Part one's gate proved it: every string on a widget needs `maxLines` and `ellipsize`, and no layout may depend on a long string fitting.
- Windows: `gradlew.bat`. Unit tests `testDebugUnitTest`; device tests `connectedDebugAndroidTest`.
- Test first. Commit at the end of each task, then push. End each task with a plain-language note to Olda: which widget to place, what it should say **at this moment**, and what a tap should open.
- **Device-test lore:** failures that are all `No compose hierarchies found` are the phone. Re-run the failing classes in small batches, never two device commands at once, and report honestly: every test passed, but not in one run.

## Review Focus

1. **An event that has already started, and one that has just ended.** "The next timed event that has not ended" is the whole of Další and half of Dnes; the boundary is `end > now`, not `start > now`. Test in Task 2.
2. **Olda's own free window, which is not 6–22.** Dnes's day bar is drawn across the window from Settings, so every fraction must come from it; a hard-coded 6–22 would be right on a default phone and wrong on his. Test in Task 3.
3. **All-day events.** They count in Dnes's subtitle and appear in neither the bar nor the capsules, and in Další they are not "the next event" at all. Test in Tasks 2 and 3.
4. **A day with nothing left on it.** Dnes falls through to tomorrow's first event, then to "Zbytek dne je volný"; Další to "Nic naplánováno" when the next seven days are empty. Both are the common evening state, not an edge case. Test in Tasks 2 and 3.
5. **Every goal already met, or a goal whose title matches no event.** Cíle then has no rows and must say "Žádné pravidelné cíle" rather than drawing an empty card. Test in Task 4.

---

### Task 1: One place to read the day from

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/WidgetData.kt`, `app/src/main/java/cz/olda/doday/widget/WidgetIcons.kt`, `app/src/main/res/drawable/widget_icon_<name>.xml` × 13
- Modify: `app/src/main/java/cz/olda/doday/widget/MonthWidgetProvider.kt` (make `cookie()` internal and shared)
- Test: `app/src/androidTest/java/cz/olda/doday/widget/WidgetDataTest.kt`, `app/src/androidTest/java/cz/olda/doday/widget/WidgetIconsTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  internal class WidgetData(
      val events: List<EventInstance>,
      val choices: CalendarChoices,
      val goals: List<Goal>,
      val window: FreeWindow,
      val dark: Boolean,
  )
  /** Null when calendar access is missing: the caller then draws the "allow access" card. */
  internal suspend fun loadWidgetData(context: Context, from: LocalDate, to: LocalDate): WidgetData?

  @DrawableRes internal fun widgetIcon(icon: EventIcon): Int
  internal fun cookie(cx: Float, cy: Float, r: Float, n: Int): Path   // lifted from MonthWidgetProvider
  ```
- It resolves calendars and colours exactly as `MonthWidgetProvider.load` does: `store.calendarsWithChoices(settings.calendarChoices, settings.calendarsConfigured)` for the pair, then `store.colorFor(instance, choices)` per event. `dark` comes from `oldasDarkSetting(context)`. Goals come from `InboxSource.goals` — the local stand-in today, the task app after Phase 6.

- [ ] **Step 1: Write the failing tests**

```kotlin
// WidgetDataTest, on a phone where the TEST package has no calendar access:
@Test fun withoutCalendarAccessThereIsNoData()          // loadWidgetData returns null
@Test fun itNeverThrowsWhateverTheSpanIs()              // to before from, and a 400-day span

// WidgetIconsTest:
@Test fun everyEventIconHasADrawableTheSystemCanLoad()  // for (EventIcon.entries) getDrawable != null
```

`loadWidgetData`'s happy path cannot be tested on this phone — the instrumentation package is its
own app and holds no calendar permission, which is the same wall `ReminderDeepLinkTest` hit. The
numbers are tested in Tasks 2–4 against the pure builders, which is where they are decided; the
loader stays thin enough that reading it is enough.

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cz.olda.doday.widget.WidgetDataTest,cz.olda.doday.widget.WidgetIconsTest`
Expected: FAIL to compile — no `loadWidgetData`, no `widgetIcon`.

- [ ] **Step 3: Write the loader**

One `suspend fun`, no caching, every Android call inside it. `withTimeoutOrNull` belongs to the
caller, as `AddWidgetProvider` already does it.

- [ ] **Step 4: Author the thirteen icons**

The same thirteen Material Rounded glyphs `EventIcon` names, as 24 dp vectors with
`android:fillColor="#FFFFFF"` so a provider can tint them. Take each path from
`material-icons-extended`'s own Kotlin source in the Gradle cache, where the path data is literal
numbers, rather than redrawing by eye. **If a path cannot be lifted cleanly, leave that icon out
and map it to the plain dot the spec already specifies for an event with no icon** — a wrong glyph
is worse than the dot. Name any you dropped in the commit message.

- [ ] **Step 5: Share `cookie()`**

Move it out of `MonthWidgetProvider`'s companion into `WidgetData.kt` (or a `WidgetShapes.kt`) as
`internal`, and have the month widget call it there. Nothing about the month widget's drawing may
change; its own tests are the check.

- [ ] **Step 6: Run both suites**

Run the two device classes, then `./gradlew.bat testDebugUnitTest`.
Expected: PASS, and `WidgetPaletteTest` and `WidgetFontTest` still green — they are the month
widget's seam and this task touched its file.

- [ ] **Step 7: Commit**

```bash
git add app/src/main app/src/androidTest
git commit -m "feat: one loader, thirteen icons and a shared cookie for the widgets"
```

---

### Task 2: Další

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/NextContent.kt`, `app/src/main/java/cz/olda/doday/widget/NextWidgetProvider.kt`, `app/src/main/res/layout/widget_next_2x2.xml`, `widget_next_2x1.xml`, `widget_next_4x1.xml`, `app/src/main/res/xml/next_widget_info.xml`
- Modify: `AndroidManifest.xml`, `strings.xml`, `WidgetRefresh.kt` (add to `WIDGET_PROVIDERS`)
- Test: `app/src/test/java/cz/olda/doday/widget/NextContentTest.kt`, `app/src/androidTest/java/cz/olda/doday/widget/NextWidgetTest.kt`

**Interfaces:**
- Consumes: Task 1's `WidgetData`, `widgetIcon`; part one's palette, request codes and `EXTRA_OPEN_TAB`.
- Produces, pure, no `android.*`:
  ```kotlin
  internal class NextContent(
      val title: String?,          // null when there is nothing ahead
      val startLabel: String?,     // "10:00", null when there is nothing ahead
      val soonLabel: String?,      // "za 25 min" / "teď" / null past the hour
      val detailLabel: String?,    // "do 11:30 · Zasedačka 3"
      val afterLabel: String?,     // "Potom 13:30 · Porada útvaru"
      val emptyLabel: String?,     // a marker the provider turns into "Nic naplánováno"
      val calendar: String?,       // CalendarColor.name, for the capsule's colours
      val icon: EventIcon?,
      val eventId: Long?,          // for the tap
      val beginMillis: Long?,
  )
  internal fun nextContent(data: WidgetData, now: LocalDateTime): NextContent
  ```

- [ ] **Step 1: Write the failing unit tests**

The spec's own boundaries, each as its own test:

```kotlin
@Test fun theNextEventIsTheOneThatHasNotEndedYet()     // one ended 5 min ago, one running, one later -> the running one
@Test fun anAllDayEventIsNotTheNextEvent()
@Test fun soonIsShownInsideTheHour()                   // 59 min -> "za 59 min"
@Test fun soonIsNotShownOutsideIt()                    // 60 min -> null, the plain time instead
@Test fun oneMinuteIsStillSoon()                       // 1 -> "za 1 min"
@Test fun anEventUnderWayReadsTeď()                    // 0 and -5 min -> "teď"
@Test fun czechPluralsFollowTheCount()                 // 1/2/5 min, through czechCount
@Test@Test fun withNothingInSevenDaysThereIsAnEmptyMarker()  // title and startLabel null, emptyLabel set
@Test fun anEventOnTheEighthDayIsStillNothing()         // the seven-day horizon is a horizon
@Test fun theEventAfterItIsNamed()                     // afterLabel
@Test fun withOnlyOneEventThereIsNoPotom()
```

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew.bat testDebugUnitTest --tests "cz.olda.doday.widget.NextContentTest"`
Expected: FAIL to compile — no `nextContent`.

- [ ] **Step 3: Write `nextContent`**

Pure. The Czech wording comes from string resources at paint time, not from here: this returns the
numbers and the names, and the provider puts them into `getString`. Where a label is a whole
sentence the spec fixes ("Nic naplánováno"), return a marker the provider maps, not the Czech.

- [ ] **Step 4: Three layouts and the provider**

One layout per size, chosen by `AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH` / `MIN_HEIGHT` from
`onAppWidgetOptionsChanged` and `onUpdate`. API 31's size-mapped `RemoteViews` may be used **only**
with this working on 29 as the fallback. The 2×1 and 4×1 are the whole card in the calendar's
capsule colour; the 2×2 is a card with a capsule inside it. Every string gets `maxLines` and
`ellipsize`.

- [ ] **Step 5: Write the failing device tests, then make them pass**

```kotlin
@Test fun theTwoByTwoShowsTheTimeTheTitleAndWhatIsAfter()
@Test fun theOneRowSizesShowTheWholeCardInTheCalendarsColour()
@Test fun withoutCalendarAccessItAsksForIt()           // the "Povol Do-day…" card
@Test fun itOpensTheEventsDetail()                     // the intent carries EXTRA_EVENT_ID
@Test fun withNothingAheadItOpensAgenda()               // EXTRA_OPEN_TAB = AGENDA
```

Each inflates the provider's `RemoteViews` into a `FrameLayout`, as `AddWidgetTest` does.

- [ ] **Step 6: Add it to `WIDGET_PROVIDERS` and run everything**

`WidgetRefreshTargetsTest` fails until it is on the list — that is the test doing its job.
Then both suites.

- [ ] **Step 7: Commit**

```bash
git add app/src/main app/src/test app/src/androidTest
git commit -m "feat: Další, the next event in three sizes"
```

---

### Task 3: Dnes

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/TodayContent.kt`, `TodayWidgetProvider.kt`, `app/src/main/res/layout/widget_today.xml`, `app/src/main/res/xml/today_widget_info.xml`
- Modify: `AndroidManifest.xml`, `strings.xml`, `WidgetRefresh.kt`
- Test: `app/src/test/java/cz/olda/doday/widget/TodayContentTest.kt`, `app/src/androidTest/java/cz/olda/doday/widget/TodayWidgetTest.kt`

**Interfaces:**
- Consumes: Task 1's loader and icons, Task 2's `nextContent` for nothing — Dnes builds its own two capsules.
- Produces, pure:
  ```kotlin
  internal class BarSegment(val fromFraction: Float, val toFraction: Float, val calendar: String)
  internal class TodayCapsule(
      val title: String,
      val timeLabel: String,       // "10:00 · za 25 min" inside the hour, else "13:30 – 14:15"
      val calendar: String,        // CalendarColor.name
      val icon: EventIcon?,        // null draws the plain dot
      val tomorrow: Boolean,       // prefixed "zítra" when it is tomorrow's first
      val eventId: Long,
      val beginMillis: Long,
  )
  internal class TodayContent(
      val dayNumber: Int,
      val weekday: String,            // a marker the provider turns into Czech
      val monthAndCount: Pair<String, Int>,
      val freeHours: Int,
      val goneFraction: Float,        // the part of the window already past
      val nowFraction: Float?,        // null when now is outside the window
      val segments: List<BarSegment>,
      val hourLabels: List<Int>,      // the window's start, its end, and two points between
      val capsules: List<TodayCapsule>,   // 0, 1 or 2
      val emptyLabel: String?,        // a marker: "zbytek dne volný"
  )
  internal fun todayContent(data: WidgetData, now: LocalDateTime): TodayContent
  ```

- [ ] **Step 1: Write the failing unit tests**

```kotlin
@Test fun theBarIsDrawnAcrossHisOwnWindow()        // Review Focus 2: window 5–23, an 8:00 event is at (8-5)/18
@Test fun aDefaultWindowGivesTheDefaultFractions()
@Test fun anEventOutsideTheWindowIsNotASegment()
@Test fun theGonePartGrowsWithTheClock()
@Test fun nowOutsideTheWindowHasNoTick()           // 23:30 with a 6–22 window
@Test fun allDayEventsCountInTheSubtitleButNotTheBar()   // Review Focus 3
@Test fun freeHoursMatchAgendasOwnRounding()       // against freeMinutesOn with the same arguments
@Test fun theTwoCapsulesAreTheNextTwoThatHaveNotEnded()
@Test fun withOneLeftTheOtherHalfIsTomorrowsFirst()      // Review Focus 4
@Test fun withNothingTomorrowEitherItSaysTheRestOfTheDayIsFree()
@Test fun fourHourLabelsAcrossAnyWindow()
```

- [ ] **Step 2: Run them and watch them fail**
- [ ] **Step 3: Write `todayContent`**

The free-hours figure must agree with Agenda's summary to the hour; take it from
`freeMinutesOn(today, events, choices, now, window)` and round it the way Agenda rounds it. Read
Agenda's summary rather than inventing a rounding.

- [ ] **Step 4: Draw the cookie and the bar**

Both at the view's real pixel size, into `ImageView`s, with `cookie()` from Task 1. Each gets a
content description: "Čtvrtek 3. prosince" for the cookie, the window and the free hours for the
bar.

- [ ] **Step 5: Device tests, then make them pass**

```kotlin
@Test fun itNamesTheDayAndCountsTheEvents()
@Test fun theFreePillSaysHowManyHours()
@Test fun aCapsuleOpensItsEvent()
@Test fun anywhereElseOpensAgenda()
@Test fun withoutCalendarAccessItAsksForIt()
@Test fun theDrawnPartsAreDescribedForTalkBack()
```

- [ ] **Step 6: `WIDGET_PROVIDERS`, both suites**
- [ ] **Step 7: Commit**

```bash
git commit -m "feat: Dnes, the day at a glance"
```

---

### Task 4: Cíle

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/GoalsContent.kt`, `GoalsWidgetProvider.kt`, `app/src/main/res/layout/widget_goals.xml`, `widget_goals_row.xml`, `app/src/main/res/xml/goals_widget_info.xml`
- Modify: `AndroidManifest.xml`, `strings.xml`, `WidgetRefresh.kt`
- Test: `app/src/test/java/cz/olda/doday/widget/GoalsContentTest.kt`, `app/src/androidTest/java/cz/olda/doday/widget/GoalsWidgetTest.kt`

**Interfaces:**
- Produces, pure:
  ```kotlin
  internal class GoalRowContent(val title: String, val done: Int, val target: Int, val period: GoalPeriod)
  internal class GoalsContent(
      val header: String,        // a marker: the ISO week, or the month when every row is monthly
      val rows: List<GoalRowContent>,
      val emptyLabel: String?,   // a marker: "žádné pravidelné cíle"
  )
  internal fun goalsContent(data: WidgetData, today: LocalDate, rows: Int): GoalsContent
  ```
- Progress comes from `counted(goal, data.events, periodOf(goal, today))` — the Inbox's own
  functions, so the widget and the Inbox cannot disagree. Order is the one `slots` uses: most
  behind first, then longest.

- [ ] **Step 1: Write the failing unit tests**

```kotlin
@Test fun progressIsTheInboxsOwnCount()             // against counted(...) with the same arguments
@Test fun theMostBehindGoalComesFirst()
@Test fun aMetGoalIsStillShownWithItsFullRing()     // the Inbox shows it; this is not `slots`
@Test fun everyGoalMetIsStillAList()                 // Review Focus 5: rows, not the empty label
@Test fun noGoalsAtAllSaysSo()                       // Review Focus 5
@Test fun aGoalWhoseTitleMatchesNothingReadsZero()
@Test fun theHeaderIsTheWeekUnlessEveryRowIsMonthly()
@Test fun onlyAsManyRowsAsFit()                      // rows = 3 -> 3 of 5
```

- [ ] **Step 2: Run them and watch them fail**
- [ ] **Step 3: Write `goalsContent`**
- [ ] **Step 4: The rings and the layout**

A ring per row, drawn at the view's pixel size: `accent` on a `lines` track, as `GoalRow` draws it
in the Inbox. **Not** the mockup's calendar colours — a goal has no calendar, and the widget does
not disagree with the Inbox. The wording "1 ze 2 týdně" comes from the Inbox's own
`inbox_goal_count_*` strings. Rows are a fixed set of `include`d row layouts shown or hidden by
count, because this widget does not scroll.

- [ ] **Step 5: Device tests, then make them pass**

```kotlin
@Test fun itListsTheGoalsWithTheirProgress()
@Test fun itSaysSoWhenThereAreNoGoals()
@Test fun aRingIsDescribedForTalkBack()        // "Běh: 1 ze 2"
@Test fun itOpensTheInboxTab()                 // EXTRA_OPEN_TAB = INBOX
@Test fun withoutCalendarAccessItAsksForIt()
```

- [ ] **Step 6: `WIDGET_PROVIDERS`, both suites**
- [ ] **Step 7: Commit**

```bash
git commit -m "feat: Cíle, how the week is going"
```

---

### Task 5: Staying current

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/WidgetWatch.kt` (the job and the alarm), `app/src/main/java/cz/olda/doday/widget/CalendarWatchJob.kt`
- Modify: `AndroidManifest.xml` (the `JobService`), `WidgetRefresh.kt`, the three providers (`onEnabled`/`onDisabled`), `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (poke on a goal change)
- Test: `app/src/test/java/cz/olda/doday/widget/NextWakeTest.kt`, `app/src/androidTest/java/cz/olda/doday/widget/WidgetWatchTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  /** When any widget's text next changes: pure, so the rule is testable without a clock. */
  internal fun nextWake(now: LocalDateTime, events: List<EventInstance>): LocalDateTime
  internal fun scheduleCalendarWatch(context: Context)   // JobScheduler content trigger, re-arms itself
  internal fun cancelCalendarWatch(context: Context)
  ```

- [ ] **Step 1: Write the failing unit tests for `nextWake`**

```kotlin
@Test fun insideTheHourBeforeAnEventItIsEveryFiveMinutes()
@Test fun otherwiseItIsEveryQuarterHour()
@Test fun anEventsStartAndEndAreBothWakes()
@Test fun withNoEventsItIsStillTheNextQuarterHour()     // the free-hours figure moves anyway
@Test fun itNeverReturnsATimeInThePast()
```

- [ ] **Step 2: Run them and watch them fail**
- [ ] **Step 3: Write `nextWake`, then the job and the alarm**

The job: a content trigger on `CalendarContract.CONTENT_URI` with descendants, which calls
`refreshWidgets` and re-arms. Scheduled from the first widget's `onEnabled`, cancelled from the
last one's `onDisabled`. The alarm: `AlarmManager.setWindow`, never exact — the app holds
`USE_EXACT_ALARM` for reminders and this is not one. Also refresh on `DATE_CHANGED`, `TIME_SET`
and `TIMEZONE_CHANGED`, as the month widget already does: add those actions to the three new
providers' intent filters.

- [ ] **Step 4: Extend `widgetNeedsRefresh` and poke on goals**

The new widgets read the free window, which `widgetNeedsRefresh` currently ignores because a
month grid cannot show it. Add it, with a test. A goal added, edited or deleted in the app pokes
the widgets too — `InboxSource`'s writers are where that belongs, not the screens.

- [ ] **Step 5: `updatePeriodMillis` as the floor**

30 minutes on all three, the system minimum, in case everything above is dropped. Přidat keeps 0:
it has nothing that goes stale.

- [ ] **Step 6: Both suites, then the real check on the phone**

Add an event in Google Calendar on the laptop and watch Dnes, Další and Cíle catch up without
touching the phone. Switch dark mode in Nastavení and watch all four turn at once. Say how long
each took.

- [ ] **Step 7: Commit**

```bash
git commit -m "feat: the widgets keep up with the day"
```

---

### Task 6: The documents

**Files:**
- Modify: `docs/design.md`, `docs/superpowers/specs/2026-12-03-widgets-design.md`

- [ ] **Step 1: Write the three widgets into `docs/design.md`**

The file map, their sizes, what each shows and what a tap opens. The roadmap row and the open
question say which four are built and that Agenda is part three.

- [ ] **Step 2: Mark the spec's task order**

Its tasks 1–8 and 10 are done; note that 9 (Agenda) is part three's.

- [ ] **Step 3: Check every figure against the code**

Each size, string and colour against the resource files. Read both; do not copy from this plan.

- [ ] **Step 4: Commit and push**

```bash
git commit -m "docs: three more widgets on the home screen"
git push
```

---

## After the last task

- A full `connectedDebugAndroidTest`, with the re-run rule above.
- `./gradlew.bat installRelease`, and judge the widgets in a release build, never in debug.
- **Part three is Agenda**, written from here: the scrolling list, `RemoteCollectionItems`, a
  `PendingIntent` template per row, the suggestion rows from `ghostsFor`, and the day headers.
- **Review Focus 1 from part one is still open and inherited here:** a widget placed before the
  app has ever run, with nothing in DataStore. Part one had no code that could break on it;
  Task 1's loader does, and `WidgetDataTest` is where it belongs.
