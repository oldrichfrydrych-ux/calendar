# Phase 7 — Polish: design

29 November 2026. Decided with Olda in conversation; the measurements in it were taken on his
phone (CPH2493, Android 16) the same evening, on the release build.

## Intent

The last phase that is Do-day's own — Phase 6 waits on the task app. Three promises from the
roadmap, and one of them turned out to mean something other than what it says.

- **The widget matches the app.** It does not today: on Android 12+ it colours itself from the
  system's dynamic palette, which the spec forbids, and its fallback colours are a teal left over
  from Expressive Calendar, not Option 2 "Soft".
- **No stutter on first start.** Measured rather than assumed, and there is a real tail to shave,
  though it is smaller than the roadmap's wording suggests.
- ~~TalkBack reaches every action.~~ **Asked on 29 November, Olda has never used TalkBack and his
  needs here are "primárně vizuální".** So this row becomes what it actually is for him: things
  are legible and reachable with a thumb. The screen reader is out, and the roadmap row is
  rewritten to say so, so that nobody — him, me, or a later session — treats it as owed.

## Goals

1. The month widget draws itself in the Soft palette, with no dynamic colour, and a test keeps it
   from drifting away from the app's own colours again.
2. First-run jank is cut by a baseline profile that a tool generates, so it can be regenerated
   after any later phase rather than decaying from the day it is written.
3. Every control can be hit with a thumb (48 dp), the app survives the largest font and display
   size Android offers, and nothing is reachable by dragging alone.

## Non-goals

- **TalkBack and screen readers.** Olda's call, 29 November. Not "later" — out.
- **Contrast.** Measured on 29 November and it passes everywhere with room to spare; the numbers
  are in this document precisely so no one measures them a third time.
- **A Glance rewrite of the widget.** A new library that buys nothing here: the widget's one trick
  is a bitmap it draws itself, which is what lets it use Nunito and the cookie-shaped marker.
- **Changing what the widget shows.** The Screens table says "keep, restyle"; a month grid it
  stays.
- **Baseline profiles in CI.** There is no CI. Regeneration is a command Olda runs with the phone
  plugged in.
- **Startup work beyond the profile.** No splash-screen tricks, no lazy-loading rearrangement.

## Anti-goals — these would make the phase a failure even if it shipped

- **A second module that drags a build system in behind it.** `settings.gradle.kts` says the
  project is deliberately self-contained: no shared design-system module, no build-logic, no
  convention plugins. The new module is one test module and nothing else, and nothing new reaches
  the installed APK.
- **A baseline profile written or dug out by hand.** It would be right for a week and wrong
  silently after that. Rejected in conversation; if the generator cannot be made to work, the
  phase ships no profile at all (see the decision rule below).
- **Touch targets that change the look.** The resize handle stays a 14 dp strip to the eye. Only
  the area that answers a finger grows.
- **"Support" for 200 % font that means text cut off mid-word.** Either it fits or the layout
  gives it room.

## Constraints

- **One `app` module — bent by Olda on 29 November**, for a test-only `:baselineprofile` module.
  `CLAUDE.md`'s Fixed choices must be updated in this phase to record the bend and its limit, or
  the next session will quietly undo it.
- **New libraries, approved in that same conversation**, all test-only:
  `androidx.baselineprofile` (the Gradle plugin), `androidx.benchmark:benchmark-macro-junit4`,
  `androidx.test.uiautomator`. Plus `androidx.profileinstaller` made an explicit `implementation`
  of `app` — it is already on the release classpath transitively at 1.4.0, so this adds nothing to
  the build, it only stops the version being someone else's business.
- Toolchain as it stands: AGP 9.5.2, Gradle 9.6.0, Kotlin 2.4.0, compileSdk 37.2, minSdk 29,
  targetSdk 36. Release is minified and resource-shrunk, so the profile is mapped through R8.
- Benchmark **1.5.0** is the newest stable (9 September 2026); 1.6.0-alpha02 is the newest alpha
  (18 November 2026). 1.5.0-alpha01 removed the `newDsl=false` requirement under AGP 9.0.
- Everything else in `CLAUDE.md` stands: Czech only in `strings.xml`, motion only through
  `ui/motion/Motion.kt`, the app works with animations off, no `android.*` in domain logic.

### The risk this phase carries, and what to do about it

The Baseline Profile plugin's highest *tested* AGP is older than 9.5.2, and at least one
third-party project reports 1.5.0-rc02 failing outright on AGP 9.4.0. It may therefore warn, or it
may refuse.

