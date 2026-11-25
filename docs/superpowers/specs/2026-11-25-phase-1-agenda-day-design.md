# Phase 1 · Agenda + Day — design

**Date:** 2026-11-25
**Spec:** `docs/design.md`
**Follows:** Phase 0 (`docs/superpowers/plans/2026-11-24-phase-0-setup.md`), complete.

## Intent

Do-day currently has a name, a theme and four tabs over empty placeholder screens. Phase 1 puts
real events behind two of them, so that Olda can read his day in Do-day instead of opening Google
Calendar.

The roadmap's test for this phase is behavioural, not a feature list: **a week of reading the day
here instead of Google Calendar**, with the swipes and the detail transition feeling smooth in a
release build. Everything below serves that.

## Why now

Phase 0 deliberately stripped the app to a shell. Until events appear, Do-day is not usable for
anything, and nothing about the look or the motion can be judged against real content — a day of
real events is a very different thing to lay out than a placeholder word. Phase 1 is also the
first phase that touches the calendar engine in anger, so it is where the engine's shape gets
tested against the new screens.

## Goals

1. **Agenda** shows one continuous list: today, tomorrow and onward, each day's events under its
   date. This is home, and it is where a week of real use happens.
2. **Day** shows an hour grid for one day, with a week strip above it, the current time marked,
   and a swipe to the next or previous day.
3. **Event detail** opens full screen from either, growing out of the row or capsule it was
   tapped on, and shrinking back on a back swipe.
4. **A Settings sheet** lets Olda choose which of the phone's calendars Do-day shows and which of
   the seven Option 2 colours each one takes, and switch reminder notifications on or off.
5. **The app can ask for calendar permission.** Without this nothing else in the phase is
   reachable.
6. **Reminder notifications work again.** The app asks for notification permission, reminders
   post, and tapping one opens that event. They have been silent since Phase 0.
7. **The bottom bar slims as the day scrolls.** Labels fold away on the way down and return on
   the way up; in Day the week strip tucks under the title.

## Non-goals

Deliberately not in this phase, each with where it does belong:

- **Creating or editing events.** Phase 3. Event detail is read-only here, including no delete.
- **Week and Month views**, and the Day / Week / Month switch at the top of Kalendář. Phase 2.
  In Phase 1 the Kalendář tab shows the Day view alone, with no switch.
- **Tasks with checkboxes** in Agenda and Day. Phase 6, when the task app shares its data.
- **Inbox ghost capsules** in the gaps. Phase 4.
- **The Agenda summary header** — event count, free hours, day bar. Decided below.
- **Dragging an event's edge to change its length.** Phase 3.
- **The widget restyle** and a baseline profile. Phase 7.

## Anti-goals

Things that would make this phase a failure even if every goal above were met:

- **A day that is slower to read than Google Calendar.** If Olda has to think about where to look,
  the phase has failed regardless of how correct the data is.
- **Events that are silently missing or silently wrong.** A calendar app that quietly drops an
  event is worse than no calendar app, because it is trusted. Recurring events, all-day events and
  events crossing midnight are the usual places this goes wrong, and they are explicitly in scope.
- **Scrolling that stutters.** Judged in a release build, as `CLAUDE.md` requires.
- **A second place where colours or settings live.** Phase 0 put every colour behind theme tokens;
  Phase 1 must not start a parallel set. This is why reminders and calendars share one Settings
  sheet rather than each getting their own surface.

## Constraints

From `CLAUDE.md` and `docs/design.md`, unchanged:

- Kotlin, Compose, Material 3 from the stable BOM, one `app` module, Gradle Kotlin DSL.
- Code identifiers in English; every user-facing string in `res/values/strings.xml`, in Czech.
- All motion through `Motion.quick()`, `Motion.move()`, `Motion.playful()`. No hand-picked
  durations. Animations interruptible; nothing waits on an animation to save or navigate.
- The app must work with Android's "Remove animations" on.
- Core logic stays free of `android.*` imports and `Context`, ready for Windows. Calendar storage
  stays behind its existing interface.
- Test first. A task is done when `gradlew.bat testDebugUnitTest` and, with the phone connected,
  `gradlew.bat connectedDebugAndroidTest` pass.
- Ask Olda before adding any library.

Carried in from Phase 0's review (`docs/design.md` → Carried out of Phase 0 into Phase 1):

- The permission request is Phase 1's to build; until it exists the widget shows no events and
  reminders cannot post.
