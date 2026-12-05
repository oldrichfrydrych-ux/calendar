# Agenda Widget Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The fifth and last home-screen widget — Agenda, a 4×4 scrolling list of today from now on and the next six days, with the same goal suggestions the Agenda screen shows as ghosts.

**Architecture:** A pure content builder (`agendaContent`) turns the shared `WidgetData` plus `now` into a flat list of rows — day headers, events, suggestions — with no `android.*` in it, so every placement decision is a unit test. A `RemoteViewsService` + `RemoteViewsFactory` turns one row into one `RemoteViews`; the card itself holds the header and a `ListView` fed by `setRemoteAdapter`, with one `PendingIntent` template and a fill-in intent per row. Parts one and two already built the loader, the palette, the icon mapping, the entry-point extras and the refresh plumbing; this plan adds one widget to them and nothing else.

**Tech Stack:** Kotlin, `RemoteViews`, `RemoteViewsService.RemoteViewsFactory` (platform, API 11+), `AppWidgetProvider`. No new library, no new permission.

**Spec:** `docs/superpowers/specs/2026-12-03-widgets-design.md` (approved 3 December 2026; the Agenda section is "6 · Agenda", the plumbing is "Behaviour and plumbing", and this is item 9 of its Task order)

## Global Constraints

- Kotlin, Jetpack Compose, Material 3 from the stable Compose BOM, Gradle Kotlin DSL, one `app` module.
- App id and package `cz.olda.doday`, minimum SDK 29 — everything here must work on Android 10.
- Code identifiers in English; user-facing text only in `res/values/strings.xml`, in Czech.
- No dynamic colour. Light or dark comes from Olda's own setting through `WidgetPalette.of(dark)` and `oldasDarkSetting(context)`, never from `values-night`.
- **No new library. No new permission.**
- No `android.*` imports and no `Context` in domain logic: the content builder is pure, the provider and the factory are the Android half.
- **Motion: none.** Widgets do not animate; the `CLAUDE.md` motion rules do not apply here.
- A provider that throws takes the card off the wallpaper until the phone is rebooted. Every load is inside `runCatching`/`withTimeoutOrNull` as the four existing providers do, and every row count is capped in the painting code and not only by its caller.
- Unit tests: `gradlew.bat testDebugUnitTest`. Device tests: `gradlew.bat connectedDebugAndroidTest`.

## Decisions taken while writing this plan

These four are departures from, or gaps in, the spec. They are decisions, not suggestions; Olda overrides any of them.

- **D1 — the list uses the platform's own collection API, not `RemoteViewsCompat`.** The spec's Constraints say `androidx.core.widget.RemoteViewsCompat` and `RemoteCollectionItems` are "already on the classpath through `androidx.core`". **They are not.** `androidx.core:core:1.19.0` contains no `androidx/core/widget/RemoteViews*` class (checked in the AAR on this machine), and `RemoteViewsCompat` lives in a separate artifact, `androidx.core:core-remoteviews`, which this build does not depend on. Adding it would be a new library, and `CLAUDE.md` says to ask Olda first. The platform route — `RemoteViewsService` + `RemoteViewsFactory` + `RemoteViews.setRemoteAdapter(viewId, intent)` — has been in Android since API 11, needs no dependency, and is one code path from API 29 up. `RemoteViews.RemoteCollectionItems` is API 31 and would need a fallback for 29–30 anyway, so it buys nothing here.
- **D2 — no task rows.** The spec says "The mockup's task row waits for Phase 6", and Phase 6 shipped on 4 December. But the app's own Agenda screen still draws no task rows — only the button into the task app (`AgendaScreen.TaskAppButton`). The widget matches the app, so it draws none either. When the Agenda screen grows task rows, the widget's row types grow with it.
- **D3 — a day with nothing on it gets no header.** The spec asks for "a day header for every day after today" and separately for a "Do neděle nic" empty state; a column of seven bare headers is not what that empty state describes. A day contributes a header only when it has at least one row under it.
- **D4 — sixty rows, and that is the cap.** A collection's rows cross a Binder transaction, which has about a megabyte for all of them. Seven days of a busy calendar can pass that. Sixty rows is far more than a 4×4 card scrolls through and well inside the limit.

