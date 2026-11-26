# Phase 2 — Week + Month Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Kalendář gains Týden and Měsíc beside Den, with a switch and a zoom between them, and both new screens answer one question — when is Olda free.

**Architecture:** All the arithmetic — what counts as routine, how many minutes of a day are unbooked, which days of a month are free — goes in one pure file with no `android.*` and no `Context`, beside `DayLayout`. The three levels are states of the existing `Destination.CALENDAR`, not new navigation destinations, so Phase 1's back behaviour is untouched. Week and Month read events through the existing `CalendarStore`.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, `material-icons-extended` (already a dependency), DataStore. No new libraries.

**Spec:** `docs/superpowers/specs/2026-11-26-phase-2-week-month-design.md`

## Global Constraints

- The day window is **06:00–22:00**, sixteen hours. Olda overruled the mockup's 8–20 axis; the Týden axis is drawn 6–22.
- Both counts **look forward from now**: elapsed time is not free time.
- An event is **routine** when it repeats (`EventInstance.recurring`) **or** sits on a calendar ticked as routine.
- A **dot in the Month grid is drawn only for a non-routine event.** A free day is a cell with no dots.
- **All-day events never consume hours.** In a Week band they are a mark at the left end; in a Month cell a mark, not a dot.
- Icons appear in **Agenda, Den and Měsíc's day-list only** — never inside a Week block or a Month cell.
- User-facing text lives only in `app/src/main/res/values/strings.xml`, in Czech. Code identifiers in English.
- All motion uses `Motion.quick()`, `Motion.move()`, `Motion.playful()`. No durations anywhere else. Every spring on an `IntOffset` or `IntSize` passes its `VisibilityThreshold`.
- The app must work with Android's "Remove animations" on.
- Commands (Windows): `gradlew.bat testDebugUnitTest`, `gradlew.bat connectedDebugAndroidTest`, `gradlew.bat installRelease`.

## Review Focus

1. **A day whose only events are all-day.** A birthday is not a commitment: the day is free and has sixteen free hours. Pinned in Task 2.
2. **Today, part-way through.** Free minutes count from `now`, not from 06:00; a day already past reads zero, never a negative number. Pinned in Task 2.
3. **An event crossing a window edge.** 23:00–01:00 and 05:00–07:00 must clip to the window rather than produce fractions outside 0..1. Pinned in Tasks 2 and 6.
4. **A month grid spanning three months.** The 42 cells show neighbouring days, but the header's free-day count covers only the month itself. Pinned in Task 8.
5. **Settings written by Phase 1.** Olda's phone holds `id:COLOUR` strings today; they must still parse once the routine flag exists, and must not silently become routine. Pinned in Task 1.

---

### Task 1: The routine tick

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/data/CalendarChoices.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/settings/CalendarRow.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/settings/SettingsSheet.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/data/CalendarChoicesTest.kt` (extend)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/settings/SettingsSheetTest.kt` (extend)

**Interfaces:**
- Produces: `CalendarChoice(calendarId: Long, color: CalendarColor, routine: Boolean = false)`; `CalendarChoices.isRoutineCalendar(calendarId: Long): Boolean`; `CalendarChoices.settingRoutine(calendarId: Long, routine: Boolean): CalendarChoices`.
- Consumes: `serializeChoices` / `parseChoices` as they stand.

- [ ] **Step 1: Write the failing unit tests.** In `CalendarChoicesTest`:
  - `aRoutineTickSurvivesStorage` — a choices value with one routine and one ordinary calendar round-trips through `serializeChoices` then `parseChoices` unchanged.
  - `settingsWrittenBeforeTheTickExistedStillRead` — `parseChoices("15:PERSONAL;6:WORK")` yields both calendars with `routine == false`. This is the exact shape on Olda's phone.
  - `anUntickedCalendarIsNotRoutine` — `isRoutineCalendar` is false for an id that is not shown at all.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL, unresolved `routine`.
