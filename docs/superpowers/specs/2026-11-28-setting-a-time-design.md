# Setting a time — design

28 November 2026. Two holes with one subject, found by Olda on the phone the day Phase 3 was
reviewed. His words: *"nemůžu měnit čas události"*, and *"bylo by cool moci drag&drop plusko na
konkrétní místo v kalendáři k vytvoření události v konkrétní čas"*.

## Intent

A calendar whose times can only be typed is not finished. Two ways in are missing:

- **An existing event's time cannot be changed at all.** The quick-add line is hidden on an edit
  — deliberately, so typing cannot re-parse a series' own fields — and `EditorSheet`'s start and
  end are drawn by a `When` composable that is two `Text`s in a `Row` with no click on them. So
  there is no path from "this meeting moved to five" to a saved event. Phase 3's own carried-out
  list predicted this: *"The first thing to add if the line turns out not to be enough."* It has
  turned out not to be enough.
- **A new event cannot be made at a place.** The + button prefills the day and the next full
  hour; everything else is typed. Looking at Thursday afternoon and wanting something at 14:30
  means writing the time rather than pointing at it.

The why underneath: Phase 3 bought the ability to write, and both of these are the ordinary
gestures a person expects of a calendar. Until they exist, Do-day is still a reading app with a
typing box.

## Goals