## Review Focus

Five things the spec implies and no task above would otherwise exercise. Each has its test named in the task that owns the code.

- **An event that crosses midnight** appears under both days it touches, with its own times, rather than only under the day it starts on — `EventInstance.occursOn` already spans days and the grouping must use it. (Task 1)
- **Calendar access revoked while the card sits on the home screen:** the factory finds no data and the card shows the "Povol Do-day přístup ke kalendáři" line, rather than an empty list with a header above it or an exception in the service. (Task 2)
- **The clock past the end of Olda's free window:** today contributes no rows and no free hours, and the list opens on tomorrow's header instead of looking broken. (Task 1)
- **A calendar's own events far outnumbering the card:** sixty rows is where the list stops, and the cap is applied in `agendaRowViews`' caller as well as in `agendaContent`, so a future caller cannot reintroduce the crash. (Tasks 1 and 2)
- **A suggestion and an event starting at the same minute:** the event comes first, so a suggestion never appears to own a slot something real already holds. (Task 1)

---

### Task 1: `agendaContent`, the pure row builder

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/AgendaContent.kt`
- Test: `app/src/test/java/cz/olda/doday/widget/AgendaContentTest.kt`

**Interfaces:**
- Consumes: `WidgetData(events, choices, goals, window, dark)` and `WidgetData.colorOf(instance): CalendarColor` from `widget/WidgetData.kt`; `ghostsFor(goals, counted, instances, choices, now, window): List<Ghost>` from `ui/inbox/Suggest.kt`; `counted(goal, events, period)` and `periodOf(goal, today)` from `ui/inbox/`; `freeMinutesOn(day, events, choices, now, window)` from `ui/free/FreeTime.kt`. Not `iconFor`: the spec gives an Agenda event row a dot in its calendar colour and no icon, unlike Dnes' capsules.
- Produces, all `internal`:

```kotlin
const val NOTHING_AHEAD = "NOTHING_AHEAD"   // + ":" + the last day as ISO-8601

sealed interface AgendaRow

class AgendaDayRow(val date: LocalDate, val tomorrow: Boolean) : AgendaRow

class AgendaEventRow(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val allDay: Boolean,
    val place: String?,
    val calendar: String,   // CalendarColor.name, as BarSegment and TodayCapsule carry it
    val eventId: Long,
    val beginMillis: Long,
) : AgendaRow

class AgendaSuggestionRow(
    val goalId: String,
    val title: String,
    val at: LocalDateTime,
    val lengthMinutes: Int,
) : AgendaRow

class AgendaContent(
    val date: LocalDate,
    val freeHours: Int,
    val rows: List<AgendaRow>,
    val emptyLabel: String?,   // NOTHING_AHEAD:<ISO date of the last day>, else null
)

const val AGENDA_DAYS = 7
const val AGENDA_MAX_ROWS = 60

fun agendaContent(
    data: WidgetData,
    now: LocalDateTime,
    days: Int = AGENDA_DAYS,
    maxRows: Int = AGENDA_MAX_ROWS,
): AgendaContent
```

- [ ] **Step 1: Write the failing tests**

In `AgendaContentTest.kt`, with a `WidgetData` built from a fixed `now` of 2026-12-03T14:00 (a Thursday) and `FreeWindow.Default` unless a test says otherwise:

```kotlin
@Test fun todayListsOnlyWhatHasNotEnded()
// an event 09:00–10:00 and one 18:00–19:00 today -> rows hold the 18:00 one and not the 09:00 one

@Test fun todayGetsNoDayHeaderAndEveryLaterDayDoes()
// one event today and one tomorrow -> rows.filterIsInstance<AgendaDayRow>() is exactly
// [AgendaDayRow(date = 4 December, tomorrow = true)]

@Test fun aDayWithNothingOnItGetsNoHeader()   // D3
// one event today and one on 7 December -> the only day row is 7 December, tomorrow = false