- [ ] **Step 3: Implement.** Add `routine` to `CalendarChoice`. Serialise as a third colon-separated field written only when true (`15:PERSONAL:R`), so strings written by Phase 1 parse unchanged and default to false.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Write the failing device test.** In `SettingsSheetTest`: `tickingRoutineIsRemembered` — tap `calendar-routine-<id>`, assert `settings.current.calendarChoices.isRoutineCalendar(id)`.
- [ ] **Step 6: Implement the row control.** A small toggle in `CalendarRow` beside the colour swatch, tagged `calendar-routine-<id>`, shown only for a calendar that is ticked on. Strings: `settings_routine` "Rutina", `settings_routine_hint` "Dny, kde je jen rutina, se počítají jako volné".
- [ ] **Step 7:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 8: Commit** "feat: mark a calendar as routine".

---

### Task 2: The free-time arithmetic, and collapsing doubled birthdays

Two deliverables, both pure list arithmetic that every screen in this phase consumes, with a commit each.

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/free/FreeTime.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/free/Collapse.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/calendar/CalendarStore.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/free/FreeTimeTest.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/free/CollapseTest.kt`

**Interfaces:**
- Consumes: Task 1's `CalendarChoices.isRoutineCalendar`; `EventInstance`.
- Produces:
  - `val DAY_START: LocalTime` = 06:00, `val DAY_END: LocalTime` = 22:00, `const val WINDOW_MINUTES = 960`
  - `fun isRoutine(instance: EventInstance, choices: CalendarChoices): Boolean`
  - `fun freeMinutesOn(day: LocalDate, instances: List<EventInstance>, now: LocalDateTime): Int`
  - `fun isFreeDay(day: LocalDate, instances: List<EventInstance>, choices: CalendarChoices, now: LocalDateTime): Boolean`
  - `fun freeMinutesOver(days: List<LocalDate>, instances: List<EventInstance>, now: LocalDateTime): Int`
  - `fun freeDaysOver(days: List<LocalDate>, instances: List<EventInstance>, choices: CalendarChoices, now: LocalDateTime): Int`

Pure Kotlin: no `android.*`, no `Context`. `now` is passed in, never read from the clock.

- [ ] **Step 1: Write the failing tests.** In `FreeTimeTest`, with `now` fixed at 2026-12-01T09:00 and the window 06:00–22:00:
  - `anEmptyDayIsSixteenFreeHours` — a future day with no events → 960.
  - `eventsAreSubtracted` — one 16:00–18:00 event on a future day → 840.
  - `onlyTheWindowCounts` — an event 05:00–07:00 subtracts 60, not 120; an event 23:00–01:00 subtracts nothing.
  - `overlappingEventsAreNotSubtractedTwice` — 16:15–18:00 and 16:30–18:30 together subtract 135.
  - `allDayEventsTakeNoTime` — a day with only an all-day event → 960.
  - `todayCountsOnlyFromNow` — today with no events, now 09:00 → 780.
  - `aDayThatIsOverIsZero` — yesterday → 0, never negative.
  - `anEventAlreadyPastDoesNotSubtractTwice` — today, event 07:00–08:00, now 09:00 → 780.
  - `aDayOfRoutineIsFree` / `oneNonRoutineEventIsNotFree` — `isFreeDay` against a choices value with one routine calendar.
  - `aRepeatingEventIsRoutineWhereverItLives` — `recurring = true` on a non-routine calendar is still routine.
  - `aDayOfBirthdaysIsFree` — all-day events only → `isFreeDay` true.
  - `freeDaysOverCountsOnlyTheDaysGiven` and `freeMinutesOverSumsTheDays`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** Clip each timed event to `[max(DAY_START, now-on-that-day), DAY_END]`, merge overlapping intervals, subtract from the usable window. A day before `now`'s date has no usable window.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: free-time arithmetic".
- [ ] **Step 6: Write the failing tests for the collapse.** In `CollapseTest`, producing `fun collapsed(instances: List<EventInstance>): List<EventInstance>`:
  - `theSameBirthdayOnTwoCalendarsBecomesOne` — two all-day instances, same title, same day, calendars 6 and 15 → one, keeping the first in the list.
  - `twoDifferentBirthdaysOnOneDayBothStay`.
  - `sameTitleOnDifferentDaysBothStay`.
  - `timedEventsAreNeverCollapsed` — two identical titles at the same time on two calendars stay two: an event Olda really has on two calendars is his business, and only all-day duplicates are Google Contacts' doing.
  - `anUntitledAllDayEventIsNotCollapsedWithAnother` — his Viki calendar carries untitled events; blank titles must not all fold into one.
- [ ] **Step 7:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 8: Implement `collapsed`,** and apply it in `CalendarStore.load` so every screen sees the collapsed list.
- [ ] **Step 9:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 10: Commit** "feat: doubled birthdays collapse to one".

---

### Task 3: Event icons

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/icon/EventIcon.kt` (pure)
- Create: `app/src/main/java/cz/olda/doday/ui/icon/EventIcons.kt` (Compose)
- Modify: `app/src/main/java/cz/olda/doday/ui/agenda/EventRow.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/icon/EventIconTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/agenda/AgendaScreenTest.kt` (extend)