**Decision rule, so this is settled before anyone is tired:** the phase's first task is to add the
module and prove the generator runs, before any other work. Try 1.5.0. If it hard-fails, try
1.6.0-alpha02. If that fails too, stop: write the measurements below into the roadmap, say the bar
was already met, drop the profile from the phase, and leave the module out. Do **not** reach for
`android.newDsl=false`, and do **not** hand-roll a profile.

## Approaches

**The widget.** Restyle in place (chosen) — swap the dynamic palette and the teal fallback for the
Soft colours. Considered and dropped: a Glance rewrite (a new library, and Glance cannot draw the
bitmap this widget is built around); changing what it shows (the Screens table already decided).

**Startup.** Chosen: the official generator — a `:baselineprofile` test module that drives the app
on his phone and writes the profile into the app's sources. Considered and dropped: digging the
profile out of the phone by hand and committing it, which needs no module and no library but rots
without telling anyone; and doing nothing, which stays on the table only as the fallback above.
Olda chose the module over his own one-module rule on the grounds that the rule exists to keep the
code readable and a test module ships nothing.

**The visual pass.** No real alternatives — it is a list of specific repairs, and the only choices
inside it are how each one is repaired. Those are named below.

## What the measurements say

All on CPH2493, release build, 29 November 2026.

| What | Number |
| --- | --- |
| Cold start, app already run | 254–272 ms (`am start -W`, TotalTime) |
| Cold start after `cmd package compile --reset` | 273–368 ms |
| First scroll of Agenda after a compile reset | 294 frames, 15 janky (5.1 %), 99th percentile 93 ms, 3 missed vsyncs |

So the start itself is comfortably inside anything anyone calls fast, and what a profile buys is
the 93 ms tail on the first scroll and perhaps 40–100 ms of start. That is worth having and it is
not a crisis; it is also why the fallback above is an honourable outcome rather than a failure.

### Contrast, measured — this part of the phase is already done

WCAG AA wants 4.5:1 for body text. Worst pair in the app is 5.94:1.

| Pair | Ratio |
| --- | --- |
| light `textSecondary` on `background` / `surface` | 6.39:1 / 5.94:1 |
| light `accentText` on `accentSoft` | 8.58:1 |
| dark `textSecondary` on `background` / `surface` | 7.79:1 / 7.12:1 |
| dark `accentText` on `accentSoft` | 8.13:1 |
| event title on its capsule, all seven calendar colours, light | 6.67:1 – 10.85:1 |
| event title on its capsule, all seven calendar colours, dark | 9.75:1 – 10.73:1 |

### What fails the 48 dp rule, as found

- Plán's day arrows: 40 dp.
- The resize handle on an event capsule: 14 dp tall.
- Not yet audited, and part of the work: the tab bar, the Inbox's accept chips and goal rows, the
  editor's rows, Agenda's own rows, the ghost capsules' accept and dismiss.

### What is reachable only by dragging

One thing, and only one: **Plán's chips have no click at all**, so emptying the store is a
long-press drag or nothing. Everything else has a tap path already — an event's time can be
changed by opening it in the editor, the + opens the editor on a tap, and the Inbox's suggestions
are accepted with a tap.

## The how, as decided

- **One source of truth for the widget's colours, with a test as the seam.** The widget draws with
  `android.graphics.Paint` and must not import Compose; `ui/theme` stays Compose-only. So the
  widget gets its own small palette holding the same values, and a unit test asserts the two agree
  — comparing the widget's ints against `LightColors`/`DarkColors` — so the home screen cannot
  drift from the app again without a red test. Dynamic colour and the teal fallback both go.
- **A tap on a Plán chip plans it the way the Inbox does.** It opens the editor on the first free
  stretch of the day on screen that can hold the thing, reusing `planGaps` and `plannedDraft`, so
  the tap and the drag write the same event through the same one function. Nothing is written
  without the editor being confirmed, which is how the Inbox's accept already behaves.
- **Touch targets grow by their hit area, not their paint.** The drawn sizes stay; what grows is
  what answers a finger. For an event capsule shorter than 48 dp the handle cannot have 48 dp
  without swallowing the capsule's own tap — in that case the handle keeps the capsule's height
  and the capsule's tap keeps priority, and the editor remains the way to change a short event.
- **The generator drives a real journey**, not a cold start alone: start, wait for Agenda, scroll
  it, open Den, Týden, Plán. Output lands in `app/src/release/generated/baselineProfiles/` and is
  committed.

## Settled after the builder check — my calls, 29 November

A fresh reviewer who had not seen the conversation read this document and the code, and asked
seven questions. Two are Olda's and are below. These five are mine, and are recorded here so he
can check them rather than discover them:

