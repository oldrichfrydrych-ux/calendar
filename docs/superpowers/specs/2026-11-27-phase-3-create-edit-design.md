# Phase 3 — Create + edit — design

27 November 2026. Decided with Olda in conversation; his words are marked as his, everything
else is my proposal unless it says otherwise.

## Intent

Do-day can read Olda's calendar and cannot change it. Everything he actually *does* with a
calendar — book a dentist, move a gym session, cancel one Tuesday's meeting — still happens in
Google Calendar, which means Do-day is a nicer window onto someone else's app. Phase 3 is where
that stops.

The measure, from `docs/design.md`: **a week of creating every event here**, with quick-add
getting his typical phrases right. If he still reaches for Google Calendar to type something,
the phase has failed regardless of what works.

The why underneath: his routine is dense and repeating, so the risk is not that writing is hard
but that writing is *careless*. One silent rewrite of a weekly series would cost the trust the
previous two phases built.

## Goals

1. **An editor sheet rising out of the + button**, with a quick-add line at the top, what the app
   understood from it, and the fields underneath.
2. **A Czech quick-add parser**, pure Kotlin, whose vocabulary comes from the lines Olda actually
   types (below).
3. **Create, edit and delete events** in any calendar he has ticked.
4. **Every edit or delete of a repeating event asks** which occurrences it touches — this one,
   this and all following, or all — with the three different provider writes behind it. *(Olda's
   decision.)*
5. **Resize an event by dragging its bottom edge in Den**, snapping to fifteen minutes with a
   tick per step; the drag previews and the question comes after the finger lifts. *(Olda's
   decision.)*
6. **A reminder per event** in the sheet, and reminders that obey Do-day's own calendar ticks
   rather than the provider's visible flag — the item carried out of Phase 1 and assigned here.
7. **Undo on delete**, for a few seconds, as ticking a task will have.
8. **Simple repeats** settable in the sheet: none, daily, weekly, monthly.
9. **A line with no calendar chosen becomes an Inbox item**, and Phase 3 builds just enough Inbox
   to hold it. *(Olda's decision, and an extension of the original design, which could only make
   events.)*
10. **Czech words for everything newly visible**, including the inherited `Repeat` labels, which
    are English today and have no call sites yet.

## Non-goals

- **The real Inbox** — goals, progress rings, free-time bars, suggestions in gaps. Phase 4. This
  phase adds the interface, a local stand-in and a plain list, and nothing else.
- **Dragging an event to another time or day.** The roadmap says resize; dragging across the grid
  is Plán's gesture and arrives with Phase 5.
- **Complicated recurrence** — "every second Tuesday", counts, end dates, editing a single field
  across a series. Those stay in Google Calendar; `Repeat` covers the four frequencies it covers.
- **Guests, attendees, availability, multiple reminders per event.**
- **English quick-add and `#calendar` tags.** Both were my inventions in the roadmap and the
  earlier design; Olda's own lines contain neither.
- Tasks with checkboxes (Phase 6), widget restyle and baseline profile (Phase 7).

## Anti-goals

- **A silent rewrite of a series.** The worst thing this phase could ship: one tap changing every
  Tuesday for the next year with nothing on screen saying so. The inherited engine does exactly
  this today, which is why Goal 4 is the phase's spine rather than a detail.
- **A capture box that loses what you typed.** If a line cannot become an event it has to become
  something — hence the Inbox slice — and a delete has to be undoable.
- **A parser that guesses and saves anyway.** What it understood is on screen, in the fields,
  before anything is written. A wrong guess he can see is a correction; a wrong guess he cannot
  is a wrong event in his calendar.
- **Two buzzes per event.** Do-day is not his only calendar app. No reminder is added unless he
  asks for one, and an unticked calendar may never notify.
- **A dialog in the way of ordinary work.** The scope question appears only for repeating events.
  A one-off event saves with no question at all.

## Constraints

- `CLAUDE.md`: Kotlin + Compose + Material 3, one module, Czech user-facing text only in
  `res/values/strings.xml`, English identifiers, no `android.*` or `Context` in the parser or any
  other core logic, every animation on Quick / Move / Playful from `ui/motion/Motion.kt`,
  smoothness judged in a release build, works with "Remove animations" on, nothing new in
  `libs.versions.toml` without asking, small files with one job.
- `WRITE_CALENDAR` is declared in the manifest and **never requested**: `ui/permission/
  CalendarPermission.kt` checks and launches `READ_CALENDAR` only, and nothing in `app/src`
  mentions the write permission. Granting one permission of a group has not implied the others
  since Android 8, so `resolver.insert` would throw `SecurityException` on the very first save.
  Phase 3 requests it; because `READ_CALENDAR` is already granted from the same group, the system
  grants it without showing a dialog, so this is a line of code rather than a screen.