**Interfaces:**
- Produces: `enum class EventIcon { SPORT, BIRTHDAY, MUSIC, STUDY, MONEY, WORK, TRAVEL, FOOD, HEALTH, CALL, PHOTO, HOME, MEETING }`; `fun iconFor(title: String): EventIcon?`; `@Composable fun EventIcon.vector(): ImageVector`.

- [ ] **Step 1: Write the failing unit tests.** In `EventIconTest`, using Olda's own titles:
  - `gymIsSport`, `naroZeninyIsBirthday`, `koncertIsMusic`, `matematikaIsStudy`, `ucetnictviIsMoney`, `poradaIsMeeting`, `zavolatIsCall`, `fotkyIsPhoto`.
  - `diacriticsDoNotMatter` — "UCETNICTVI", "účetnictví" and "Účetnictví: Oceňování" all match MONEY.
  - `theRoutinePrefixIsIgnored` — "Ráno · Matematika: Posloupnosti" matches STUDY.
  - `nothingRecognisedIsNull` — "(bez názvu)" and "NW Plan" → null.
  - `theFirstMatchWins` — a title containing two keywords returns the earlier one in the table, deterministically.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** A `listOf(keyword to EventIcon)` table in table order; match on the title lowercased with diacritics stripped. Keep the table one entry per line so it reads as a list.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Write the failing device test.** In `AgendaScreenTest`: `aRecognisedEventShowsItsIcon` — an event titled "Gym" renders a node tagged `icon-SPORT`; `anUnrecognisedEventShowsNoIcon` — "NW Plan" renders no node tagged `icon-`.
- [ ] **Step 6: Implement in `EventRow`.** The icon sits before the title inside the capsule, tinted `color.onCapsule(dark)`, tagged `icon-<name>`, 16 dp. `contentDescription = null` — the title beside it already says what it is.
- [ ] **Step 7:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 8: Commit** "feat: an icon from the event's own words".

---

### Task 4: Holidays

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/holiday/HolidaySource.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/agenda/AgendaScreen.kt` (day header)
- Modify: `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt` (day header)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/holiday/HolidayTest.kt`

**Interfaces:**
- Produces: `interface HolidaySource { suspend fun named(from: LocalDate, toExclusive: LocalDate): Map<LocalDate, String> }`; `class DeviceHolidays(context: Context) : HolidaySource` wrapping the existing `HolidayRepository` with `settings.effectiveCountries`; `@Composable fun rememberHolidays(): HolidaySource`; a `FakeHolidays` in `app/src/sharedTest/java/cz/olda/doday/ui/holiday/FakeHolidays.kt`.
- Consumes: `HolidayRepository.cachedHolidays(country, year)` and `holidays(country, year)`.

- [ ] **Step 1: Write the failing device test.** `HolidayTest`: Agenda rendered with a `FakeHolidays` holding 2026-11-17 → "Den boje za svobodu a demokracii" shows that text in the day header for the 17th and not on the 16th.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** `DeviceHolidays` asks `HolidayRepository` for each year the range touches and keeps only `HolidayKind.PUBLIC`. `AgendaScreen` and `DayScreen` take `holidays: Map<LocalDate, String> = emptyMap()` and draw the name beside the date in the header, in `DoDayType.small` / `colors.textSecondary`.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: holidays in the day headers".