@Test fun allDayEventsSitAtTheTopOfTheirDay()
// tomorrow holds a 10:00 event and an all-day one -> under tomorrow's header the all-day row
// comes first and its allDay is true

@Test fun anEventCrossingMidnightAppearsOnBothDays()   // Review Focus
// 23:00 today to 01:00 tomorrow -> an AgendaEventRow under today and one under tomorrow,
// both with eventId of that event

@Test fun suggestionsSitInTimeOrderOnTheirDay()
// a goal that ghostsFor places at 18:00 tomorrow, plus events at 09:00 and 20:00 tomorrow
// -> the row order under tomorrow's header is 09:00, the suggestion, 20:00

@Test fun anEventAtTheSameMinuteAsASuggestionComesFirst()   // Review Focus
// -> the AgendaEventRow precedes the AgendaSuggestionRow

@Test fun theClockPastTheWindowStillListsTomorrow()   // Review Focus
// now = 2026-12-03T23:30, an event tomorrow at 09:00
// -> freeHours == 0, no row before tomorrow's header, and tomorrow's header is first

@Test fun freeHoursAreTheWholeHoursAgendaWouldShow()
// freeHours == freeMinutesOn(today, events, choices, now, window) / 60

@Test fun theListStopsAtTheRowCap()   // D4, Review Focus
// 200 events spread over the seven days, maxRows = 60 -> rows.size == 60

@Test fun nothingAheadAtAllNamesTheLastDay()
// no events and no goals -> rows is empty and emptyLabel == "NOTHING_AHEAD:2026-12-09"

@Test fun somethingAheadSaysNothingAboutBeingEmpty()
// one event tomorrow -> emptyLabel is null
```

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat testDebugUnitTest --tests "cz.olda.doday.widget.AgendaContentTest"`
Expected: FAIL — unresolved reference `agendaContent`.

- [ ] **Step 3: Implement `agendaContent` in `widget/AgendaContent.kt`**

Group by day over `today..today + days - 1` using `EventInstance.occursOn(day)`, which is what puts a midnight-crossing event under both. Within a day: all-day rows first, then timed rows and suggestion rows merged on their start, events before suggestions on a tie. Today drops anything whose `end` is not after `now`. Suggestions come from one `ghostsFor` call with `counted = { goal -> counted(goal, data.events, periodOf(goal, today)).size }`, and each `Ghost` becomes an `AgendaSuggestionRow` on the day of its `at`. `freeHours` is `freeMinutesOn(today, …) / 60`. Truncate to `maxRows` after the whole list is built, then drop any day header left with nothing under it.

- [ ] **Step 4: Run them and watch them pass**

Run: `gradlew.bat testDebugUnitTest --tests "cz.olda.doday.widget.AgendaContentTest"`
Expected: PASS, 12 tests.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget/AgendaContent.kt app/src/test/java/cz/olda/doday/widget/AgendaContentTest.kt
git commit -m "feat: what Agenda's card has to say, as plain rows"
```

---

### Task 2: The three row views and the collection factory

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/AgendaRows.kt`
- Create: `app/src/main/java/cz/olda/doday/widget/AgendaRowsService.kt`
- Create: `app/src/main/res/layout/widget_agenda_day.xml`, `widget_agenda_event.xml`, `widget_agenda_suggestion.xml`
- Modify: `app/src/main/res/values/strings.xml` (the row strings below)
- Modify: `app/src/main/AndroidManifest.xml` (the service)
- Test: `app/src/androidTest/java/cz/olda/doday/widget/AgendaRowsTest.kt`

**Interfaces:**
- Consumes: `AgendaRow` and its three kinds from Task 1; `WidgetPalette.of(dark)` with `card`, `ink`, `quietInk`, `accent`, `accentSoft`, `accentText`, `lines` and `calendar(name).strong`; `loadWidgetData(context, from, to, granted, goalsAuthority, withGoals)` and `oldasDarkSetting(context)`; `EXTRA_EVENT_ID`, `EXTRA_BEGIN`, `EXTRA_ALL_DAY` as the reminder path uses them; `EXTRA_OPEN_TAB` from `widget/WidgetIntents.kt`.
- Produces, all `internal` unless noted:

