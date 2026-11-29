# Phase 4 — Inbox — design

29 November 2026. Olda handed the decisions over — *"vlastní odhad"* — so **everything in this
document is my call**, and the places where a reasonable person would decide differently say so.
Nothing here is something he agreed to.

A fresh builder read the first draft and found eleven things it could not be built from. The
answers are in place below; two of them removed something I had put in.

## Intent

The Inbox tab is the one screen in Do-day that is still a stand-in: Phase 3 gave it a list
because a captured line had to go somewhere. What the roadmap asks for is the screen that makes
the app worth opening on a Sunday evening — *Pravidelně* (the things he means to do every week or
every month, with how far he has got), *Někdy* (things with a length and no time), free time in
the week as bars, and a suggested slot for whatever is still missing.

The why underneath, and the reason this is not a task list: **his routine is already in his
calendar and he cannot see whether he is keeping it.** From the Phase 2 design, his real week
holds Gym, "10 minut pro sebe", "Ráno · Matematika", "Týdenní audit", "Lepší život" and "NW
Plan" — booked events, on his own calendars, which no screen in this app counts. "Gym twice a
week" is a thing he either did or did not do, and today the only way to know is to look at seven
days and count.

## Goals

1. **A goal is a name, a length, and how often**: "Gym, 90 minutes, twice a week". Kept behind
   `InboxSource`, because the Inbox becomes the task app's in Phase 6.
2. **Progress is counted from the calendar he already keeps**, not from anything he has to tick
   in Do-day — so a gym session booked in Google Calendar on his phone counts the moment it
   exists.
3. **A goal row can show what counted.** The number is never the whole answer: the events behind
   it are one tap away, because a count he cannot explain is a count he cannot trust.
4. **One suggested slot per short goal**, in a gap that genuinely fits, preferring the time of day
   that goal has actually been at before — and saying plainly when nothing fits.
5. **Accepting a suggestion opens the editor, prefilled.** It never writes by itself.
6. **Free time this week as seven bars**, from the window he set in Nastavení.
7. ***Někdy*** keeps what Phase 3 built: a line with a length, tappable into the editor, with its
   own delete.
8. **A goal can be changed and deleted**, because the whole phase rests on him typing a word that
   matches his own titles, and the first one he types will be wrong.

## Non-goals

- **Dragging an Inbox item into a gap.** That is Plán, and Phase 5's whole subject.
- **"Najít čas".** Cut, and this is the builder check's doing: if every short goal already shows
  its slot when the tab opens, a button that computes the same thing again is decoration, and this
  project does not ship buttons that do nothing. A batch action belongs to Phase 5, where
  dragging gives it a point.
- **Tappable bars.** Also cut: opening a day from the Inbox crosses a tab boundary, and the
  existing back handler is scoped to Kalendář, so the back button would land him in Týden rather
  than back in the Inbox. The bars inform; Kalendář is one tap away.
- **Google Tasks, or the task app's own Inbox.** Phase 6. This phase extends the local stand-in
  behind the same interface, which is what `CLAUDE.md` asks for.
- **Streaks, history, charts.** "1 ze 2 tento týden" is the whole report.
- **A goal that is only on some weekdays.** The count is what he asked for; which day is the
  suggestion's business, and it already learns from his history.
- **Checkboxes.** Nothing here is ticked off by hand: the calendar is the record.
- **A navigable week.** The Inbox is always this week.

## Anti-goals

- **A number he cannot explain.** The worst thing this phase could ship is "1 ze 2" with no way
  to see which one counted. Hence Goal 3, and hence a goal with nothing that fits says so rather
  than showing the same empty space a finished goal shows.
- **A suggestion that does not fit.** Offering 18:00 when 18:00 is taken, a 90-minute slot in a
  40-minute gap, or anything at all on a day he is away, teaches him to ignore the suggestions —
  and then the screen is decoration.
- **A silent write.** His own rule from Phase 3: a calendar is always picked, and an empty one
  means the Inbox.
- **Goals he never set.** Nothing is inferred from his calendar into a goal.
- **A second + .** The shell's + is the capture button on every tab and stays exactly that.

## Constraints

- `CLAUDE.md`: Kotlin + Compose + Material 3, Czech user-facing text only in `strings.xml`,
  English identifiers, no `android.*` or `Context` in the counting or the suggesting, motion on
  the three springs, no new dependency, small files with one job.
- **`InboxSource` is the seam** and stays it, so Phase 6 can hand the whole thing to the task app
  without touching a screen.
- **The free-time window is Olda's**, from `CalendarSettings.freeWindow`. The bars and the gaps
  use it; the app has had one notion of a free hour since the Settings phase and this screen
  cannot invent a second.
- `freeMinutesOn`, `isFreeDay`, `FreeWindow`, `weekOf` and `CzechCount` already exist and are
  tested.
- The editor already takes a prefilled draft and already asks for a calendar, so accepting a
  suggestion is an existing path with new arguments.