---

### Task 5: The Den / Týden / Měsíc switch

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/calendar/CalendarLevel.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/calendar/LevelSwitch.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/calendar/LevelSwitchTest.kt`

**Interfaces:**
- Produces: `enum class CalendarLevel { DEN, TYDEN, MESIC }`; `@Composable fun LevelSwitch(level: CalendarLevel, onPick: (CalendarLevel) -> Unit, modifier: Modifier)` with test tags `level-DEN`, `level-TYDEN`, `level-MESIC`. `DoDayApp` holds two pieces of state beside `selectedDay`: `var level: CalendarLevel` (saveable, so it survives rotation and tab switches) and `var zoomedFrom: CalendarLevel?`, set when a cell or band opens a day and cleared when back unwinds it.
- Strings: `level_day` "Den", `level_week` "Týden", `level_month` "Měsíc".

- [ ] **Step 1: Write the failing device test.** `LevelSwitchTest`, driving `DoDayApp`:
  - `theSwitchChangesTheLevel` — on the Kalendář tab, tapping `level-MESIC` shows `screen-month`; tapping `level-DEN` shows `screen-CALENDAR`.
  - `theLevelIsRememberedAcrossTabs` — pick Měsíc, go to Agenda, come back: still Měsíc.
  - `backFromADeeperLevelUnwindsInsideTheTab` — from Měsíc, zoom into a day, press back: Měsíc again, and the app has not left for Agenda.
  - `backAtTheTopLevelStillLeavesForAgenda` — on Měsíc with nothing to unwind, back goes to Agenda, as `BackBehaviourTest` already requires.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** `LevelSwitch` is a hand-built row of three capsule segments in `colors.accentSoft`, the chosen one carrying the pill, matching `FloatingBar`'s treatment; the pill slides with `Motion.move()`. In `DoDayApp`, hold `var level by rememberSaveable`, and add a `BackHandler(enabled = level != MESIC && zoomedFrom != null)` that returns to the level zoomed from.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: the Den/Týden/Měsíc switch".

---

### Task 6: Week bands

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/week/WeekBands.kt` (pure)
- Create: `app/src/main/java/cz/olda/doday/ui/week/DayBand.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/week/WeekBandsTest.kt`

**Interfaces:**
- Consumes: Task 2's `DAY_START`, `DAY_END`, `WINDOW_MINUTES`.
- Produces: `data class BandBlock(val instance: EventInstance, val start: Float, val end: Float, val lane: Int, val lanes: Int)` where `start`/`end` are fractions of the window in 0f..1f; `fun bandBlocks(day: LocalDate, instances: List<EventInstance>): List<BandBlock>`; `fun weekOf(date: LocalDate): List<LocalDate>` (Monday-first, seven dates); `fun allDayMarks(day: LocalDate, instances: List<EventInstance>): List<EventInstance>`; `@Composable fun DayBand(day: LocalDate, blocks: List<BandBlock>, marks: List<EventInstance>, colorOf: (EventInstance) -> CalendarColor, onOpenDay: (LocalDate) -> Unit, modifier: Modifier)`.

- [ ] **Step 1: Write the failing tests.** In `WeekBandsTest`:
  - `anEventFillsItsShareOfTheWindow` — 16:00–18:00 → start 0.625, end 0.75.
  - `anEventBeforeTheWindowIsClipped` — 05:00–07:00 → start 0f, end 0.0625.
  - `anEventAfterTheWindowIsDropped` — 23:00–23:30 → no block.
  - `anOvernightEventStopsAtTheWindowEnd` — 21:00–01:00 → end 1f.
  - `overlappingEventsTakeDifferentLanes` — Olda's Tuesday, 16:15–18:00 against 16:30–18:30 → lanes 0 and 1, `lanes == 2`.
  - `consecutiveEventsShareOneLane` — 14:00–15:30 then 15:45–17:15 → both lane 0, `lanes == 1`.
  - `allDayEventsAreMarksNotBlocks` — an all-day event produces no block and one mark.
  - `weekOfStartsOnMonday` — any day of the week returns the same Monday-to-Sunday seven.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `bandBlocks`.** Reuse the cluster-and-lane approach of `layoutDay`, over window fractions instead of minutes.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Implement `DayBand`.** A row: the weekday and date on the left in a fixed column sized with `scaledWidth`, then a track with blocks placed by fraction, lanes stacked within the band's height. All-day marks are a 4 dp dot at the track's left edge. The whole band is clickable and calls `onOpenDay`.