- **A tap on a Plán chip writes at once, with Undo — it does not open the editor.** The document
  said both, which was a contradiction of mine. The drag on that same screen writes immediately
  through `plan()` and offers five seconds of Undo, and so does accepting a ghost; the Inbox's
  accept opens the editor because what is being accepted there is a *suggestion*, not a plan being
  made. One chip must not have two outcomes, so the tap goes through `plan()` like the drag: the
  Někdy item leaves the store, the Undo bar appears, and `PlanCalendarSheet` asks its one question
  if no planning calendar is set yet. Cancelling is Undo, as it already is for the drag.
- **When no stretch on the day on screen can hold the thing, the chip says so and the tap does
  nothing.** The same vocabulary the drag already uses — a stretch that cannot take what is in the
  air dims — pointed at the chip instead. Walking forward to some other day behind his back would
  plan something on a day he was not looking at.
- **The widget follows the app's dark-mode setting, not the phone's.** It reads
  `Configuration.UI_MODE_NIGHT_MASK` today, so setting LIGHT on a dark phone leaves a dark widget
  beside a light app — plainly against this phase's own goal, and against the Phase 5 rule that
  the home screen cannot disagree with the thing it is a window onto. This costs a piece of
  plumbing that does not exist: **nothing in the app ever calls `MonthWidgetProvider.refresh`**, so
  changing the setting has to poke the widget, or the home screen keeps a stale bitmap until the
  next date change.
- **Matching is about colour. The widget's own vocabulary stays.** One dot for "something that
  day" rather than Měsíc's dot per calendar, and the scalloped cookie for today. Per-calendar dots
  would be changing what it shows, which is a non-goal, and the cookie is the reason this widget is
  a bitmap at all.
- **The generator runs with the calendar granted, against his real calendar.** A fresh install
  lands on the permission gate, so a journey that only starts the app would profile the gate and
  nothing else; and the jank the measurements found is the first Agenda scroll *with his events in
  it*, so an empty calendar would profile the wrong path. How the permission is granted is the
  builder's problem (this phone refuses `pm grant`, so it is likely UiAutomator clicking the gate
  and then the system dialog). Two consequences worth naming: applying `androidx.baselineprofile`
  also applies a plugin to `:app` and synthesises `nonMinifiedRelease`/`benchmarkRelease` variants
  — more than "one test module", still nothing in the shipped APK, and within the bend Olda
  granted; and the wake/unlock machinery that makes device runs survivable (`WakefulRunner`, the
  `wakeTheDevice` and `restoreDeviceSettings` tasks) lives in `app/build.gradle.kts` keyed to that
  project's own `connected*AndroidTest` tasks, so the new module's long run needs its own copy.

## Decided by Olda after the builder check, 29 November

The reviewer's other two questions were his, and he answered both:

- **Plán caps the font scale at 1.4× and still never scrolls.** His "shows the window whole"
  decision from earlier the same day stands, and above 140 % the text on that screen stops growing
  with his setting rather than the day stopping fitting on the screen. `ui/month/MonthCell.kt`
  already does exactly this, so the cap becomes the house pattern for this phase: where a screen
  cannot both fit and grow, it caps, and the cap is written down once rather than invented per
  screen. This also keeps the long-press drag out of a scrolling container, which matters more than
  it sounds — a drag inside a scroll means the drop's root coordinates have to account for the
  scroll offset, and that is the same class of bug as the lift that was scaling the drag it
  reported, fixed hours earlier.
- **The widget says what Měsíc says, and no more.** Public holidays get the red date number Měsíc
  already uses; weekends and observances lose the colour of their own that the Material palette was
  lending them. So the widget's eight drawing roles map onto the nine the Soft palette has, with
  one addition: the red lives in `MonthCell.kt` today as two private constants, outside the palette
  and outside `docs/design.md` → Look, and it has to come out of there into the palette so the
  widget and Měsíc read one value. That is a row added to the Look table and a small change inside
  Měsíc, and it is what lets the widget's colour test cover the colour most likely to drift. One
  consequence settled while planning: an observance's only marking *is* a colour, so losing one of
  its own would mean losing the dot — and deleting a marking is "changing what the widget shows",
  which is a non-goal. So the observance dot stays and is drawn in `textSecondary`: still there,
  no colour invented for it, and not mistakable for an event's own dot in `accent`.

## Left to the builder

- What still breaks at 200 % font and the largest display size once Plán's text is capped at 1.4×,
  and how each remaining break is repaired. Agenda, the editor sheet and the tab bar have not been
  looked at yet; where one of them cannot both fit and grow, the cap above is the pattern.
- Which of the un-audited controls actually fail 48 dp, and which of them already use Material
  components whose minimum interactive size is handled for them.
- The generator's journey details and how long it waits for each screen.
- Whether the widget needs its own legibility fix at its smallest size; the restyle may settle it.