```kotlin
/** One row as the launcher will inflate it. [today] decides "Zítra" against a weekday name. */
fun agendaRowViews(
    context: Context,
    row: AgendaRow,
    palette: WidgetPalette,
    today: LocalDate,
): RemoteViews

/** The fill-in the row's tap carries into the card's template; null for a day header. */
fun agendaRowFillIn(row: AgendaRow): Intent?

/** Row types, in the order `getViewTypeCount` counts them. */
const val AGENDA_VIEW_TYPES = 3

class AgendaRowsService : RemoteViewsService()   // public, named in the manifest
```

New strings, Czech, in `res/values/strings.xml`:

```xml
<string name="widget_agenda_label">Agenda</string>
<string name="widget_agenda_description">Dnešek a dalších šest dní, s návrhy do volna</string>
<string name="widget_agenda_all_day">celý den</string>
<string name="widget_agenda_until">do %1$s</string>
<string name="widget_agenda_slot">Volno %1$s · cíl</string>
<string name="widget_agenda_goal">%1$s · %2$d min</string>
<string name="widget_agenda_plan">Naplánovat %1$s</string>
<string name="widget_agenda_empty">Do %1$s nic</string>
<string-array name="widget_agenda_weekday_genitive">
    <item>pondělí</item><item>úterý</item><item>středy</item><item>čtvrtka</item>
    <item>pátku</item><item>soboty</item><item>neděle</item>
</string-array>
```

The array is indexed by `DayOfWeek.value - 1` and exists because "Do neděle nic" needs the genitive, which `getDisplayName` cannot give.

- [ ] **Step 1: Write the failing device tests**

In `AgendaRowsTest.kt`, each test applying the row to a real `FrameLayout` with `views.apply(context, parent)` the way `GoalsWidgetTest` does, and reading the `TextView`s:

```kotlin
@Test fun anEventRowShowsItsTimeTitleEndAndPlace()
// 09:00–11:30 "Porada", place "Brno" -> "09:00", "Porada", "do 11:30 · Brno"

@Test fun anEventWithNoPlaceSaysOnlyWhenItEnds()
// -> "do 11:30", with no trailing separator

@Test fun anAllDayRowSaysCelyDenInsteadOfATime()
// -> "celý den" where the time would be

@Test fun aSuggestionRowShowsTheSlotTheGoalAndItsLength()
// 18:00, 90 minutes, "Běh" -> "Volno 18:00 – 19:30 · cíl" and "Běh · 90 min".
// The spec writes that range without spaces; this takes `DayFormats.timeRange`, which every
// other screen uses, so one range cannot be punctuated two ways in one app.

@Test fun aSuggestionsPlusIsLabelledWithItsGoal()
// the + has the content description "Naplánovat Běh"

@Test fun tomorrowsHeaderSaysZitraAndTodayPlusTwoSaysItsWeekday()
// 4 December (tomorrow = true) -> "Zítra" over "pátek 4. prosince";
// 5 December (tomorrow = false) -> "Sobota" over "sobota 5. prosince"

@Test fun anEventRowCarriesTheExtrasThatOpenItsDetail()
// agendaRowFillIn(eventRow) holds EXTRA_EVENT_ID, EXTRA_BEGIN and EXTRA_ALL_DAY

@Test fun aSuggestionsFillInAsksForTheAgendaTab()
// agendaRowFillIn(suggestionRow) holds EXTRA_OPEN_TAB = Destination.AGENDA.name

@Test fun aDayHeaderIsNotClickable()
// agendaRowFillIn(dayRow) is null

@Test fun everyRowTypeDrawsInDarkAsWellAsLight()
// each of the three, with WidgetPalette.of(dark = true), inflates and its texts are non-empty

@Test fun theFactoryStopsAtTheRowCap()   // Review Focus
// a factory over data holding 200 events -> getCount() == AGENDA_MAX_ROWS

@Test fun theFactoryWithoutCalendarAccessCountsNothing()   // Review Focus
// granted = false -> getCount() == 0, so the card's empty view is what shows
```

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.widget.AgendaRowsTest"`
Expected: FAIL — unresolved reference `agendaRowViews`.

