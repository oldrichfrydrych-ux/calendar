# Phase 5 — Plán: putting the waiting things into time

**Date:** 29 November 2026
**Phase:** 5 of 8 (`docs/design.md` → Roadmap)
**Approved mockup:** `docs/mockups/screens.png` — the fifth screen "Plánovat", and the ghost
capsules drawn in the first two, "Agenda" and "Den"

---

## Intent, and the why

Olda's Inbox is, in his own words, *"a store of things I want to do — but I don't know when. A
store of things that need planning."* Phase 4 built the store and made it honest: it counts his
goals off his own calendar and offers one slot for each goal that is behind. What it does not do
is empty itself. A *Někdy* item has a length and no day, and the only way to give it one today is
to open it in the editor and type a time.

Phase 5 is the emptying. One screen where the day's hours and the waiting things are side by
side, and the gesture between them is a finger. The roadmap's test is *"a week planned in under
five minutes by dragging"* — which is not about dragging being pleasant, it is about the store
not being a place things go to die.

It also pays two debts. Phase 3 left out dragging an existing event to another time and wrote in
its carried list that the gesture belongs to Phase 5. Phase 4 left out the ghost capsules in
Agenda and Den — the dashed outline in a gap with a + to accept it — and handed them here by
name, along with the Motion table's still-unbuilt "Accept a suggestion" row. On 29 November Olda
confirmed both belong in this phase. So Phase 5 has three pieces, not one.

## Goals

1. **The store empties by dragging.** A long press lifts a chip from the strip, free hours light
   up, and letting go over one writes a real event at that quarter hour. The chip leaves the
   store.
2. **A planned thing is a real event.** Not a Do-day record: an event in a calendar Olda picked,
   visible on his phone's lock screen, in Google Calendar, on every device.
3. **An existing event moves by dragging.** On Den, a long press on a capsule picks the event up;
   it follows the finger and snaps to the quarter hour; letting go moves it, keeping its length.
4. **A suggestion can be taken where he already is.** Agenda and Den draw a ghost capsule in the
   gap a suggestion would fill, with a + to accept and a way to dismiss it, as their mockups show.
5. **Nothing is lost by a slip.** A drop and a one-off move are undoable for five seconds, with
   the same bar that already undoes a delete; a drop outside a free hour is refused rather than
   guessed at.
6. **Free is free.** What lights up comes from `gaps()` — the same rule as the Inbox's bars, the
   free-hour figures and the free-day counts, including `isAway`, so a day he is away never lights
   up at all.

## Non-goals

- **No automatic planning.** Nothing arranges the week for him. "Najít čas" was cut in Phase 4
  for the same reason: a button that rearranges a week is only correctable by hand, and the hand
  is this screen.
- **No multi-select, no dragging several things at once.**
- **No dragging across days inside Plán.** The screen shows one day; the arrows change day.
  Dragging a chip to "next Tuesday" would need a week on screen, which the mockup does not have.
- **No resizing on Plán.** Den owns the length gesture and already has it.
- **No new calendar created by the app.** Android only allows an app to create local calendars,
  which never sync; a "Plán" calendar in Google is something Olda makes in Google Calendar and
  then picks.
- **No Phase 6 task-app work.** The strip reads `InboxSource`, as everything else does.

## Anti-goals

Things that would make this a failure even if every box is ticked:

- **A drop that lands somewhere he did not mean.** The Phase 4 review found exactly this class of
  bug twice (a drag onto a scrolled grid landing twelve hours out; a long press released without
  moving committing a drop). A slot that is off by an hour is worse than no gesture, because he
  will not notice until the reminder fires.
- **A second record of what is planned.** If a planned item lived in Do-day rather than in the
  calendar, Olda would have two answers to "what am I doing on Thursday". Phase 4's whole
  discipline was refusing that; this phase must not reintroduce it by the back door.
- **Asking him the same question seven times.** Seven drops that each open the editor is not
  planning, it is data entry with extra steps.
- **A gesture that fights scrolling.** If a long press on a capsule is ambiguous with a scroll,
  Den becomes unusable for reading.
- **A chip that invites being dropped twice.** A goal whose count does not move after he plans it
  will be planned again next time he looks.

## Constraints

From `CLAUDE.md` and `docs/design.md`, all binding:

- Kotlin, Compose, Material 3 from the stable BOM, one `app` module, min SDK 29.
- Code identifiers English; every user-facing word in `res/values/strings.xml`, in Czech.
- The core stays Windows-ready: no `android.*` and no `Context` in the planning logic. Where a
  drop lands, whether it fits, and what event it makes are pure functions over `LocalDateTime`.
- Motion only through `ui/motion/Motion.kt` — Quick, Move, Playful. No hand-picked durations.
  Animations interruptible; nothing blocks input or saving on one finishing. The app must work
  with animator duration scale 0.
- Ask before adding any library or permission. This phase needs neither.
- Test first, commit per task, never commit `local.properties` or keystores.
- **The mockup wins.** Where this document and "Plánovat" disagree, the mockup is right.

## Approaches

Three layouts were drawn and put to Olda in the browser before anyone noticed the question was
already settled:

- **A — day timeline left, store strip right.** Precise to the quarter hour; one day at a time,
  so emptying a store across a week means changing day often.
- **B — seven week bands, store strip along the bottom.** The whole week at once and no day
  changing, but sixteen hours across a thumb's width makes a quarter of an hour half a
  millimetre, so it could only ever snap to the hour.
- **C — week bands on top to choose the day, that day's hours below.** Precise and fast, two
  steps, and cramped on a phone; most to build.

**A is chosen, because it is what Olda already approved.** `docs/mockups/screens.png` holds a
"Plánovat" screen and it is layout A exactly: a day's hour column on the left, free stretches
labelled with their length ("Volno 2 h"), a narrow "Inbox" strip on the right, a dotted path from
a chip to a dashed violet outline on the timeline, and a "›" at the top right for the next day.
`docs/design.md` says plainly that where it and a mockup disagree, the mockup wins. B and C are
recorded here so a later reader knows they were considered and why they lost, not as live
options.

## The how, as decided

### The day's height — Olda's call, 29 November

**Plán draws his free window, whole, without scrolling.** Not Den's grid: that is twenty-four
hours at 64 dp each, so only about eight of them are on screen, the bottom ones sit behind the
floating bar, and Phase 3 shipped no edge auto-scroll while dragging. Scroll-then-drag, seven
times over, is not the gesture the five-minute test judges.