- `data/Settings.kt` still holds English display strings with no call sites, and
  `CalendarRepository.createLocalCalendar` names its account "Expressive Calendar". Both become
  user-visible the moment a screen reads them, so Phase 1 fixes whichever it touches.
- The device test suite fails spuriously about one run in four. Re-run before believing it red.

## What already exists

Phase 1 is mostly screens: the engine beneath them is already there and is kept.

- `CalendarRepository.instances(from, toExclusive)` returns `EventInstance` occurrences —
  recurring events already expanded — each with title, location, description, all-day flag, start
  and end as `LocalDateTime`, the calendar's colour, and `beginMillis`. `EventInstance` also
  carries `firstDay`, `lastDay` and `occursOn(day)`, which handle the end-exclusive midnight case.
- `CalendarRepository.changes()` is a `Flow` that fires whenever anything on the phone edits a
  calendar, so the screens can stay live without polling.
- `CalendarRepository.calendars()` returns every `DeviceCalendar` with its name, account, colour,
  writability and visibility.
- `HolidayRepository` fetches Czech holidays from Nager.Date and caches them per country and year.
- `SettingsStore` already persists `hiddenCalendarIds`, plus week start and the other preferences,
  in DataStore.
- Phase 0's theme (`DoDayColors`, `CalendarColor`, `DoDayType`, `DoDayShape`), motion tokens and
  app shell.

## Approaches

### How Do-day learns which calendars to show

Olda's phone has fourteen calendars, twelve of them visible, including four overlapping holiday
calendars and TickTick's. He wants six: both Gmail accounts, *Our calendar - 💖*, Viki's,
*VŠFS - rozvrh* and *Nový optimální týden*.

1. **A Calendars sheet in Phase 1.** Tick which calendars show; pick each one's colour from the
   seven. Costs perhaps a third of the phase, and is the only honest home for per-calendar colour.
2. **Hard-code the six for now.** Fastest, but writes Olda's account names into the app and makes
   every change a code change.
3. **Follow what is visible in Google Calendar.** No new UI, but Olda wants the holiday calendars
   visible there and hidden here, so the two cannot agree.

**Chosen: 1**, by Olda. Option 3 is ruled out by the holiday calendars; option 2 defers a decision
that per-calendar colour forces anyway, since the seven Option 2 colours have no counterpart in
the phone's own colour for a calendar.

### What Agenda shows in this phase

The spec describes Agenda as a summary header over a continuous list. Two of the header's four
pieces cannot exist yet: tasks arrive in Phase 6, and free hours needs working hours, which is
still an open question in the spec.

1. **Just the list.** The header waits until it can be whole.
2. **The list plus a partial header** — event count and day bar now, the rest later. Requires
   settling working hours now.

**Chosen: 1**, by Olda. The header lands once rather than growing in pieces, and the working-hours
question stays open until Phase 4 actually needs it.

## Decisions Olda made

- The six calendars above are what Do-day shows by default. Holidays come from Do-day's own
  source, not from Google's four holiday calendars. TickTick's calendar stays hidden; tasks arrive
  properly in Phase 6.
- The Settings sheet is part of Phase 1.
- Agenda in Phase 1 is the list alone, with no summary header.
- **The bar slims on scroll in this phase**, rather than waiting for the polish phase. It is the
  spec's own motion, Phase 1 is the first phase with anything scrollable, and deferring it means
  reopening both screens later.
- **Reminder notifications come back in this phase**, overruling the proposal to leave them out.
  This is what brings the notification permission and the Settings sheet's reminders switch into
  scope, and with them the deep link from a notification into event detail.
- Proposed colour mapping, accepted: `oldrich.frydrych@gmail.com` → Personal,
  `oldassss@gmail.com` → Work, *Our calendar - 💖* → Family, `cizikova.viki@gmail.com` → Home,
  *VŠFS - rozvrh* → Study, *Nový optimální týden* → Tasks.

## My calls

Stated so Olda can overrule any of them; none was agreed in conversation.

- **The Settings sheet opens from an icon at the top-right of Agenda.** There is no Settings tab
  in the design and spending one of the four on this would be wrong.
- **Do-day's own tick list is the only authority on which calendars show.** `instances()` today
  filters on the provider's `VISIBLE` flag, which is the checkbox in the Google Calendar app —
  so the engine already quietly does the thing approach 3 was rejected for. That filter comes
  out. A calendar ticked in Do-day shows even when Google Calendar has it unchecked, and the
  sheet lists every calendar on the phone. All six of Olda's are visible and syncing today, so
  nothing is broken now; this designs out the silently-empty calendar, which is an anti-goal.