- [ ] **Step 6: Commit** "feat: the week's day bands".

---

### Task 7: The Týden screen

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/week/WeekScreen.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/week/WeekScreenTest.kt`

**Interfaces:**
- Consumes: Tasks 2, 5, 6; `CalendarStore`.
- Produces: `@Composable fun WeekScreen(store: CalendarStore, choices: CalendarChoices?, today: LocalDate, now: LocalDateTime, onOpenDay: (LocalDate) -> Unit, slim: Boolean, contentPadding: PaddingValues, modifier: Modifier)`, carrying `testTag("screen-week")`; bands tagged `band-<ISO>`.
- Strings: `week_number` "Týden %1$d", `week_free_hours` "%1$s h volna".

- [ ] **Step 1: Write the failing device test.** `WeekScreenTest`, with a `FakeEventSource`:
  - `everyDayOfTheWeekHasABand` — seven `band-<ISO>` nodes, Monday to Sunday.
  - `theHeaderCountsTheFreeHours` — a week with one two-hour event on a future day shows the expected figure.
  - `aPastWeekHasNoFreeHours` — last week reads 0.
  - `tappingABandOpensThatDay` — tapping `band-<ISO>` calls `onOpenDay` with that date.
  - `swipingPagesToTheNextWeek` — a swipe left shows the following Monday's band.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** Title "Týden 48" from `WeekFields.ISO.weekOfWeekBasedYear()`, subtitle the date range through `DayFormats` plus the free-hours figure, arrows left and right, a `HorizontalPager` of weeks ±52 keyed like `DayScreen`'s. The hour axis under the bands is labelled 6, 10, 14, 18, 22.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: the Týden screen".

---

### Task 8: The Měsíc grid

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/month/MonthGrid.kt` (pure)
- Create: `app/src/main/java/cz/olda/doday/ui/month/MonthScreen.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/month/MonthCell.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/ui/month/MonthGridTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/month/MonthScreenTest.kt`

**Interfaces:**
- Consumes: Tasks 2, 4, 5.
- Produces: `fun monthGrid(month: YearMonth): List<LocalDate>` (42 dates, Monday-first); `fun dotsFor(day: LocalDate, instances: List<EventInstance>, choices: CalendarChoices): List<CalendarColor>`; `@Composable fun MonthScreen(...)` tagged `screen-month`, cells tagged `cell-<ISO>`, dots `dot-<ISO>-<n>`.
- Strings: `month_free_days` "%1$d volných dnů".

- [ ] **Step 1: Write the failing unit tests.** In `MonthGridTest`:
  - `theGridIsSixWeeksFromAMonday` — December 2026 → 42 dates, the first a Monday, containing 1 and 31 December.
  - `aDotPerNonRoutineEvent` — a day with two routine events and one ordinary one → one colour.
  - `aRoutineDayHasNoDots` — the routine-only day → empty.
  - `allDayEventsAreNotDots` — a birthday produces no dot.
  - `dotsStopAtThree` — five ordinary events → three colours.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement `monthGrid` and `dotsFor`.**
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Write the failing device test.** `MonthScreenTest`:
  - `theHeaderCountsOnlyThisMonthsFreeDays` — a grid whose leading cells belong to the previous month, with events only in those cells, still counts this month's free days.
  - `aFreeDayHasNoDots` and `aBusyDayHasDots`.
  - `todayIsMarked` — `cell-<today>` carries the today marker node.
  - `aHolidayDateIsRed` — the cell for a date the `FakeHolidays` names renders its number in `colors.accentText`… assert via a `holiday-<ISO>` tag rather than a colour.
  - `tappingACellSelectsIt` — the list below shows that day's events.