1. **The start and end rows open Android's own pickers.** The date part of the row opens the date
   picker, the time part the time picker — the two tap targets are the two things the row already
   shows side by side. For a new event and for an edit alike. *(Olda's choice, from three.)*
2. **Moving the start keeps the length**: the end goes with it. Moving the end never lets it land
   before the start, and never shorter than fifteen minutes.
3. **A long press in Den's hour grid opens the editor at that time**, snapped to fifteen minutes.
4. **The + can be long-pressed and dragged onto a place**: in Den onto the grid, snapping to
   fifteen minutes, and in Týden onto a band, snapping to the hour — a band holds sixteen hours
   in a thumb's width, where fifteen minutes is half a millimetre and the finger would be
   choosing the time rather than Olda. *(Both 3 and 4, and the hour on a band: Olda's choice.)*
5. **The sheet grows out of where it was dropped**, and the + button's own promised growth is
   built with it. `docs/design.md` has promised "`sharedBounds` from button to sheet" since Phase
   0 and the code has always slid the sheet up from the bottom; one mechanism serves both, so
   this is where that promise is kept. *(Olda's choice, told what it costs.)*
6. **An all-day event keeps its dates and loses its times** — the time part of the row is not
   drawn when `allDay` is on.

## Non-goals

- **Dragging an existing event to another time or day.** Phase 5's gesture, and the roadmap says
  so. This design moves the + button, never an event.
- **A duration field.** The end is a time, as `EventDraft` models it.
- **Měsíc as a drop target for the drag.** A month cell is a day, not a time, and the + already
  prefills the selected day there. Dropping on a cell would mean "that day at the next full
  hour", which is exactly what tapping + already does.
- **A long press in Týden.** A band is 18 hours in a thumb's width; a long press there would be a
  guess. The drag is different — it has the whole gesture to aim with, and it snaps.
- **Recurrence, reminders or any other field by gesture.** The gesture prefills a time. Nothing
  else, and nothing is written until he saves.

## Anti-goals

- **A gesture that eats the tap.** + stays a button: a tap opens the sheet as it does today, and
  only a long press begins a drag. If the two ever fight, the tap wins.
- **A write from a gesture.** Dropping the + opens the sheet with a time in it. It never saves —
  a dropped finger is not a decision, and the sheet is where a decision is made.
- **A time he cannot correct.** Whatever a gesture guesses is in the fields, visible, and
  changeable by the pickers this design adds. That is the same rule Phase 3's quick-add follows.
- **A picker that is not Do-day's.** Material 3's pickers take the theme's colours; anything that
  arrives looking like another app has to be restyled rather than accepted.

## Constraints

- `CLAUDE.md`: Kotlin + Compose, Material 3 from the stable BOM, Czech user-facing text only in
  `res/values/strings.xml`, English identifiers, no `android.*` or `Context` in the core, motion
  only on Quick / Move / Playful from `ui/motion/Motion.kt`, smoothness judged in a release
  build, works with "Remove animations" on, nothing new in `libs.versions.toml` without asking,
  small files with one job.
- **No new dependency.** `androidx.compose.material3` already carries `TimePicker`,
  `TimeInput` and `DatePicker`; they go inside the project's own `AlertDialog`, as `ScopeDialog`
  does, so the buttons are Do-day's Czech ones.
- `SNAP_MINUTES = 15` and `resizedEnd` already exist in `ui/day/Resize.kt` and are already
  tested. One rounding function serves every gesture - `snappedMinute(minute, step)`, extracted
  from `resizedEnd`, which then calls it - so there is one notion of snapping with two grains
  rather than two notions: fifteen minutes where a pixel is a minute and a half (Den), the hour
  where it is nineteen (a Týden band).
- The resize drag in Den owns the bottom edge of a capsule. A long press on the grid must not
  start inside a capsule, or the two gestures fight over the same pixels.
- The + lives in `AddButton` inside `ui/shell/FloatingBar.kt`, and the grid lives in
  `ui/day/HourGrid.kt` inside a pager inside `DayScreen`. They are far apart in the tree, which
  is the one real problem this design has to solve — see below.
- `docs/design.md` → Motion: the sheet grows out of the + button, keyboard and sheet together.
  Growing it out of a dropped ghost is the same rule with a different anchor, so this design adds
  a row to that table rather than inventing motion.

## Approaches

**Setting a time in the sheet.** Three were open, and Olda picked the first:

- **Android's own pickers behind the row's two halves.** **Chosen.** Two taps for any time, a
  wheel he already knows from every other app, and no new list to scroll. It costs a dialog,
  which Material 3 themes for us.
- The unfolding list the sheet already uses for Repeat and Reminder, filled with fifteen-minute
  steps: keeps the Option 2 look and needs no dialog, but it is a ninety-six-row list and says
  nothing about the date.
- Putting the quick-add line back on an edit: one `if` removed, and the exact thing Phase 3
  removed on purpose — typing re-parses the line and would overwrite a series' own fields.

**Making one at a place.** Olda picked both of these rather than one:

- **A long press in the hour grid.** The gesture every calendar app has, cheap, and it lands in
  the one place in Do-day where a pixel means a time.
- **Long-press and drag the +.** What he asked for, and the one that makes the + feel like a
  thing rather than a button. It is also where all the work is, because the button and the grid
  do not know about each other.

**How the far-apart drag is wired.** Three ways, and the first version of this design chose one
that cannot be built — recorded here rather than quietly replaced, because the reason it fails is
worth knowing:

- ~~The screen offers a converter through a `CompositionLocal`, which the shell reads.~~
  **Impossible.** Composition locals flow *down*. In `ui/shell/DoDayApp.kt` the `FloatingBar` and
  any shell overlay are siblings of the `NavHost`, not descendants of `DayScreen`, so a provider
  inside the screen is invisible to the shell. Every local in this codebase goes the right way —
  `LocalSharedTransitionScope`, `LocalLevelVisibilityScope`, `LocalDoDayColors` are all provided
  by an ancestor.
- **A holder the shell owns, handed down, that whichever screen can answer writes itself into.**
  **Chosen.** `LocalDropTarget` carries a small mutable object created in the shell; Den's grid
  and Týden's bands register a function into it while they are on screen and clear it when they
  leave. The shell tracks the finger, draws the ghost, and on lift asks whatever is registered —
  nothing registered means nothing accepts the drop. The + stays where it is, the screens stay
  ignorant of the button, and the data flows down while the answer comes back through an object
  rather than through the tree.
- Moving the + into each screen so it is a sibling of the grid: four copies of the button, and
  the floating bar stops being one thing.

The registered function answers with **both** the time and the shape to draw:
`(Offset) -> Drop?`, where `Drop` carries `at: LocalDateTime` — already snapped — and
`bounds: Rect`, the rectangle the ghost should occupy. The shell cannot work either out for
itself: a capsule in Den is `HourHeight * minutes / 60` tall and as wide as the grid, while a
block in Týden is a horizontal fraction of a 34 dp band, and the snap has to be done by whoever
knows the geometry. So the target owns the shape and the shell owns the drawing.

## The how, as decided

### The sheet's rows

`When(label, at, tag)` becomes two tap targets inside the one row it already draws:

- the date words (`editor-start-date`, `editor-end-date`) open a `DatePicker` in a dialog,
- the time words (`editor-start-time`, `editor-end-time`) open a `TimePicker` in a dialog,
- each half is `clickable` with `Role.Button`, so TalkBack announces two controls and each gets
  its own ripple.

**Seven of Phase 3's assertions move with it**, and that is the honest cost rather than a thing to
work around. `When` puts `editor-start` on a single `Text` today, with a comment saying why a row
cannot carry it; once the halves are clickable they become merging nodes of their own and a
merged row no longer absorbs their text, so
`onNodeWithTag("editor-start").assertTextContains("15:00")` would find nothing. The assertions in
`EditorEditTest.kt:154,168,169` and `EditorSheetTest.kt:117,118,173,232` are rewritten against
the two new tags, which is what they were really asking about all along — the row is two controls
now, and a test that names the half it means is the better test.

When `allDay` is on, the time half is not drawn and the row reads as a date alone.

**The arithmetic is pure and lives in `ui/editor/EditorTimes.kt`**, so it is unit-tested without a
phone:

- `fun movedStart(start: LocalDateTime, end: LocalDateTime, to: LocalDateTime): Pair<…>` — the
  end follows by the old length, so an event moved from 15:00 to 17:00 is still an hour long,
  and it may cross midnight: a picker is not a finger on a grid, and 22:00–01:00 is a real event.
- `fun movedEnd(start: LocalDateTime, to: LocalDateTime): LocalDateTime` — never before the start,
  never shorter than `SNAP_MINUTES`, and a time before the start on the same day means the next
  day. An end **date** before the start's is pulled to the start's day by the same rule.

**The pickers and the drag do not share a rule about midnight, and must not pretend to.**
`resizedEnd` in `ui/day/Resize.kt` clamps to the end of the day on purpose — "a multi-day event
is not something to build with a finger on an hour grid" — and that stays exactly as it is, with
its tests. What the two share is the *snapping*: `snappedMinute(Int): Int` is extracted from
`resizedEnd`, which then calls it, so `SNAP_MINUTES` remains the only notion of a step in the
app. An event a picker has made multi-day is then no longer resizable in Den, which `canResize`
already decides and which is the right answer: the grid cannot show it.

### The long press in Den

`HourGrid` gains `onPickTime: (Int) -> Unit`, reporting minutes from midnight, snapped with
`SNAP_MINUTES`. It is a `detectTapGestures(onLongPress = …)` on the grid's own background — not on
the capsule layer — so it cannot fire inside an event, where the resize handle lives. `DayScreen`
turns the minutes into a `LocalDateTime` on the day it is showing and hands it up; the shell opens
the editor with that as the prefill.

### Dragging the +

- `AddButton` gains `onDragStart`, `onDrag`, `onDragEnd` through
  `detectDragGesturesAfterLongPress`, and reports positions in window coordinates. A tap still
  calls `onClick`; nothing about the tap changes.
- The shell holds `draggedAdd: Offset?`, draws a ghost capsule of the default length at that
  point on Quick, and vibrates one tick per snapped step, exactly as the resize does.
- Den registers a target built from the grid's own bounds and `HourHeight`; Týden from a band's
  bounds and the free-time window. Everything else registers nothing. Den registers **only from
  the page the pager is settled on** and clears the slot only if it still owns it: the pager keeps
  neighbouring days composed, and a level change composes Den and Týden at once inside
  `AnimatedContent`, so a careless registration lands the event on yesterday.
- **A miss is a miss.** Outside the free-time window on a band, in the gap between bands, on the
  label column, on the all-day marks or on the hour axis, the target answers null and the ghost
  shows it is refusing. Nothing is clamped to the nearest legal time: he aimed at 05:00 and
  getting 06:00 without being told is the kind of quiet guess this app does not make.
- On lift: a `Drop` means the editor opens prefilled at its time; a null means the ghost springs
  back to the button on Playful and nothing opens.
- The dropped time is a fourth source in the shell's existing prefill chain, beside the event
  being edited and the captured Inbox item — and it is cleared in `closeEditor()` with them. The
  one Inbox bug Olda found by hand was a leftover exactly there.

### Motion

Two rows for `docs/design.md` → Motion. **"Drag +"** — the ghost follows the finger with no
spring (a dragged thing is under the finger, not chasing it), snaps on Quick, springs back on
Playful when refused. And the existing **"Add"** row is finally built rather than described: the
sheet grows from an anchor on Move — the + button when it was tapped, the ghost's last place
when it was dragged — as a `graphicsLayer` scale with a computed `transformOrigin`, since a
bottom-anchored sheet growing out of an arbitrary point is not a shared element.

With animator duration scale at 0 both gestures still work: the ghost is drawn at the finger
either way, and the editor opens with no growth.

### Four things the builder check found that this design had wrong, and one bug it found on the way

Recorded rather than silently corrected, because each one changes how much work something is.

- **A Týden band is sixteen hours, not eighteen** — and since this morning it is whatever Olda set
  in Nastavení → Volný čas, so the target has to read the window rather than assume it. Most of
  the day has no position on a band at all, which is why a miss has to be a miss.
- **The band's time track does not start at the band's left edge.** It starts after the label
  column, which is scaled by the font, plus the marks slot — both private inside `DayBand`. The
  target needs those widths, so `DayBand` has to say where its track is.
- **Nothing in the app vibrates.** The resize's "a tick per step" is in `docs/design.md` and was
  never built. The drag builds it with `LocalHapticFeedback` — no permission needed — and the
  resize gets its ticks at the same time, since it is the same line of the spec.
- **The sheet has never grown out of the + button.** `docs/design.md` → Motion says `sharedBounds`
  from button to sheet; the code slides it up from the bottom on Move. So "grows out of the ghost"
  is new motion, not a reuse — see the question below.
- **A bug, found on the way: the editor's state is rebuilt every minute.**
  `rememberEditorState(prefill, now, editing)` is keyed on `now`, which ticks at every minute
  boundary, so a sheet left open loses what is in it when the clock turns — today a typed line,
  and with pickers a time he chose. The sheet takes a `now` frozen when it opens; fixed here
  because both new gestures write into that object, and because a time that reverts by itself is
  this design's own anti-goal from the other side.

## What is left to the builder

- The Czech for the pickers' confirm and cancel, and whether the time dialog offers
  `TimeInput` (a keyboard) as well as the wheel.
- The ghost's look within Option 2, now that the target hands back the rectangle to fill.
- Where the drop target and its holder live — `ui/shell/` beside the drag state is the obvious
  home.

**Settled by the builder check, as the builder's own calls rather than Olda's:** Material's
`DatePickerDialog` / `TimePickerDialog` instead of a bare `AlertDialog`, which clips a 570 dp
picker in landscape and still takes Do-day's own Czech buttons; `@OptIn(ExperimentalMaterial3Api)`
locally, since the pickers are still experimental in material3 1.5.0 and this adds no dependency;
explicit `TimePickerDefaults.colors(...)` expected, because the Option 2 roles collapse four
Material container colours onto `accentSoft` and the dial would be violet on violet; the + handling
its tap and its long-press-drag in one `pointerInput` with the ripple re-added by hand, rather
than two detectors on one node fighting over the tap; a one-hour ghost, matching the hour a new
event already opens with; an all-day toggle pulling the end date onto the start's, so a 22:00–01:00
event does not become a two-day holiday; and no edge auto-scroll while dragging — he scrolls to
the hour first, and the bottom of the grid sits behind the floating bar either way, which goes on
the carried list rather than growing this piece.

## Done when

On Olda's phone, in a release build:

- He changes an existing event from 15:00 to 17:00 in the sheet, and its length is unchanged.
- He changes a start to a time after its end and the end moves rather than the save failing.
- A long press on Thursday at about half past two opens the editor at 14:30.
- Dragging + onto that place does the same, and the sheet grows out of where he dropped it.
- Dragging + onto Agenda or Měsíc, or onto a band outside his free-time window, springs it back
  and opens nothing.
- With "Remove animations" on, both gestures still land on the right time, and the sheet simply
  appears.
- Tapping + grows the sheet out of the button, which `docs/design.md` has promised since Phase 0.
- Dragging + onto a Týden band opens the editor at a whole hour of that day.
- An all-day event's rows show dates and no times.