- `DayFormats.weekStart()` is Monday. A week here is Monday to Sunday.
- `CalendarStore.cached` keys on the exact window and the ticks, so asking for an odd window
  shares nothing with the other screens' caches. This screen therefore asks **once** — see below.

## Approaches

**How an event is linked to a goal.** The decision the whole phase rests on:

- **By title, as a folded substring.** **Chosen.** The goal's own name is the needle: "Gym"
  catches "Gym" and "Gym s Petrem"; "Matematika" catches "Ráno · Matematika", which is exactly
  the shape of his real titles. It counts events made anywhere — his phone, Google Calendar,
  Do-day — which matters because he does not live only in this app, and it needs no write, no new
  column, no migration, and nothing for the task app to carry but a string. Its failure is
  visible and fixable: a session that did not count is one he can see in the expanded row, and
  "Gym" will also match "Gymnázium", which he can see and narrow.
- A tag Do-day writes into the event's description (`#goal:<id>`): exact, and counts only what
  Do-day created. It would have missed every session he books in Google Calendar — most of them
  today — and it writes into a field other apps show him.
- A calendar per goal: too coarse by an order of magnitude. His *Rutina* calendar holds Gym,
  Matematika and "10 minut pro sebe" together, which is the whole reason the Settings tick exists.

**What "accept" does.** The project had already settled the principle:

- **Open the editor, prefilled with the goal's name, the slot and the length.** **Chosen.** One
  tap to save, the calendar picked there as his Phase 3 rule demands, and the slot still
  correctable before anything is written.
- Write the event straight into a calendar: faster, and the first silent write in the app. Ruled
  out by the anti-goal.

## The how, as decided

### The goal

```kotlin
data class Goal(
    val id: String,                 // UUID, as `EditorState.captured()` makes one
    /** His own word for it, and the needle an event's title is matched against. */
    val title: String,
    val lengthMinutes: Int,
    val timesPerPeriod: Int,
    val period: GoalPeriod,
)
enum class GoalPeriod { WEEK, MONTH }
```

`InboxSource` grows `goals: Flow<List<Goal>>`, `addGoal`, `updateGoal`, `removeGoal`; `LocalInbox`
stores them as a second JSON array under a `goals` key in the same DataStore, `GoalPeriod` written
as its `name`. `FakeInbox` in `sharedTest` grows the same four members, which is what makes every
existing Inbox test compile again.

The goal sheet refuses a blank title, a length of zero and a count of zero. A blank needle would
match every event in his calendar (`"anything".contains("")` is true, and untitled provider events
come back as `""`), and a count of zero would divide the ring by it.

### One window, asked once

The screen needs this week's instances (the bars, the gaps), the current month's (a month goal's
count), and four weeks back (the median start time). It asks for **one** window covering all
three — `min(monthStart, thisMonday.minusWeeks(4)) .. max(monthEnd, thisSunday).plusDays(1)` —
through `CalendarStore` with his ticks, and subscribes to `store.changes()` the way `WeekScreen`
does, so an event saved from an accepted suggestion is counted at once. One query per open rather
than three, and the Phase 2 carried-out note about a query per thing on screen does not get worse.

**The clock is frozen when the tab opens** and re-read on a change or on resume. The shell's `now`
ticks every minute and the gaps are measured from it; a chip that moved under his finger would be
the Phase 3 editor bug wearing a different hat.

### Counting

Pure, in `ui/inbox/GoalProgress.kt`:

- `fun periodOf(goal: Goal, today: LocalDate): ClosedRange<LocalDate>` — Monday to Sunday, or the
  first to the last of the month.
- `fun counted(goal: Goal, instances: List<EventInstance>, period: ClosedRange<LocalDate>): List<EventInstance>`
  — every instance whose folded title contains the goal's folded title and whose day is in the
  period, sorted by start. The list, not a number, because Goal 3 needs the events themselves.
- **Booked counts, whether it has happened or not.** A gym session on Friday counts on Tuesday.
  The Inbox's job is to get time into the week, not to audit what is past. *(My call; the honest
  alternative is to count only what is past, which would make the ring a record of the week
  rather than a plan for it.)*
- All-day events count. "10 minut pro sebe" could reasonably be all-day, and excluding them would
  be a rule with no reason behind it.
- `fold()` is private in `QuickAdd.kt` and again in `EventIcon.kt`. It moves to one place the
  three of them share rather than becoming a third copy.

### Suggesting

Pure, in `ui/inbox/Suggest.kt`. One slot per short goal, never a list of them: three missing
occurrences show the next slot, and accepting it recomputes and offers the one after. One chip per
row, one tap, one event.

- `fun gaps(day: LocalDate, instances: List<EventInstance>, from: LocalDateTime, window: FreeWindow): List<ClosedRange<LocalTime>>`
  — what is free inside his window, from the clock onward on today and from the window's start on
  later days.