So the hours drawn are exactly `FreeWindow` — his, 06:00–22:00 by default — at whatever hour
height makes them fit the space between the header and the floating bar, around 38 dp. That is
what the mockup draws (roughly 9 to 19 at about two thirds of Den's hour) and it has a second
virtue: the hours on screen are exactly the hours `gaps()` will offer, so there is no part of
Plán that can be looked at but not planned into.

An event that starts before the window or ends after it is drawn clipped to the edge, as Týden's
bands already do it. **Builder's call:** whether a clipped edge is marked.

### The screen

```
  Plánovat
  úterý 24. · přetahování věcí do volna                       ‹   ›

   6                                        ┌─ Inbox ──────────┐
   8  ╭ Volno 2 h ─────────────────╮        │ ● Běh            │
  10  ┌──────────────────────────────┐      │   45 min · 1 z 2 │
      │ Audit · 10:00–11:30          │      ├──────────────────┤
  12  ╰ Volno 1,5 h ───────────────╯        │ ● Vytřídit fotky │
  14  ┌──────────────────────────────┐      │   1 h            │
      │ Porada útvaru                │      ├──────────────────┤
  16  ╭ Volno 3 h ─────────────────╮        │ ● Finance        │
  18  ┌──────────────────────────────┐      │   30 min · 0 z 1 │
      │ Trénink · 17:30–19:00        │      ├──────────────────┤
  20                                        │ ● Polička  1 h   │
  22                                        └──────────────────┘
```

- **Left: the day as hours,** drawn by the same capsule code Den uses, at Plán's own hour height.
- **Free stretches carry their length.** Each gap from `gaps()` that could hold the shortest
  thing in the strip is drawn as a soft outline saying "Volno 2 h". This is the one thing on the
  timeline Den does not have, and it is what makes the screen answer "where would this go" before
  a finger moves. **While a chip is in the air, the gaps that cannot hold *that* chip dim** —
  that is the Motion row's "free slots light up".
- **Right: the strip,** headed *Inbox*, holding **both** goals that are behind and *Někdy* items,
  as the mockup shows. A goal's row carries its count, an item's its length. A goal already met is
  not in the strip; there is nothing to place.
- **Two arrows, back and forward.** The mockup draws only "›", but a screen you can only move
  forward through is a trap. Plán opens on today.

### The drop

Dragging reuses what Phase 3 built for the + and Phase 4 did not change:

- `detectDragGesturesAfterLongPress` on the chip, beside its own `clickable`.
- The shell's overlay draws the dragged ghost, because the chip's own parent clips it.
- `DropTarget` is how the screen tells the shell what a point means. Plán registers itself the
  way `DayScreen` does, answering with the snapped time and the bounds the ghost should fill.
- `positionInRoot()` for the time and the clipped rect for the hit test — the Phase 4 review's
  Critical finding was exactly this, and the note is repeated here so it is not rediscovered.
- A tick per quarter-hour step, once per step and not once per frame.

**A drop is refused** unless the whole length fits inside one free stretch. Refused means the
ghost flies home to the strip and nothing happens. A drop over an existing event, over a gap too
short, or outside the grid is refused; so is a long press released without the finger ever moving,
which Phase 3 had to learn twice.

**What lights up is what `gaps()` says, exactly.** On today that means nothing before the current
minute: time that has gone is not free time, and planning the past is not planning. On a later
day it is the whole window. Never outside his window, on any day. This is the same rule as the
Inbox's bars, deliberately, so the two screens can never disagree about the same Tuesday —
including `isAway`, which `gaps()` does not honour today because `suggest()` filters those days
itself. **Builder's call:** whether `gaps()` grows a `choices` parameter or Plán filters at the
call site; what matters is that a day he is away lights up nowhere.

### What a drop writes

A dropped chip becomes an `EventDraft` with no id — title from the chip, start at the snapped
minute, end at start plus its length, **and `reminderMinutes` from his Nastavení default**. That
last is not a detail: writing a draft straight through the writer bypasses `EditorState`, which
is where the default is applied, and `EventDraft`'s own field defaults to ten minutes. That is
the exact bug this branch fixed twice over; a third path must not reintroduce it. Nothing else is
carried — no description saying where it came from, no colour. It goes to **the calendar he
picked for Plán**:

- A new setting, `planCalendarId`, in `CalendarSettings`, set in Nastavení under a row "Kam Plán
  ukládá".
- **The row lists only writable calendars Do-day shows.** A calendar he has not ticked is one the
  app cannot read, so a thing dropped into it would never appear on the grid he dropped it onto
  and a goal's ring would never move. That is the "second record" anti-goal arriving by the back
  door.
- Unset, the first drop asks once, with a one-question sheet built from `ui/common/Picked.kt` —
  the same rows the editor and Nastavení use, so it is the app's one way of choosing, not a new
  control. Dismissed without choosing: nothing is written, the chip stays in the store, and he is
  asked again next time.
- If the stored calendar has gone — account removed, calendar deleted — the next drop asks again
  rather than failing.
- This is the compromise between Phase 3's rule (choosing a calendar is the deliberate act that
  makes something a commitment) and the roadmap's five minutes. The act happens; it happens once.

After the write: a *Někdy* item is removed from the Inbox, exactly as saving a captured item
already removes it. A **goal is not** — it is a standing thing, and what changes is that the new
event is counted, so its ring moves on its own.

**The strip counts against the day on screen, not against today.** `periodOf(goal, dayOnScreen)`,
not `periodOf(goal, today)`. Walk the arrow into next week and a weekly goal shows next week's
count, so planning next Tuesday moves the number he is looking at. Counting against today would
mean dropping a goal into next week changed nothing on screen, and the chip would sit there
asking to be dropped again — the anti-goal above, exactly.

### Undo

Five seconds, the existing `UndoBar`, the same bar a delete uses. A drop is written immediately —
unlike a delete, which is held, because the provider has no undelete and a create has no such
problem. Undo deletes the event that was just created and puts the item back in the store.

One bar, so a second drop ends the first one's chance to be taken back, exactly as a second
delete does. `HeldDelete`'s shape is the precedent; **builder's call** whether that is one object
with two kinds of held action or two objects and a rule. One bar is the requirement.

**A move of a repeating event is not undoable, and must not offer to be.** A one-off move writes
a new start and is taken back by writing the old one, so it gets the bar. A scoped move does not:
`OCCURRENCE` inserts an exception row and `THIS_AND_FOLLOWING` truncates the series with an UNTIL
and creates a new one, and neither is reversed by putting the old time back. An Undo bar that
left a mangled series would be worse than no bar. The scope dialog is already a deliberate
question with a cancel; once he answers it, the move stands.