- [ ] **Step 6: Implement.** Seven columns of weekday initials from `DayFormats.weekdayShort`, 42 cells, the date number centred, dots beneath, today in a filled `colors.accent` circle with `colors.onAccent` text, a holiday's number in red, the selected day ringed. Header: `DayFormats.monthTitle` and the free-day count, with arrows to page months.
- [ ] **Step 7:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 8: Commit** "feat: the Měsíc grid".

---

### Task 9: The selected day, and the zoom

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/month/MonthScreen.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/motion/SharedEvent.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/month/MonthZoomTest.kt`

**Interfaces:**
- Consumes: Tasks 3, 5, 8; `LocalSharedTransitionScope`, `LocalAnimatedVisibilityScope`.
- Produces: `fun dayKey(epochDay: Long): String = "day-$epochDay"`; `@Composable fun Modifier.sharedDay(key: String): Modifier`, a no-op when either scope is absent, exactly as `sharedEvent` is.

- [ ] **Step 1: Write the failing device test.** `MonthZoomTest`:
  - `theSelectedDaysEventsAreListed` — tap `cell-<ISO>`, the rows for that day appear below with their icons.
  - `tappingTheSelectedDayAgainOpensDen` — a second tap on the same cell switches the level to Den showing that date.
  - `backFromDenReturnsToMesic`.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** The day list under the grid reuses `EventRow`. The cell and the Den screen's header share `sharedDay(dayKey(...))` so the cell grows into the day. `Motion.move()` for the bounds.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: the month's day list and the zoom into Den".

---

### Task 10: Den's header

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/day/DayScreenTest.kt` (extend)

**Interfaces:**
- Consumes: Tasks 2, 4, 5.
- Produces: nothing later tasks rely on.
- Strings: `day_free_hours` "%1$s h volno", `today_pill` "Dnes".

- [ ] **Step 1: Write the failing device test.** In `DayScreenTest`:
  - `theHeaderNamesTheDayAndItsFreeHours` — "Úterý 24." with "listopad · 4 h volno" beneath.
  - `theDnesPillReturnsToToday` — swipe to another day, tap `day-today`, the header reads today again.
  - `theDnesPillIsHiddenOnToday`.
  - `aRecognisedCapsuleShowsItsIcon` — a "Gym" capsule on the hour grid renders `icon-SPORT`. The design puts icons in Den as well as Agenda, and `HourGrid` draws its own capsules rather than reusing `EventRow`.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** Replace the plain month title with the mockup's two lines plus the pill at the top right, tagged `day-today`. The pill uses `DoDayShape.chip` and `colors.accentSoft`. The header tucks with the week strip under `slim`, as the strip already does. Add the icon before the title in `HourGrid`'s capsule, and only when the capsule is taller than `SHORTEST_READABLE_MINUTES` — a floor-height capsule has room for one line and nothing beside it. `DayScreen` already carries `today: LocalDate` and `now: LocalTime`; compose the `LocalDateTime` the free-hours arithmetic needs from those two rather than reading the clock again.
- [ ] **Step 4:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: Den's header".

---

### Task 11: Check on the phone

**Files:**
- Modify: `docs/design.md` (strike what Phase 2 closed; record anything carried out of it)

- [ ] **Step 1: Free days against reality.** With the routine tick on Nový optimální týden, compare Měsíc's pale days against what Olda knows of his month. Sixteen of thirty was the prediction; if it reads wrong, the calendar half of the rule is what to tighten.
- [ ] **Step 2: A free evening in two taps.** From anywhere, Kalendář → Týden and read one off the bands. That is the phase's own test.
- [ ] **Step 3: The zoom.** Měsíc → Den → back, several times, in a release build. One surface, not three screens.
- [ ] **Step 4: Remove animations, largest font, dark mode** on all three levels, as Phase 1's Task 11 did.
- [ ] **Step 5: Mid-week and mid-month.** The free counts must shrink as the week goes on, and must not read as a bug.
- [ ] **Step 6:** Update `docs/design.md` and commit "docs: Phase 2 checked on the phone".

**Phase 2 is done when** Olda finds a free evening from the Week screen without counting gaps by eye, the Month grid's pale cells match the days he would call free, and Měsíc → Den → Měsíc feels like one surface in a release build.