- [ ] **Step 3: Write the three row layouts**

`widget_agenda_event.xml`: a time `TextView` (13 sp, weight 700, `android:fontFeatureSettings="tnum"`), a title (14/700), a second line (12/500), and a dot `ImageView` tinted to the calendar's strong colour. `widget_agenda_suggestion.xml`: a container `ImageView` behind a dashed-border drawable tinted `accent` over `accentSoft`, the slot line (11/700, `accentText`), the goal line (13/700), and a 40 dp accent + circle. `widget_agenda_day.xml`: the relative or weekday word (13/700), the full date on the right, and a 1 dp `lines` hairline under both. Every one carries `android:fontFamily="@font/manrope_family"` on its text, as parts one and two do, and no string long enough to depend on fitting.

- [ ] **Step 4: Implement `agendaRowViews` and `agendaRowFillIn` in `AgendaRows.kt`**

Colours through `setTextColor` and `setInt(id, "setColorFilter", …)`, as the four existing providers paint. Times come from `DayFormats.time` and `DayFormats.timeRange`; the day header's date from `DayFormats.dayHeader`, its word from `R.string.tomorrow` when `tomorrow` is true and `DayFormats.dayTitle(date).substringBefore(' ')` otherwise.

- [ ] **Step 5: Implement `AgendaRowsService` and its factory in `AgendaRowsService.kt`**

`onGetViewFactory(intent)` reads `AppWidgetManager.EXTRA_APPWIDGET_ID` and returns an `internal class AgendaRowsFactory(context, appWidgetId)`. `onDataSetChanged()` loads `loadWidgetData(context, today, today.plusDays(AGENDA_DAYS - 1), withGoals = true)` blocking — it already runs off the main thread — and builds one `AgendaContent`; a null load leaves the rows empty. `getCount()` is the row count capped at `AGENDA_MAX_ROWS`, `getViewTypeCount()` is `AGENDA_VIEW_TYPES`, `hasStableIds()` is false, `getLoadingView()` is null, and `getViewAt(i)` returns `agendaRowViews(...)` with `setOnClickFillInIntent` on the row's root from `agendaRowFillIn`. Everything inside the factory is wrapped so a throw cannot reach the launcher.

- [ ] **Step 6: Declare the service in `AndroidManifest.xml`**

```xml
<service
    android:name=".widget.AgendaRowsService"
    android:exported="false"
    android:permission="android.permission.BIND_REMOTEVIEWS" />
```

`BIND_REMOTEVIEWS` protects the service and is not a permission the user grants, so this keeps "no new permission" true.

- [ ] **Step 7: Run them and watch them pass**

Run: `gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.widget.AgendaRowsTest"`
Expected: PASS, 12 tests.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget/AgendaRows.kt app/src/main/java/cz/olda/doday/widget/AgendaRowsService.kt app/src/main/res/layout/widget_agenda_*.xml app/src/main/res/values/strings.xml app/src/main/AndroidManifest.xml app/src/androidTest/java/cz/olda/doday/widget/AgendaRowsTest.kt
git commit -m "feat: one Agenda row, three shapes, and the service that hands them out"
```

---

### Task 3: The card, the provider and the picker entry

**Files:**
- Create: `app/src/main/java/cz/olda/doday/widget/AgendaWidgetProvider.kt`
- Create: `app/src/main/res/layout/widget_agenda.xml`
- Create: `app/src/main/res/xml/agenda_widget_info.xml`
- Modify: `app/src/main/AndroidManifest.xml` (the receiver)
- Test: `app/src/androidTest/java/cz/olda/doday/widget/AgendaWidgetTest.kt`

**Interfaces:**
- Consumes: `agendaContent` from Task 1; `AgendaRowsService` and `AGENDA_VIEW_TYPES` from Task 2; `widgetRequestCode(WidgetKind.AGENDA, appWidgetId)`, `inboxIntent(context)` and `EXTRA_OPEN_EDITOR` from `widget/WidgetIntents.kt`; `loadWidgetData`, `hasCalendarAccess`, `oldasDarkSetting`, `systemDarkOf`; `scheduleWakeAt(context, nextWake(now, events))` and `ensureCalendarWatch(context)` from `widget/WidgetWatch.kt`.
- Produces:

```kotlin
class AgendaWidgetProvider : AppWidgetProvider()   // public, named in the manifest