### Moving an event by dragging

On **Den**, not on Plán. A long press on a capsule picks the event up:

- It follows the finger, snapping to the quarter hour, with a tick per step. Its length never
  changes — this is a move, not a resize, and `movedStart` from Phase 3's time work already says
  exactly that.
- Vertical movement changes the time. Horizontal movement does nothing: changing the day belongs
  to a screen that shows more than one day.
- Letting go writes through `movedStart` and the writer. A recurring event asks the scope
  question first, with `ScopeDialog` as it already stands.
- The long press must not fight the grid's scroll or the capsule's own tap-to-open, and must not
  fight the resize handle at the capsule's bottom edge. Phase 3 already learned that two gesture
  detectors on one node can eat a tap.
- An event that cannot be dragged is one that cannot be resized either — all-day, or spanning
  days — and `canResize` already answers that.
- Den still has no edge auto-scroll, so a move from the morning to the evening needs a scroll
  first. **Recorded as a known limit**, not fixed here: Plán is where long moves are made now.

### The ghost capsules in Agenda and Den — Olda's call, 29 November

Both screens' mockups draw a dashed violet capsule sitting in a gap, with a + at its right, and
Agenda labels it ("Volno 11:30–13:30 · z Inboxu"). It is the same suggestion Phase 4 computes:

- **What is shown** is `slots()`, the pass Phase 4 already makes over the goals that are behind.
  One ghost per gap, the same answer the Inbox's chip gives, so the three places never disagree.
- **The +** accepts it. Accepting writes the event the same way a drop does — same calendar, same
  reminder, same undo — and the ghost becomes a real capsule.
- **Dismissing** takes the ghost off that screen for the day. It is not a decision about the
  goal, so nothing is stored beyond the session.
- **The Motion table's "Accept a suggestion" row** is built here, at last: *"The ghost capsule
  fills from the + outwards, its dashed border turns solid, the Inbox count rolls down by one"* —
  an animated fill fraction and `AnimatedContent` for the number.

### Motion

The Motion table's row **"Drag from the Inbox (Plán)"** is already written and is the
specification: *"Long-press lifts the chip (bigger, deeper shadow, vibration); free slots light
up; neighbours make room; drop snaps in with Playful + a tick; letting go outside flies it home."*

- Lift: scale and shadow on Quick, through `graphicsLayer`.
- Free slots lighting up: alpha on Quick.
- "Neighbours make room" is the one part with no precedent in the app. **Builder's call:** if it
  cannot be done without re-laying out the grid every frame, it is dropped and recorded, because
  the design's own rule is that motion is position, scale and alpha.
- Drop: Playful, with a tick.
- Flying home: Playful, to the chip's place in the strip.

No new row in the table. The move-an-event gesture is the "Change an event's length" row's
sibling and uses the same springs and the same tick per step; the ghosts build the row that is
already written.

## What is left to the builder

- Whether the strip is a column of chips or a horizontal rail when the phone is wide.
- Whether a clipped capsule edge is marked.
- The exact wording of "Volno 2 h" through `CzechCount`.
- Whether undo is one object or two.
- Whether `gaps()` grows a `choices` parameter or Plán filters at the call site.
- Whether "neighbours make room" survives the motion rules.
- How the strip orders its rows: goals before items, most-behind first, is the obvious reading of
  the mockup and of Phase 4's `slots` ordering.

`InboxItem.wishedFor` does nothing on this screen. It stays what it is — the day a captured line
mentioned, used as the editor's prefill. Plán is where he decides when, and a wish that pre-lit a
slot would be the screen quietly answering its own question.

## Done when

- A week of *Někdy* items and behind goals is planned in under five minutes, by finger, on the
  phone, in a release build, without scrolling the day.
- Every dropped thing is in Olda's chosen calendar, at the quarter hour he let go on, with the
  length it said in the strip and the reminder he set in Nastavení.
- A drop he did not mean is taken back by one tap, within five seconds.
- An event moved by dragging in Den keeps its length and asks the scope question when it repeats.
- A suggestion can be accepted from Agenda and from Den without opening the Inbox.
- A day he is away lights up nowhere.
