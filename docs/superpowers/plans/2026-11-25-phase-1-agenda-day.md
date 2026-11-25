# Phase 1 · Agenda + Day — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Put real events behind Agenda and Day, with a full-screen event detail, a Settings sheet for choosing and colouring calendars, working reminder notifications, and a bar that slims as the day scrolls — so Olda can read his day in Do-day instead of Google Calendar.

**Architecture:** The calendar engine in `data/` is kept and gains a small `EventSource` interface in front of it. Everything that can be pure Kotlin is: date formatting, the calendar allow-list and colour mapping, Agenda's day grouping and Day's overlap layout each live in their own file with unit tests and no `android.*` import. One `CalendarStore` sits between that logic and the screens, holding the loaded range and reacting to the provider's `changes()` flow. The Compose screens are thin by comparison and are tested on the phone.

**Tech Stack:** Kotlin 2.4, AGP 9.5, Compose BOM 2026.11.01 (Material 3 1.5.0), Navigation Compose 2.10.2, JUnit 4, Compose UI tests. No new libraries.

**Spec:** `docs/superpowers/specs/2026-11-25-phase-1-agenda-day-design.md` (and `docs/design.md` behind it)

## Global Constraints

- App id and package `cz.olda.doday`, minimum SDK 29, one `app` module, Gradle Kotlin DSL.
- Code identifiers in English. Every user-facing string in `res/values/strings.xml`, in Czech.
- Dates and times are formatted for `cs-CZ` explicitly, never from the device locale: Olda's phone is `en-CZ`. The week starts on Monday.
- Every animation uses `Motion.quick()`, `Motion.move()` or `Motion.playful()`. No `tween(…)` with hand-picked durations. Animations are interruptible; nothing waits on one to save or navigate.
- The app must work with Android's "Remove animations" on (animator duration scale 0).
- No `android.*` import and no `Context` in `ui/format/`, `data/CalendarChoices.kt`, `ui/agenda/AgendaItems.kt` or `ui/day/DayLayout.kt`. These are the Windows-ready core.
- **No new libraries.** Suspend functions are tested with `runBlocking` from the coroutines core already on the classpath, not with `kotlinx-coroutines-test`.
- Colours come from `LocalDoDayColors` and `CalendarColor`; type from `DoDayType`; shapes from `DoDayShape`. No new palette.
- A task is done only when `gradlew.bat testDebugUnitTest` passes and, with the phone connected and unlocked, `gradlew.bat connectedDebugAndroidTest` passes. Run device tests with `ANDROID_SERIAL` set to the phone and check the Gradle output names `CPH2493`.
- The device suite fails spuriously about one run in four with "no compose hierarchies found". Re-run once before treating a device failure as real; investigate only if it repeats.
- Commit at the end of every task and push.

## Review Focus

1. **An event crossing midnight** (23:00–01:00) → appears under both days in Agenda and in both days' grids, not only the first. Tested in Tasks 5 and 6.
2. **A daylight-saving day** (Czechia: last Sunday of March and October) → the Day grid places events by clock time, so nothing lands at a negative offset or past the bottom. Tested in Task 6.
3. **Calendar access changing underneath a running app** → returning to Do-day re-reads it rather than showing an empty day that looks like a free one. Android usually restarts the process when a permission is revoked, so the case that really bites is access being *granted* elsewhere while Do-day sits on its permission screen. The resume re-read is written in Task 4 and checked by hand in Task 11, since an instrumentation test cannot revoke a permission without killing itself.
4. **No calendars ticked, or a day with no events** → Agenda and Day say so, rather than showing a blank screen that reads as broken. Tested in Tasks 5 and 6.
5. **Two events at exactly the same time** → both visible side by side, neither hidden behind the other. Tested in Task 6.

---