/** The card, with [content] null when the day could not be read. */
internal fun agendaViews(
    context: Context,
    appWidgetId: Int,
    content: AgendaContent?,
    dark: Boolean,
    noAccess: Boolean,
): RemoteViews
```

- [ ] **Step 1: Write the failing device tests**

```kotlin
@Test fun theHeaderNamesTheDayAndWhatIsFreeOfIt()
// content for 3 December with freeHours 8 -> "Dnes" and "čtvrtek 3. prosince · 8 h volna"

@Test fun aDayWithNothingFreeSaysSoRatherThanZeroHours()
// freeHours 0 -> the header's second line ends "nic volného", reusing widget_today_free_none

@Test fun withNothingAheadTheCardSaysSoNamingTheDay()
// emptyLabel "NOTHING_AHEAD:2026-12-09" -> "Do neděle nic"

@Test fun withoutCalendarAccessTheCardAsksForIt()
// content null, noAccess true -> "Povol Do-day přístup ke kalendáři"

@Test fun withTheCalendarUnreadableItSaysThatInstead()
// content null, noAccess false -> "Kalendář se teď nepodařilo přečíst"

@Test fun theHeadersPlusOpensTheEditor()
// the + carries EXTRA_OPEN_EDITOR, and its description is "Nová událost"

@Test fun theHeaderItselfOpensAgenda()
// a tap on the header carries EXTRA_OPEN_TAB = Destination.AGENDA.name

@Test fun theCardsRequestCodesAreItsOwn()
// widgetRequestCode(WidgetKind.AGENDA, id) differs from every other WidgetKind for the same id
```

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.widget.AgendaWidgetTest"`
Expected: FAIL — unresolved reference `agendaViews`.

- [ ] **Step 3: Write `widget_agenda.xml`**

A `card` `ImageView` with 22 dp corners behind everything, flat. The header: "Dnes" (20/700), the date-and-free line (12/600), and a 40 dp accent + circle on the right. Under it a `ListView` and, as its sibling, the one-line `TextView` the empty view uses.

- [ ] **Step 4: Implement `agendaViews` in `AgendaWidgetProvider.kt`**

Paint the header from the palette, then `setRemoteAdapter(R.id.agenda_list, Intent(context, AgendaRowsService::class.java))` carrying `EXTRA_APPWIDGET_ID`, with `intent.data = Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME))` so two placed cards do not share one adapter. `setEmptyView(R.id.agenda_list, R.id.agenda_empty)`, and `setPendingIntentTemplate(R.id.agenda_list, …)` with `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT` and the Agenda request code — one template for the whole list, which is what makes a row's fill-in intent work.

- [ ] **Step 5: Implement the provider's `render`**

Modelled on `GoalsWidgetProvider.render`: `goAsync`, load `today..today + AGENDA_DAYS - 1` inside `withTimeoutOrNull(8_000)`, update each id on the main dispatcher, then `manager.notifyAppWidgetViewDataChanged(ids, R.id.agenda_list)` so the factory reloads, then `scheduleWakeAt(context, nextWake(…))` and `ensureCalendarWatch(context)`. `onEnabled` starts watching, `onDisabled` stops, `onAppWidgetOptionsChanged` re-renders.

- [ ] **Step 6: Write `agenda_widget_info.xml` and declare the receiver**

`minWidth` 372 dp, `minHeight` 368 dp, `minResizeHeight` 272 dp, `resizeMode="horizontal|vertical"`, `updatePeriodMillis="1800000"`, `android:label="@string/widget_agenda_label"`, `android:description="@string/widget_agenda_description"`, `previewLayout` on API 31+ with a preview image for older launchers, exactly as `goals_widget_info.xml` does both. The receiver mirrors `GoalsWidgetProvider`'s: `exported="false"`, the four actions, and the `android.appwidget.provider` meta-data.