- **Visibility is stored as an allow-list**, not the existing `hiddenCalendarIds` exclusion set.
  A calendar Do-day has never seen starts **hidden**, so Google adding a holiday calendar on its
  own cannot quietly put it in the day. The six above are seeded on first run by matching names.
- **Per-calendar choices are keyed by the provider's calendar id**, with a re-seed by name when
  none of the stored ids still exist — which is what happens after removing and re-adding a
  Google account, or restoring to a new phone. Name alone cannot be the key: Olda has three
  calendars called "Holidays in Czechia" and two called "oldassss@gmail.com".
- **Colour defaults are assigned, not asked for.** A calendar Do-day has not seen before gets the
  nearest of the seven by hue, so it looks reasonable before it is touched.
- **Dates and times are formatted in Czech explicitly, not from the device locale.** Olda's phone
  is `en-CZ`, so the device default would render "Monday 1 December" inside an otherwise Czech
  app. The week starts on Monday. This is pure logic, unit-testable, and Windows-ready.
- **Multi-day and all-day events appear in Agenda under every day they cover**, not only the
  first. Being three days into a trip and seeing nothing about it is the failure this phase is
  measured against.
- **A calendar's colour wins over Google's per-event colour override.** The design maps colours
  per calendar onto the seven; honouring per-event colours would need a second mapping and would
  break the one the sheet shows.
- **Agenda is anchored at today and scrolls back into the past** as well as forward.
- **Day has a way home:** tapping the Kalendář tab again returns it to today, which matters
  because the shell restores whichever day was last shown.
- **Event detail is addressable by event id and begin time** and can load itself with no list
  behind it, so a notification can open it directly. That is a second way in, without a row to
  grow out of, which the transition work has to tolerate.
- **The + button is visibly dimmed and inert until Phase 3**, rather than looking live and doing
  nothing for two phases.
- **The phase ends with a Phase-0-style "check on the phone" task.** The week of real use that
  the roadmap asks for happens after the plan closes and is tracked outside it.
- **Event detail is read-only**, with no delete. Deleting belongs with the editor in Phase 3, and
  a delete with no undo and no edit beside it is a trap.
- **The Day grid covers a full 24 hours**, scrollable, opening scrolled to the current time. The
  spec fixes 8:00–20:00 for the Week view only, and an event outside those hours must not be
  invisible.
- **Overlapping events share the width** of their column, side by side, as every calendar app
  does. Events that merely touch at the edges do not count as overlapping.
- **All-day and multi-day events sit in a strip above the hour grid**, not stretched across it.
- **Agenda loads a rolling window** — some weeks around today — and extends as Olda scrolls,
  rather than loading a year up front.
- **One store feeds both screens.** Agenda and Day show the same events two ways, so they share a
  single source backed by `CalendarRepository` and `SettingsStore`, rather than each fetching.
- **The permission request is a screen shown in place of the tab content** until access is
  granted, not a dialog over an empty Agenda.
- **The Kalendář tab shows the Day view with no switch.** The Day / Week / Month control appears
  in Phase 2 when there is something to switch to.
- **Any English user-facing string Phase 1 touches moves to `strings.xml` in Czech**, including
  `reminderLabel` and the enum labels in `Settings.kt` if the Calendars sheet reads them.

## What is left to the builder

- How the shared element transition is wired between a row or capsule and the detail screen, and
  how predictive back is hooked to it.
- The exact layout algorithm for overlapping events, and the thresholds at which a capsule stops
  showing its time or its title.
- Whether the week strip and the Day grid share a pager or scroll independently.
- How far the rolling window extends and when it grows.
- Where the holiday source is read and how a holiday is drawn in each screen.
- Caching: how instances are kept between tab switches, and how `changes()` invalidates them.
- How the nested scroll connection reaches `FloatingBar`, and what it does to `BarGeometry`'s
  existing font-scale path and the two tests that cover it.
- Where the reminders switch sits inside the Settings sheet, and how the notification permission
  is asked for without a second permission screen.
- The shape of the tests, beyond the project rule that each task starts with a failing one.

## Libraries

None to add. The builder check confirmed `SharedTransitionLayout` comes with the Compose BOM's
animation artifact, Navigation Compose is already 2.10.2 (past the 2.8 the spec needs for
predictive back and shared elements), `enableOnBackInvokedCallback="true"` is already on the
application, and `lifecycle-viewmodel-compose` is already a dependency for the shared store.