- **There is no write seam.** `EventSource` — the interface every screen reads through, and the
  one `FakeEventSource` implements — has `instances`, `calendars` and `changes` and nothing else;
  `loadDraft`, `save` and `delete` exist only on the concrete `CalendarRepository`, which holds a
  `Context`. Test-first is not optional here, so the seam is part of the phase: see **How it is
  tested**.
- The inherited engine, which this phase extends rather than replaces:
  - `EventDraft(eventId, calendarId, title, location, description, allDay, start, end, repeat, rawRrule, reminderMinutes)` — note `reminderMinutes` defaults to 10, which Goal 6 changes to "none" for a new draft.
  - `CalendarRepository.loadDraft(eventId)` loads the **series**, `save(draft)` writes the series (creating when `eventId` is null), `delete(eventId)` deletes the series. Reminders are rewritten wholesale on each save.
  - A recurring event must carry `DURATION` and no `DTEND`, or the provider rejects it — already handled in `save`, and the new writes must keep doing it.
  - `Repeat(label, rrule)` covers NONE / DAILY / WEEKLY / MONTHLY / YEARLY with English labels.
- Phase 1 and 2's motion must survive: the row-to-detail shared element, the Měsíc and Týden
  zoom, the two back invariants pinned by `BackBehaviourTest` and `MonthZoomTest`.
- The Inbox is the task app's in the long run, so Do-day codes against `InboxSource` and keeps
  its stand-in behind that interface, exactly as `CLAUDE.md` requires.

## Approaches

**The editor.** Three ways were open:

- **One sheet for everything** — quick-add line, parsed fields, save; the same sheet whether the
  event is new or being edited. **Chosen**, because `docs/design.md` → Motion already specifies
  this sheet's motion ("The editor sheet grows out of the + button; keyboard and sheet move
  together", `sharedBounds` + `imePadding`) and the quick-add colouring that goes with it, and
  because one path means one set of validation and one place where the scope question is asked.
  Note for the builder: `docs/mockups/screens.png` holds the six settled screens and **no
  editor**, so there is no picture of this sheet. `docs/screenshots/editor.webp` is the ancestor
  app's editor — useful only as a list of the fields a calendar editor needs, never as the look,
  which is Option 2 like everything else.
- A separate inline quick-add bar plus a full editor screen for details: two code paths, two
  places to get the scope question right, and the + button's motion loses its destination.
- A full-screen editor in Google's style: more room than the fields need, and it would replace a
  sheet growing from the button with a screen replacing a screen.

**The scope question.** A small Material dialog, owned by whichever screen triggered the write,
driven by one `EditScope` enum (`OCCURRENCE`, `THIS_AND_FOLLOWING`, `ALL`) that the repository
takes as a parameter. **Chosen** over putting the choice inside the sheet, because the same
question has to appear for a drag in Den and for a delete from the detail screen, neither of
which goes through the sheet.

**The parser.** Ordered recognisers over the raw line, each consuming the span it matched, with
the title being whatever text is left. **Chosen** over one big regex: Olda's own lines put the
title first in two cases out of three and last in the other, so "what is left" is the only rule
that fits, and per-span results are what the design's colouring of recognised words needs.

## The how, as decided

### Quick-add

Olda's own three lines, which are the parser's specification:

```
zítra v 15 porada
gym v pondělí 18-19:30
zubař 3.12. v 9
```

| What | Recognised as | From his lines |
| --- | --- | --- |
| `dnes`, `zítra`, `pozítří` | that day | `zítra` |
| `v pondělí` … `v nedělí`, and the bare weekday | the next such day not yet started | `v pondělí` |
| `3.12.`, `3. 12.`, `3.12.2026` | that date; without a year, the next one ahead | `3.12.` |
| `v 15`, `v 9`, `15:30` | a start time | `v 15`, `v 9` |
| `18-19:30`, `18–19:30` | a start and an end | `18-19:30` |
| `na 1 h`, `na 90 min` | a length | my addition, cheap to keep |
| everything left over | the title, trimmed | `porada`, `gym`, `zubař` |

Defaults where a line is silent: **one hour** when no end and no length are given; **the next
occurrence** of a bare `d.m.` date. For a weekday name the rule is about the resulting *start
instant*, not the day: the nearest such weekday whose start has not already passed — so
`v pondělí 18` typed on Monday morning means today, and the same line typed on Monday evening
means next Monday. The weekday recogniser therefore needs the time recogniser's result, which
is the one ordering dependency in the parser. Where a line gives both a range and a length
(`18-19:30 na 1 h`), **the range wins** and the length is dropped: it is the more specific of the
two. The parser takes the clock as a parameter — it never reads it — so every rule above is
testable at a fixed instant.