- [ ] **Step 7: Run them and watch them pass**

Run: `gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.widget.AgendaWidgetTest"`
Expected: PASS, 8 tests.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget/AgendaWidgetProvider.kt app/src/main/res/layout/widget_agenda.xml app/src/main/res/xml/agenda_widget_info.xml app/src/main/AndroidManifest.xml app/src/androidTest/java/cz/olda/doday/widget/AgendaWidgetTest.kt
git commit -m "feat: Agenda on the home screen, header and scrolling list"
```

---

### Task 4: Into the refresh plumbing

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/widget/WidgetRefresh.kt` (`WIDGET_PROVIDERS`)
- Modify: `app/src/main/java/cz/olda/doday/widget/WidgetWatch.kt` (`WATCHING_PROVIDERS`)
- Test: `app/src/androidTest/java/cz/olda/doday/widget/WidgetRefreshTargetsTest.kt`

**Interfaces:**
- Consumes: `AgendaWidgetProvider` from Task 3.
- Produces: nothing new. `refreshWidgets` already reaches every provider in `WIDGET_PROVIDERS`, which is what carries the Settings change and the goal poke, and `startWatching`/`stopWatching` already count `WATCHING_PROVIDERS`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun everyWidgetProviderInTheManifestIsAThingRefreshReaches()
// the receivers the package manager reports for this app, filtered to .widget.*WidgetProvider,
// are exactly WIDGET_PROVIDERS — so a sixth widget cannot be forgotten the way this one could

@Test fun agendaIsWatchedForCalendarChanges()
// WATCHING_PROVIDERS contains AgendaWidgetProvider::class.java
```

- [ ] **Step 2: Run them and watch them fail**

Run: `gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.widget.WidgetRefreshTargetsTest"`
Expected: FAIL — the manifest has six providers and `WIDGET_PROVIDERS` names five.

- [ ] **Step 3: Add `AgendaWidgetProvider::class.java` to both lists**

- [ ] **Step 4: Run them and watch them pass**

Run: `gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.widget.WidgetRefreshTargetsTest"`
Expected: PASS.

- [ ] **Step 5: Run both suites whole**

Run: `gradlew.bat testDebugUnitTest` then `gradlew.bat connectedDebugAndroidTest`
Expected: both green, nothing skipped.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/cz/olda/doday/widget/WidgetRefresh.kt app/src/main/java/cz/olda/doday/widget/WidgetWatch.kt app/src/androidTest/java/cz/olda/doday/widget/WidgetRefreshTargetsTest.kt
git commit -m "feat: the calendar's changes reach Agenda too"
```

---

### Task 5: What the documents now say

**Files:**
- Modify: `docs/design.md` (the Open question on the five widgets, the Phase 7 roadmap row, The home screen)
- Modify: `docs/superpowers/specs/2026-12-03-widgets-design.md` (the Status line and Task order's item 9)

- [ ] **Step 1: Close the Open question**

The five-widget bullet becomes done: all five built, Agenda on 5 December in `plans/2026-12-05-widgets-part-three.md`, with a line on what the collection is built from and why it is not `RemoteViewsCompat` (D1 above).

- [ ] **Step 2: Record the four decisions**

A short "Carried out of the widgets" entry in `docs/design.md` holding D1 to D4 in Olda's own terms, and anything the build found that the plan did not predict.

- [ ] **Step 3: Update the spec's status**

"four of the five built" becomes five, and Task order's item 9 is marked done with the plan that did it.

- [ ] **Step 4: Write Olda's check note**

In plain Czech, in the final message, not in a file: which widget to place, what it should say at this moment on his own calendar, what each tap should open, and what to try — scrolling it, resizing it from 4×4 down to 4×3, adding an event in Google Calendar on the laptop and watching the list catch up, and switching dark mode in Nastavení.

- [ ] **Step 5: Commit**

```bash
git add docs/design.md docs/superpowers/specs/2026-12-03-widgets-design.md
git commit -m "docs: all five widgets are on the home screen"
```