- `fun suggest(goal: Goal, days: List<LocalDate>, instances: List<EventInstance>, taken: List<LocalDateTime>, from: LocalDateTime, window: FreeWindow): LocalDateTime?`
  — null when nothing fits. `days` is the goal's own period clipped to what is still ahead, so a
  month goal searches the rest of its month rather than being crammed into this week; `taken`
  holds the slots other goals' chips already claim, so two chips never sit at the same hour.
- **A day with a non-routine all-day event gets nothing.** `freeMinutesOn` ignores all-day events
  by design, so a conference day reads as wide open — the known "leave is marked but still counted
  free" carry-over. The suggester uses `isRoutine` to tell a birthday from a week away, and
  declines the day outright. This is the builder check's find and the one place the suggester is
  deliberately stricter than the free-hours figure beside it.
- **The hour it prefers** is the median start of that goal's own **timed** past occurrences —
  `start < from`, all-day dropped, because an all-day event's start is UTC midnight and one of
  them would drag every suggestion to the middle of the night. Of an even number of starts, the
  later middle. The last eight occurrences, which is four weeks of a twice-weekly goal and why the
  window above reaches back four.
- **The order is day first, then hour**, which the first draft left ambiguous: the earliest day
  whose gaps can hold the goal at its preferred hour wins; failing that, the earliest day with any
  gap long enough, preferring one that starts after 17:00. Within a gap the slot is the preferred
  hour snapped to the quarter, or the gap's own start when the preferred hour leaves too little
  room before the gap ends.
- **Which goal picks first** when they compete for one gap: fewest remaining first, then longest.
  Two 90-minute goals and one 90-minute Sunday gap is his real situation, and the one with less
  room to move gets it.

### The screen

```
  Volný čas tento týden
  po ▁▁▁▁▁  út ▁▁▁▁▁▁▁  st ▁▁▁  čt ▁▁▁▁▁▁  pá ▁▁▁▁▁▁▁▁  so ▁▁▁▁▁▁▁▁▁  ne ▁▁▁▁▁▁

  Pravidelně
  ◕  Gym                    1 ze 2 tento týden      pá 18:00  ›
  ●  10 minut pro sebe      7 ze 7 tento týden
  ◔  Týdenní audit          0 z 1 tento týden       nevejde se
  +  Nový cíl

  Někdy
     Zubař                  60 min                    Smazat
     Vyměnit pneumatiky     90 min                    Smazat
```

- The bars are free minutes per day of this week, scaled to the longest. Not tappable.
- A goal row: a ring filled by done over target, his word, the count in Czech through
  `CzechCount`, and either the suggested slot as a chip or "nevejde se tento týden". Tapping the
  chip opens the editor prefilled. Tapping the row expands it to the events that counted, with
  **Upravit** and **Smazat** under them — the detail screen's own pattern, so no new gesture.
- A goal at or past its target shows neither a chip nor the "nevejde se" line. There is nothing
  to find.
- **A goal is added by the "Nový cíl" row at the end of the section**, not by the shell's + . The +
  is the capture button on every tab and one Phase 3 test guards exactly that (`InboxTest`'s
  `lookingAtAnItemAndBackingOutKeepsIt` taps + on this tab and expects the editor), and capture
  from the Inbox has to keep working. The row opens a sheet with four `Picked` rows.
- *Někdy* is Phase 3's list with its deletes, under its own heading. `InboxScreen`'s early return
  on an empty list goes: the bars and *Pravidelně* are there whether anything is captured or not,
  so "Inbox je prázdný" becomes the *Někdy* section's own empty line and its test follows it.
- An accepted suggestion takes **his default reminder from Nastavení**, not `EventDraft`'s
  inherited ten minutes. The builder check found that a prefilled draft currently bypasses the
  Settings default — a captured Inbox item already does this, so the fix lands in one place and
  covers both.

### Motion

No new row in the Motion table. The ring animates on Move when the count changes, the expansion is
the `expandVertically` the Settings sheet's calendar rows use, and the bars grow on Move when the
week rolls over at midnight. All three are patterns the app has.

## What is left to the builder

- The Czech wording of everything new: the two headings, the count with its plural forms, "Nový
  cíl", "nevejde se tento týden", the goal sheet's labels.
- The ring's drawing, and whether a bar carries a number as well as a length.
- Whether the chip says "pá 18:00", "zítra 18:00" or a date once it is past this week.
- Where the shared `fold()` lives.
- Whether the goal sheet is its own file or a section of the Inbox screen's.

## Done when

On Olda's phone, in a release build:

- Two weeks in which the counts match what he knows he did, with no goal he has to explain away.
- A goal whose count looks wrong opens to show exactly which events it counted, and its name can
  be changed from there.
- Every chip lands in a slot that is really free, at an hour he would plausibly choose, and a goal
  with nowhere to go says so instead of looking finished.
- No chip on a day he is away.
- Accepting one makes the event in two taps, with the calendar picked and his default reminder on
  it.
- The bars' minutes, summed and divided by sixty, equal Týden's own figure for the same week.