The sheet shows what it understood in the fields, and the recognised words are coloured in the
line with the small pop `docs/design.md` → Motion already specifies. That row also promises that
tapping a coloured word "fades it back to plain text": doing so un-recognises that span, which
re-parses the line without it, so the word becomes part of the title and whatever field it fed
falls back to its default. That is how a wrong guess is corrected without retyping the line.

### The sheet

Top to bottom: the quick-add line, then the fields it filled in — all-day, start, end, repeat,
reminder, calendar, place, notes. That is `EventDraft`'s own shape, which is also the field list
the ancestor's editor had, in the Option 2 look.

- **The calendar field starts empty, every time.** *(Olda's decision: "always pick; if none is
  given, the event goes to the Inbox".)* Nothing is remembered, and saving with it empty is not
  an error — it is how an Inbox item is made. Capture is therefore the cheap default and
  committing to a calendar is the deliberate act, which is the opposite of most calendar apps and
  is what he asked for. The one tap it costs per event is the price of that, knowingly paid.
- **The picker offers only calendars that can be written to** — `DeviceCalendar.writable` already
  says which, and the Settings sheet already marks the others "jen pro čtení". A ticked read-only
  calendar is otherwise reachable and the save would fail at the provider.
- **Reminder**: none (the default for a new event), at the time, 10 minutes, 30 minutes, 1 hour,
  1 day. One reminder per event, as `EventDraft` models.
- **Repeat**: none, daily, weekly, monthly, yearly. Yearly is in the list because `Repeat` has it
  and because a birthday opened in the sheet has to be able to show what it is.
- **Editing uses the same sheet without the quick-add line.** The line is a capture tool for
  something that does not exist yet; left on an edit, typing in it would re-parse and overwrite
  fields — including a series' own — which is the careless writing this phase exists to prevent.
- **An edit opens from the detail screen**, by a button there, and the sheet grows out of that
  button exactly as it grows out of +. `docs/design.md` → Motion has a row for "Add" only, so
  this phase adds one for "Edit" rather than leaving the builder to invent motion the rules say
  he may not invent.

### Writing a repeating event

| Choice | What happens in the provider |
| --- | --- |
| This occurrence | a new event row marked as an exception to the series (`ORIGINAL_ID` + `ORIGINAL_INSTANCE_TIME`), which is why every screen already carries `beginMillis` |
| This and all following | the original series truncated with `UNTIL` just before this occurrence, then a second series created from this occurrence with the new details |
| All events | the series row updated — what `save` does today |

Delete takes the same three, with the first cancelling one occurrence rather than deleting a row.
A non-repeating event asks nothing.

Three things the builder must get right here, because each one is a silent wrong write:

- **The draft has to be moved onto the occurrence that was tapped before the sheet shows it.**
  `loadDraft` returns the *series*, whose `DTSTART` may be months earlier: open the 2 December
  occurrence of a weekly event that started in September and the sheet would say September. The
  screens already carry `beginMillis` for exactly this reason. So the sheet is given the series
  draft shifted to the tapped instant, keeping the length, and an `OCCURRENCE` write uses that
  instant as the one it replaces — never the series' own start.
- **A recurrence more complicated than the four frequencies must survive a split.**
  `Repeat.fromRrule("FREQ=WEEKLY;BYDAY=TU,TH")` answers `WEEKLY`, so the sheet shows "every
  week" and a `THIS_AND_FOLLOWING` write that rebuilt the rule from that answer would quietly
  drop `BYDAY`, `INTERVAL` and `COUNT`. The tail series therefore carries `rawRrule` across
  verbatim, changing only its start, unless Olda actually touched the repeat field — in which
  case the simple rule he chose is what he gets, because he chose it.
- **How an exception is inserted is the builder's to verify, not mine to assert.**
  `ORIGINAL_ID` with `ORIGINAL_INSTANCE_TIME` is one route; for an app that is not a sync
  adapter the documented one is an insert into `Events.CONTENT_EXCEPTION_URI` with the series id
  appended. Check it against the provider before planning around either, and note that an
  all-day occurrence's instance time is UTC midnight while a timed one is local.

### The drag in Den

The capsule's bottom edge follows the finger, snapping to fifteen minutes with a tick per step.
On lift it settles at the new length and, if the event repeats, the scope dialog opens with "this
occurrence" pre-selected; cancelling springs the capsule back to its old length on Playful.
Nothing is written before the answer.

Limits: fifteen minutes is also the shortest an event can be dragged to, the edge cannot be
pulled above its own start, and the drag stops at midnight rather than spilling into the next
day — a multi-day event is not something to build by dragging. All-day capsules and events that
already span days have no resize handle at all.

### The Inbox slice

`InboxSource` with a local stand-in, and the "Brzy" placeholder in the Inbox tab replaced by a
plain list: title, length, and the day and time if the line mentioned one, held as a *wish*
rather than a commitment — which is what Phase 5's Plán exists to turn into real time. No goals,
no bars, no suggestions, no dragging; Phase 4 builds those on a store that already holds his
captures.

Two things an item can do, because a list that can only grow is a worse box than no box:
**tapping one opens the editor sheet with its title, length and wished-for day filled in**, so
picking a calendar there turns it into a real event and removes it from the Inbox; and an item
can be deleted outright.

### Smaller calls, mine unless Olda says otherwise

- **A new event gets no reminder** until he sets one, so `EventDraft`'s default of ten minutes
  becomes "none" for a new draft. An edited event keeps whatever it had.
- **Delete offers Undo** for about five seconds, and *holds the write* for that long rather than
  deleting and rebuilding on Undo: the row folds away at once, as `docs/design.md` promises for a
  ticked task, and the provider is touched only when the snackbar expires. Deleting first would
  mean recreating an event from what Do-day happens to model, losing its id, its sync identity
  and anything it does not — and for a `THIS_AND_FOLLOWING` delete it would mean restoring the
  original `UNTIL` as well. Holding is both simpler and honest. If the app is killed inside those
  five seconds the event simply survives, which is the safe direction.
- **The + button prefills the day**: on Den the day on screen at the next full hour, in Měsíc and
  Týden the selected day, in Agenda today. The quick-add line always starts empty.
- **`Repeat`'s labels move to `strings.xml` in Czech** before the sheet shows them, and so does
  `reminderLabel()` in `data/Settings.kt`, which is the other inherited English display string
  this phase makes visible. Both have no call sites today, which is why nobody has noticed.
- **The reminders fix has two parts the builder should expect.** `ReminderNotifications` must
  read Do-day's ticks from `SettingsStore`, which suspends, from inside a `BroadcastReceiver`
  that has no scope — so `goAsync` — and its alert query needs `CALENDAR_ID` in the projection
  before it can filter on anything at all.
- **A line Do-day cannot understand at all** still saves: the whole line becomes the title, with
  the prefilled day and time, and nothing is lost.

## How it is tested

Test-first is a project rule, and today nothing can fake a write: `EventSource` has no write
methods and `FakeEventSource` therefore cannot stand in for one. So the seam comes first, before
any screen:

- **An `EventWriter` interface** beside `EventSource` — `loadDraft`, `save(draft, scope)`,
  `delete(eventId, beginMillis, scope)` — implemented by `CalendarRepository` and faked in
  `sharedTest` beside `FakeEventSource`. Every sheet, dialog and drag test then runs against the
  fake, and the parser and the scope arithmetic are pure and need no fake at all.
- **Device tests never write to Olda's real calendars.** `connectedDebugAndroidTest` runs on his
  phone against his own Google accounts; a test that creates or deletes there would be editing
  his life. The write tests that must touch the provider create a throwaway local calendar with
  `createLocalCalendar()`, write into that, and remove it afterwards.
- The three scope writes are where the provider's own behaviour has to be checked rather than
  assumed, so they get device tests against that throwaway calendar: an exception appears as one
  changed occurrence with the rest of the series intact; a split leaves two series meeting at the
  right instant with the tail keeping its original rule; and "all" changes every occurrence.

## Done when

Judged on Olda's phone, in a release build:

- A week in which every new event he makes is made in Do-day, Google Calendar untouched for
  writing.
- The three lines he gave as examples, typed into the quick-add box, produce the event he meant
  without a correction.
- A weekly routine event edited, moved and deleted one occurrence at a time, with the series
  intact afterwards — checked in Google Calendar, which is the other app that reads the same
  provider.
- A line captured with no calendar is in the Inbox list and can be turned into an event from
  there.
- An unticked calendar does not buzz.

## What is left to the builder

- The Czech wording of the scope dialog, the Undo snackbar and the sheet's labels — all of it new
  `strings.xml` entries, phrased in Czech by the builder and checked by Olda on the phone.
- Whether `od 18 do 19:30` joins the range forms. Olda did not type it; it is cheap if it falls
  out of the same recogniser.
- Where the scope dialog composable lives, and how it is driven, as long as one `EditScope`
  reaches the writer.
- How an exception is actually inserted — the two candidate routes are named above; verify
  against the provider first.
- How the Inbox stand-in stores its items (DataStore, a file, or an in-memory list that survives
  process death badly) — Phase 4 replaces it, so the cheapest honest thing wins.
- The row design of the Inbox list, within the Option 2 look.
- Which colour a recognised word takes in the quick-add line, from the existing palette.
- What the sheet does when the provider refuses a write — a rare case, but it must not look like
  a save.
- Whether the sheet's start and end use Material's own pickers or something plainer; the design
  has no opinion as long as a time can be set in two taps.