### Task 1: Czech dates and the week

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/format/DayFormats.kt`
- Test: `app/src/test/java/cz/olda/doday/ui/format/DayFormatsTest.kt`

**Interfaces:**
- Produces: `object DayFormats` with
  - `val czech: Locale` — `Locale.of("cs", "CZ")`
  - `fun dayHeader(date: LocalDate): String` — "pondělí 1. prosince"
  - `fun weekdayShort(date: LocalDate): String` — "po"
  - `fun dayOfMonth(date: LocalDate): String` — "1"
  - `fun time(time: LocalTime): String` — "15:00", 24-hour, zero-padded
  - `fun timeRange(start: LocalTime, end: LocalTime): String` — "15:00 – 16:30", en dash with spaces
  - `fun monthTitle(date: LocalDate): String` — "prosinec 2026"
  - `fun weekStart(): DayOfWeek` — always `MONDAY`
- Consumes: nothing.

Pure Kotlin: `java.time` only, no `android.*`, no `Context`. Every formatter is built with `DayFormats.czech`, never `Locale.getDefault()`.

- [ ] **Step 1: Write the failing test.** `DayFormatsTest` asserts, with `Locale.setDefault(Locale.of("en", "US"))` in an `@Before` so a wrong implementation cannot pass by accident:
  - `dayHeader(LocalDate.of(2026, 12, 1))` == `"pondělí 1. prosince"`
  - `weekdayShort(LocalDate.of(2026, 12, 1))` == `"po"`
  - `time(LocalTime.of(9, 5))` == `"09:05"`
  - `timeRange(LocalTime.of(15, 0), LocalTime.of(16, 30))` == `"15:00 – 16:30"`
  - `monthTitle(LocalDate.of(2026, 12, 1))` == `"prosinec 2026"`
  - `weekStart()` == `DayOfWeek.MONDAY`
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --tests '*DayFormatsTest'`. Expected: FAIL, unresolved reference `DayFormats`.
- [ ] **Step 3: Implement** `DayFormats` in `ui/format/DayFormats.kt`.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5: Commit** "feat: Czech date and time formats" and push.

---

### Task 2: Which calendars show, and in which colour

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/CalendarChoices.kt`
- Modify: `app/src/main/java/cz/olda/doday/data/Settings.kt` (add the two new keys and their read/write; remove `hiddenCalendarIds` and its `hidden` key, which nothing reads)
- Test: `app/src/test/java/cz/olda/doday/data/CalendarChoicesTest.kt`

**Interfaces:**
- Produces:
  - `data class CalendarChoice(val calendarId: Long, val color: CalendarColor)`
  - `data class CalendarChoices(val shown: List<CalendarChoice>)` with `fun colorFor(calendarId: Long): CalendarColor?` and `fun shows(calendarId: Long): Boolean`
  - `fun seedChoices(calendars: List<DeviceCalendar>): CalendarChoices` — first-run seeding by display name
  - `fun nearestColor(argb: Int): CalendarColor` — nearest of the seven by hue
  - `fun reseedIfStale(stored: CalendarChoices, calendars: List<DeviceCalendar>): CalendarChoices` — returns `seedChoices(...)` when no stored id matches any present calendar, otherwise `stored` unchanged
  - On `SettingsStore`: `val calendarChoices: Flow<CalendarChoices>` and `suspend fun saveCalendarChoices(choices: CalendarChoices)`
- Consumes: `DeviceCalendar` and `CalendarColor`, both existing.

An allow-list, not an exclusion list: a calendar absent from `shown` is hidden. `seedChoices` matches these display names, case-insensitively, and shows nothing else:

| Display name contains | Colour |
| --- | --- |
| `oldrich.frydrych` | `PERSONAL` |
| `oldassss` | `WORK` |
| `Our calendar` | `FAMILY` |
| `cizikova.viki` | `HOME` |
| `rozvrh` | `STUDY` |
| `optimální týden` | `TASKS` |

Storage: one `stringPreferencesKey("calendar_choices")` holding `id:COLOR` pairs separated by `;`. An unparseable entry is skipped rather than throwing.

- [ ] **Step 1: Write the failing test.** `CalendarChoicesTest`:
  - `seedChoices` over a list standing in for Olda's fourteen calendars shows exactly the six above, each with the colour in the table, and shows neither TickTick nor any of the four holiday calendars.
  - A calendar absent from `shown` returns `false` from `shows` and `null` from `colorFor`.
  - `seedChoices` matches names case-insensitively.
  - `nearestColor(0xFF2D5BD7.toInt())` == `CalendarColor.WORK` and `nearestColor(0xFF1E7A47.toInt())` == `CalendarColor.PERSONAL` (each calendar colour's own strong value maps to itself).
  - `reseedIfStale` returns the stored choices unchanged when at least one stored id is present, and re-seeds when none is — the renumbering that follows removing and re-adding a Google account.
  - A stored string with a junk entry parses the remaining entries and drops the junk.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --tests '*CalendarChoicesTest'`. Expected: FAIL, unresolved references.
- [ ] **Step 3: Implement** `CalendarChoices.kt`, then add `calendarChoices` and `saveCalendarChoices` to `SettingsStore` and delete `hiddenCalendarIds`, its `hidden` key and the now-unused `K.hidden`.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS, including the existing suites.
- [ ] **Step 5: Commit** "feat: per-calendar visibility and colour" and push.

---

### Task 3: An event source the screens can be tested against

**Files:**
- Create: `app/src/main/java/cz/olda/doday/data/EventSource.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/calendar/CalendarStore.kt`
- Modify: `app/src/main/java/cz/olda/doday/data/CalendarRepository.kt` (implement `EventSource`; drop the `Instances.VISIBLE = 1` clause from the `instances` selection so Do-day's own allow-list is the only authority)
- Test: `app/src/test/java/cz/olda/doday/ui/calendar/CalendarStoreTest.kt`
- Test: `app/src/test/java/cz/olda/doday/data/FakeEventSource.kt` (test helper)

**Interfaces:**
- Produces:
  - `interface EventSource { suspend fun instances(from: LocalDate, toExclusive: LocalDate): List<EventInstance>; suspend fun calendars(): List<DeviceCalendar>; fun changes(): Flow<Unit> }`
  - `class CalendarStore(private val source: EventSource, private val settings: SettingsStore)` with
    - `suspend fun load(from: LocalDate, toExclusive: LocalDate): List<EventInstance>` — fetches, then keeps only instances whose `calendarId` the choices show
    - `suspend fun calendarsWithChoices(): Pair<List<DeviceCalendar>, CalendarChoices>` — the sheet's data, re-seeded through `reseedIfStale`
    - `fun colorFor(instance: EventInstance, choices: CalendarChoices): CalendarColor` — the choice's colour, or `nearestColor(instance.color)` when the calendar has none
  - `class FakeEventSource(private val events: List<EventInstance>, private val calendars: List<DeviceCalendar>) : EventSource` in the test sources, with a `fun emitChange()` driving its `changes()` flow.
- Consumes: Task 2's `CalendarChoices`, `seedChoices`, `reseedIfStale`, `nearestColor`.

`CalendarRepository` keeps its existing method signatures; it gains `: EventSource` and `override` on the three. Dropping `VISIBLE` is a one-clause change to the selection string — see the design's reasoning.

- [ ] **Step 1: Write the failing test.** `CalendarStoreTest`, driven with `runBlocking`:
  - `load` returns only instances from calendars the choices show, and drops the rest.
  - `load` passes the requested range straight through to the source.
  - `colorFor` returns the choice's colour for a shown calendar, and `nearestColor(instance.color)` for one with no choice.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --tests '*CalendarStoreTest'`. Expected: FAIL, unresolved references.
- [ ] **Step 3: Implement** `EventSource.kt`, `CalendarStore.kt` and `FakeEventSource.kt`, and make `CalendarRepository` implement the interface and stop filtering on `VISIBLE`.
- [ ] **Step 4:** Run `gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** "feat: EventSource interface and the shared calendar store" and push.

---

### Task 4: Asking for calendar permission

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/permission/CalendarPermission.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (wrap the `NavHost` so the permission screen replaces tab content until access is granted; the bar stays)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/permission/CalendarPermissionTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun rememberCalendarPermission(): CalendarPermissionState`
  - `class CalendarPermissionState(val granted: Boolean, val request: () -> Unit)`
  - `@Composable fun CalendarPermissionScreen(onRequest: () -> Unit, modifier: Modifier = Modifier)` carrying `Modifier.testTag("screen-permission")`
- Consumes: nothing from earlier tasks.

Granted state is re-read on `Lifecycle.Event.ON_RESUME`, so revoking access in system settings and returning shows the screen again (Review Focus 3). Strings: `permission_title` "Do-day potřebuje přístup ke kalendáři", `permission_body` "Abyste tu viděl svůj den, musí Do-day číst kalendáře v telefonu.", `permission_button` "Povolit".

- [ ] **Step 1: Write the failing tests.** `CalendarPermissionTest`, using `GrantPermissionRule` for `READ_CALENDAR` in one class and no rule in a second class (`CalendarPermissionDeniedTest`) so both paths are covered:
  - granted → `screen-AGENDA` is displayed and `screen-permission` does not exist.
  - denied → `screen-permission` is displayed, `screen-AGENDA` does not exist, and the bar's tabs are still displayed.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL, unresolved references.
- [ ] **Step 3: Implement** `CalendarPermission.kt` and the gate in `DoDayApp`.
- [ ] **Step 4:** Run unit and device tests. Expected: PASS.
- [ ] **Step 5:** `gradlew.bat installDebug`. On the phone, Do-day asks for calendar access on first open; granting it reveals Agenda.
- [ ] **Step 6: Commit** "feat: ask for calendar permission" and push.

---

### Task 5: Agenda — one continuous list

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/agenda/AgendaItems.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/agenda/AgendaScreen.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/agenda/EventRow.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (Agenda route shows `AgendaScreen`)
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/FloatingBar.kt` (dim the add button and make it inert)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/cz/olda/doday/ui/agenda/AgendaItemsTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/agenda/AgendaScreenTest.kt`

**Interfaces:**
- Produces:
  - `data class AgendaDay(val date: LocalDate, val events: List<EventInstance>)`
  - `fun agendaDays(instances: List<EventInstance>, from: LocalDate, toExclusive: LocalDate): List<AgendaDay>` — one entry per day in the range, each listing every instance that `occursOn` it, all-day events first and the rest by start time
  - `@Composable fun AgendaScreen(...)` carrying `Modifier.testTag("screen-AGENDA")`, each day header tagged `day-<ISO date>` and each row `event-<eventId>-<ISO date>`
- Consumes: Task 1's `DayFormats`, Task 3's `CalendarStore`, Task 2's `CalendarChoices`.

A multi-day event appears under every day it covers (Review Focus 1). Day headers read "Dnes", "Zítra" or `DayFormats.dayHeader(date)`; the first two are strings `today` and `tomorrow` from `strings.xml`, prepended by the screen so `DayFormats` stays pure. A day with no events shows the string `no_events` "Nic naplánovaného"; with no calendars ticked at all the screen shows `no_calendars` "Žádné kalendáře nejsou zapnuté" (Review Focus 4). The list is anchored at today and extends in both directions.

- [ ] **Step 1: Write the failing unit test.** `AgendaItemsTest`:
  - a single-day event appears under its own day only.
  - an event from 23:00 to 01:00 the next day appears under **both** days.
  - a three-day all-day event appears under all three.
  - within a day, all-day events come before timed ones, and timed ones are in start order.
  - a day in the range with no events yields an `AgendaDay` with an empty list, not a missing entry.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --tests '*AgendaItemsTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** `agendaDays` in `AgendaItems.kt`.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5: Write the failing device test.** `AgendaScreenTest`, with a `FakeEventSource`:
  - the day header for today is displayed, and a seeded event's row is displayed under it.
  - a day with no events shows "Nic naplánovaného".
  - with no calendars shown, "Žádné kalendáře nejsou zapnuté" is displayed.
- [ ] **Step 6:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 7: Implement** `AgendaScreen` and `EventRow`, and route Agenda to it. A row shows the event's time in tabular figures, its title, and its calendar colour as a capsule.
- [ ] **Step 8: Make the add button honest.** This is the first build Olda uses for real, so a button that looks live and does nothing is a lie for two phases. In `FloatingBar`, draw it at reduced opacity and drop its `clickable`, keeping its size, its place and its content description. Phase 3 restores it. Phase 0's `theAddButtonIsReachable` asserts only that it is displayed, so it still passes; check that it does rather than assuming.
- [ ] **Step 9:** Run unit and device tests. Expected: PASS.
- [ ] **Step 10: Commit** "feat: Agenda list of real events" and push.

---

### Task 6: Day — hour grid, week strip, swipe

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/day/DayLayout.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/day/HourGrid.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/day/WeekStrip.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (Kalendář route shows `DayScreen`; a second tap on the Kalendář tab returns it to today)
- Test: `app/src/test/java/cz/olda/doday/ui/day/DayLayoutTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/day/DayScreenTest.kt`

**Interfaces:**
- Produces:
  - `data class PositionedEvent(val instance: EventInstance, val startMinute: Int, val endMinute: Int, val column: Int, val columnCount: Int)`
  - `fun layoutDay(instances: List<EventInstance>, day: LocalDate): List<PositionedEvent>` — timed events only, positioned by local clock time, clamped to `0..1440`, overlapping events sharing the width
  - `fun allDayOf(instances: List<EventInstance>, day: LocalDate): List<EventInstance>` — the all-day and multi-day ones, for the strip above the grid
  - `@Composable fun DayScreen(...)` carrying `Modifier.testTag("screen-CALENDAR")`, the now line tagged `now-line`, each capsule `capsule-<eventId>`
- Consumes: Task 1's `DayFormats`, Task 3's `CalendarStore`.

Positions are minutes from local midnight, so a daylight-saving day needs no special case and nothing can land outside the grid (Review Focus 2). Events that merely touch (one ends exactly when the next starts) do not overlap. The grid covers all 24 hours, scrollable, opening scrolled to the current time. Swiping moves to the next or previous day with `HorizontalPager`; the week strip above shows the current week with today marked.

- [ ] **Step 1: Write the failing unit test.** `DayLayoutTest`:
  - one event 09:00–10:00 → `startMinute` 540, `endMinute` 600, `column` 0, `columnCount` 1.
  - two events at exactly the same time → `columnCount` 2 and columns 0 and 1, both present (Review Focus 5).
  - two events that touch at 10:00 → both `columnCount` 1.
  - an event from the previous day 23:00 to today 01:00, laid out for today → `startMinute` 0, `endMinute` 60.
  - an event on the spring-forward day (2027-03-28 in Czechia) at 09:00–10:00 → still 540 and 600, nothing negative and nothing past 1440.
  - an all-day event is absent from `layoutDay` and present in `allDayOf`.
- [ ] **Step 2:** Run `gradlew.bat testDebugUnitTest --tests '*DayLayoutTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** `layoutDay` and `allDayOf`. Overlap columns: sort by start, then greedily place each event in the first column free at its start; `columnCount` is the width of the overlapping cluster it belongs to.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5: Write the failing device test.** `DayScreenTest`, with a `FakeEventSource`:
  - today's capsule for a seeded event is displayed, and the now line exists.
  - swiping left shows the next day: that day's capsule appears and today's does not.
  - a day with no events shows "Nic naplánovaného".
- [ ] **Step 6:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 7: Implement** `DayScreen`, `HourGrid` and `WeekStrip`, and route Kalendář to it. The page follows the finger and settles with `Motion.move()`.
- [ ] **Step 8:** Run unit and device tests. Expected: PASS.
- [ ] **Step 9: Commit** "feat: Day view with hour grid, week strip and swipe" and push.

---

### Task 7: Event detail

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/event/EventDetailScreen.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (a detail route taking `eventId` and `beginMillis`; `SharedTransitionLayout` as the outer layout)
- Modify: `app/src/main/java/cz/olda/doday/ui/agenda/AgendaScreen.kt`, `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt` (tapping opens detail)
- Modify: `app/src/main/java/cz/olda/doday/ui/calendar/CalendarStore.kt` (`suspend fun instance(eventId: Long, beginMillis: Long): EventInstance?`)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/event/EventDetailTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun EventDetailScreen(eventId: Long, beginMillis: Long, onBack: () -> Unit, ...)` carrying `Modifier.testTag("screen-detail")`
  - route `"event/{eventId}/{beginMillis}"`
- Consumes: Tasks 1, 3, 5, 6.

Read-only: time, calendar, place, notes. No edit and no delete — those arrive in Phase 3. It loads its own instance from `eventId` and `beginMillis`, so a notification can open it with no list behind it (Task 9). The capsule or row grows into the screen through `sharedBounds` keyed on the event, and a back swipe shrinks it back via predictive back. An event that no longer exists shows the string `event_missing` "Událost už neexistuje".

- [ ] **Step 1: Write the failing device test.** `EventDetailTest`:
  - tapping a row in Agenda shows `screen-detail` with the event's title.
  - pressing back returns to `screen-AGENDA`.
  - navigating straight to the detail route with a seeded id shows the event, with no list behind it.
  - an unknown id shows "Událost už neexistuje".
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement** `EventDetailScreen`, the route, `CalendarStore.instance`, and the shared-element transition from both screens.
- [ ] **Step 4:** Run unit and device tests. Expected: PASS.
- [ ] **Step 5:** `gradlew.bat installRelease`. On the phone the row grows into the detail and the back swipe shrinks it back, following the finger.
- [ ] **Step 6: Commit** "feat: event detail with shared element transition" and push.

---

### Task 8: The Settings sheet

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/settings/SettingsSheet.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/settings/CalendarRow.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/agenda/AgendaScreen.kt` (settings icon at the top-right)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/settings/SettingsSheetTest.kt`

**Interfaces:**
- Produces: `@Composable fun SettingsSheet(onDismiss: () -> Unit, ...)` carrying `Modifier.testTag("sheet-settings")`; each calendar row tagged `calendar-<id>` and its colour picker `calendar-color-<id>`.
- Consumes: Tasks 2 and 3.

Every calendar on the phone is listed, ticked or not, with a colour swatch that opens the seven. Below them, one switch for reminder notifications (Task 9 gives it its behaviour; in this task it reads and writes `CalendarSettings.eventNotifications`). Strings: `settings_title` "Nastavení", `settings_calendars` "Kalendáře", `settings_reminders` "Připomenutí". The sheet rises with `Motion.move()`.

- [ ] **Step 1: Write the failing device test.** `SettingsSheetTest`:
  - tapping the settings icon in Agenda shows `sheet-settings`.
  - every calendar from the fake source has a row.
  - un-ticking a calendar removes its events from Agenda behind the sheet.
  - choosing a colour for a calendar changes its rows' colour.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement** `SettingsSheet` and `CalendarRow`, and the icon in Agenda.
- [ ] **Step 4:** Run unit and device tests. Expected: PASS.
- [ ] **Step 5: Commit** "feat: Settings sheet for calendars and colours" and push.

---

### Task 9: Reminders come back

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/MainActivity.kt` (handle the notification intent; the deep link into the detail route)
- Modify: `app/src/main/java/cz/olda/doday/ui/settings/SettingsSheet.kt` (the reminders switch asks for `POST_NOTIFICATIONS` when switched on)
- Modify: `app/src/main/java/cz/olda/doday/notify/ReminderNotifications.kt` (only if the deep-link extras need changing)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/cz/olda/doday/notify/ReminderDeepLinkTest.kt`

**Interfaces:**
- Consumes: Task 7's detail route and `EventDetailScreen`.
- Produces: nothing later tasks depend on.

`ReminderNotifications` already sends `EXTRA_EVENT_ID`, `EXTRA_BEGIN` and `EXTRA_ALL_DAY`; `MainActivity` drops them today. It now navigates to `event/{eventId}/{beginMillis}` instead. The permission is asked for from the switch, not from a screen of its own, so the Settings sheet stays the only settings surface. `ReminderNotifications.enabled` already defers to another calendar app that shows reminders; that behaviour is kept.

- [ ] **Step 1: Write the failing device test.** `ReminderDeepLinkTest`: launching `MainActivity` with an intent carrying `EXTRA_EVENT_ID` and `EXTRA_BEGIN` for a seeded event shows `screen-detail` with that event, not Agenda.
- [ ] **Step 2:** Run `gradlew.bat connectedDebugAndroidTest`. Expected: FAIL.
- [ ] **Step 3: Implement** the intent handling and the switch's permission request.
- [ ] **Step 4:** Run unit and device tests. Expected: PASS.
- [ ] **Step 5:** On the phone: switch reminders on, allow notifications, and check that a test event's reminder arrives and opens that event. Olda does this one; say exactly which event to create.
- [ ] **Step 6: Commit** "feat: reminder notifications open their event" and push.

---

### Task 10: The bar slims as the day scrolls

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/FloatingBar.kt` (a `slim: Boolean` parameter; labels fold away with `Motion.quick()`)
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/BarGeometry.kt` (`barGeometry` takes `labelled` as it already does; the caller now also passes slimming)
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt` (a nested scroll connection feeding the bar)
- Modify: `app/src/main/java/cz/olda/doday/ui/day/DayScreen.kt` (the week strip tucks under the title on the way down)
- Test: `app/src/test/java/cz/olda/doday/ui/shell/BarGeometryTest.kt` (extend)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/shell/FloatingBarLayoutTest.kt` (extend)

**Interfaces:**
- Consumes: Tasks 5 and 6's scroll containers.
- Produces: `FloatingBar(..., slim: Boolean)`.

Slimming reuses the icons-only geometry the font-scale path already produces, so there is one way for the bar to be narrow, not two. Scrolling down slims; scrolling up restores; the bar never re-lays out mid-animation beyond the four tabs it already does.

- [ ] **Step 1: Write the failing tests.** Extend `BarGeometryTest` with: a slim bar's tabs are equal shares and the pill still lands on the chosen tab at every index. Extend `FloatingBarLayoutTest` with: scrolling Agenda down leaves every tab the same width, and scrolling back up restores the chosen tab's extra width.
- [ ] **Step 2:** Run unit and device tests. Expected: FAIL.
- [ ] **Step 3: Implement** the `slim` parameter and the nested scroll connection.
- [ ] **Step 4:** Run unit and device tests. Expected: PASS.
- [ ] **Step 5:** `gradlew.bat installRelease`. Scrolling Agenda folds the labels away and scrolling back up brings them back, without the content juddering.
- [ ] **Step 6: Commit** "feat: the bar slims as the day scrolls" and push.

---

### Task 11: Check on the phone

**Files:**
- Modify: `docs/design.md` (Carried out of Phase 0 — strike what Phase 1 closed; Open questions if any are now answered)

- [ ] **Step 1: Real calendars.** With the six ticked, compare a week in Do-day against Google Calendar. Every event is present, at the right time, in the right colour. Pay attention to the recurring ones and to anything crossing midnight.
- [ ] **Step 2: Remove animations.** With it on, Agenda and Day still scroll, swipe and open detail; the bar still slims.
- [ ] **Step 3: Largest font.** Agenda rows and Day capsules stay readable and nothing overlaps the bar.
- [ ] **Step 4: Dark mode.** The hour grid, the now line and the capsules all read well.
- [ ] **Step 4b: Access granted from outside.** With Do-day sitting on its permission screen, grant calendar access in Android's app settings and return to Do-day: it shows the day rather than staying on the screen (Review Focus 3).
- [ ] **Step 5:** Update `docs/design.md`: the permission request and the reminder deep link are no longer carried, and the widget now has its permission.
- [ ] **Step 6: Commit** "docs: Phase 1 checked on the phone" and push.

**Phase 1 is done when** Olda has read his day in Do-day for a week instead of opening Google Calendar, and the swipes and the detail transition feel smooth in a release build.
