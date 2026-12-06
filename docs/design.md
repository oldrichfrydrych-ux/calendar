# Do-day — design & roadmap

Live version with diagrams: https://claude.ai/artifact/RGj172YjWrj7hgKmx5Zyzg (this file is the copy Claude Code reads; when they differ, the newer date wins).

Do-day is Olda's Android calendar in the Option 2 "Soft" look: Agenda as home, a Day / Week / Month calendar, Plan for dragging Inbox items into free time, and an Inbox for someday and every-week or every-month things. It sits next to the task app (`oldrichfrydrych-ux/task-app`), shares its data, and every movement on screen is a smooth, interruptible animation that explains what just happened.

## Decided on 24 November

- **Inbox:** lives in the task app (option A, see Data).
- **Phone:** fine for everything planned, including the back-swipe preview.
- **Name:** Do-day, app id and package `cz.olda.doday`, next to `cz.olda.tasks`.
- **Repo:** private (Olda switches visibility in GitHub settings).
- **Look:** Option 2 "Soft", chosen from the mockups: https://claude.ai/artifact/ELEyt6gHHJwpgedRbLJztv#artboard-S2-Agenda

## Look

Rounded and quiet: a tinted paper with white cards lying on it, pastel capsules, icons in white circles, one violet accent, and a near-black bar at the bottom. Since 2 December it is deliberately the cool half of a pair whose warm half is the task app's, so the two apps read as one piece of work while a glance still says which one you are in. What they share, what keeps them apart, and why, is `docs/superpowers/specs/2026-12-02-sibling-look-design.md`.

**Authority.** The mockups in `docs/mockups/` rule the layout and the structure of every screen. Colour, typeface and corner radii come from this section instead; where a mockup still shows a white screen, a white bottom bar or Nunito, this section wins. Olda accepted that split on 2 December when he approved the sibling design.

**Type:** Manrope, bundled in the app, weights 500–700 — the task app's typeface at the task app's weights. Titles 32 / 700, section headings 17 / 700, body 15–16 / 500–600, small text 13 / 500. Times use tabular figures.

**Still in the picker, 2 December.** Nunito, the face the app wore until now, is kept beside Manrope in Nastavení → Vzhled → Písmo for as long as Olda wants to live with the pair. It takes 700/800/900 where Manrope takes 500/600/700, because those numbers were chosen for a rounded face and a grotesk drawn on them shouts. Sizes, line heights, letter spacing and the tabular figures are identical for both, so the only thing the row changes is the typeface. When he is done, the row, its Czech strings, the stored `font_face` preference and `FontChoice` go with it. The month widget is Manrope unconditionally, even while the picker stands: wiring it to the preference would be two family files and a redraw on every change, thrown away as soon as the row goes.

| Role | Light | Dark | Used for |
| --- | --- | --- | --- |
| `paper` | #F6F5FB | #121216 | the background behind everything |
| `card` | #FFFFFF | #1C1B23 | week strip, rows, chips, sheets, the floating circles |
| `accentSoft` | #EFEDF8 | #2A2442 | suggestion rows, segmented control |
| `ink` | #1B1B22 | #F1F0F6 | everything you read |
| `quietInk` | #5A5A68 | #A7A6B4 | times, meta lines, hour labels |
| `lines` | #E3E1EC | #2A2933 | row dividers, hour lines |
| `accent` | #5B3FD1 | #9F8CFF | add button, selected day, + on suggestions |
| `onAccent` | #FFFFFF | #1B1430 | icons and text on top of the accent |
| `accentText` | #432CA6 | #C3B8FF | accent-coloured words |
| `holiday` | #C62828 | #FF8A80 | a public holiday's date number, in Měsíc and on the widget |
| `nowLine` | #C63F22 | #FF7A59 | the line across the hour grid, and the time written beside it |
| `bar` | #1B1B22 | #231F2E | the floating bottom bar |
| `barSelectedPill` | #332D47 | #3A3350 | the pill behind the selected tab |
| `onBar` | #F1F0F6 | #F1F0F6 | the selected tab's icon and label |
| `onBarUnselected` | #A7A6B4 | #A7A6B4 | the other tabs' icons |
| `barAccent` | #9F8CFF | #9F8CFF | the add button, where it sits on the bar |
| `onBarAccent` | #1B1430 | #1B1430 | the + glyph on that button |

| Calendar | Strong | Capsule | Text on capsule | Dark strong | Dark capsule | Dark text on capsule |
| --- | --- | --- | --- | --- | --- | --- |
| Work | #2D5BD7 | #D5E3FF | #1D3A8F | #8FB0FF | #22345E | #DCE6FF |
| Personal | #1E7A47 | #CDEFD9 | #145A33 | #6FD39A | #173D2A | #CDEFD9 |
| Study | #B5541A | #FFE0CC | #6B2A0F | #FFAA77 | #4A2A17 | #FFE0CC |
| Tasks | #5B3FD1 | #E6DEFF | #2E1F7A | #B8A8FF | #2E2652 | #E6DEFF |
| Family calls | #B0306F | #FFD9EA | #5C1140 | #FF8CC0 | #4A1E33 | #FFD9EA |
| Money | #9A6B00 | #FFE7A8 | #3D2E00 | #F2C14E | #43340A | #FFE7A8 |
| Home | #8A5A3C | #F3E4D8 | #5E3E28 | #D9A784 | #3D2C21 | #F3E4D8 |

Every pair above that carries text clears WCAG 4.5:1, and the pairs `ContrastTest` holds as non-text shapes clear 3:1 — `onAccent` on `accent`, `barAccent` on `bar`, `onBarAccent` on `barAccent`, the editor gutter's `accent` glyph on its `accentSoft` circle, each calendar's `strong` glyph on its own `capsule` circle, and the now line over all seven capsule fills it crosses. That last one is why the line is #C63F22 and not the task app's lighter coral, which lands at 2.75:1 over a capsule. The tightest text pair is the now line's time on light paper, at 4.68:1; the tightest shape pair is the now line over a Work or Tasks capsule, at 3.93:1. Three relationships are deliberately **not** held to a ratio, and `ContrastTest` says so: `barSelectedPill` against `bar` (1.31:1) and `onBar` against `onBarUnselected` (2.12:1), because what marks the selected tab is its label and its width rather than its colour, and both icon colours clear 4.5:1 against the bar on their own; and `lines` against `paper` (1.19:1 light), because a hairline that cleared 3:1 would be a rule drawn in ink.

**Shapes:** capsules round their ends (radius = half their height, at most 24); cards and sheets 22; chips 18–22; buttons are 44–52 dp circles. Material's own five slots are 8 / 12 / 16 / 20 / 22 — the task app's scale, and 22 at the top is what stops a bottom sheet being rounder than the cards behind it. Icons are rounded strokes; inside capsules they sit in a white circle.

**Components:** floating bottom bar with a soft shadow, near-black in both themes as the task app's is; on a dark pill the shadow reads as depth rather than as a halo. The selected tab is a violet-tinted pill with its label, and is wider than the others, which are icons alone: equal quarters cannot hold "Kalendář" beside an icon. Past a text size of 1.5× the labels come off altogether and the four tabs go back to equal shares, because a truncated word tells the reader less than the icon does. The add button at the bar's right end wears `barAccent`, a lighter violet, because the plain accent is 2.51:1 against that field. Then:  Day / Week / Month segmented control; week strip of day pills; event capsules; dashed "ghost" capsules for Inbox suggestions with a + button; progress rings for every-week and every-month goals; suggestion chips with a time.

## Navigation and screens

![The six screens](mockups/screens.png)

The mockups above are the settled design for every screen: Agenda, Den, Týden, Měsíc, Plán and Inbox. Where this document and a mockup disagree, the mockup wins — it is what Olda approved. Phases build towards it one screen at a time.

Four tabs and an add button: **Agenda** (home) · **Kalendář** with a Day / Week / Month switch at the top · **Plán** · **Inbox** · **+**. The app opens on Agenda; Kalendář remembers the last of Day, Week or Month.

| Screen | What it shows | What you do there |
| --- | --- | --- |
| Agenda | Today's summary (events, free hours, a day bar; tasks when there are task rows), then one continuous list: today, tomorrow and on; Inbox suggestions sit in the gaps. Two floating circles in the top corner: the task app, and Nastavení | scroll ahead, tick tasks, accept a suggestion with +, open an event, step into the task app |
| Day | Week strip, then an hour grid with capsules; ghost capsules where something from the Inbox fits | swipe to the next day, drag an event's edge to change its length, long-press the grid or drop the + on it to make an event at that time, accept or dismiss ghosts |
| Week | Seven bands, 6:00–22:00, so free time stands out; dashed marks where goals could go; under it, "Najdi čas tento týden" with up to two suggested slots per goal | pick a suggested slot, tap a day to zoom into it |
| Month | Month grid with coloured dots, today highlighted; the selected day's list below | tap a day to see it below, tap again to zoom into Day |
| Plán | The day drawn as the free window, whole and without scrolling, with each free stretch marked by its length; the Inbox as a strip on the right, holding goals that are behind and someday items together | arrows to walk the day, long-press a chip and drag it into a free stretch, undo for five seconds |
| Inbox | Free time this week as bars; *Pravidelně* (every-week and every-month goals with progress rings and a suggested time); *Někdy* (someday items with a length) | add, edit and delete a goal, open a row to see which events were counted, accept a suggested time |
| Event detail | The event full screen: time, calendar, place, notes, reminder | edit, delete, move to another calendar |
| Editor sheet | Rises from +: a header with a ×, a quick-add line ("zítra v 15 porada #práce na 1 h"), what it understood, then the fields, each behind an icon in a soft circle — Kalendář second, under the name. Uložit is pinned below them | type it, check it, save |

Tasks from the task app appear in Agenda, Day and Week with a checkbox; ticking one there ticks it in the task app too.

## Motion

Every animation has one job: show where something came from and where it went. Movement uses springs, a tap never waits for an animation to finish, and Android's "Remove animations" setting switches it all off. Olda asked for smooth, responsive transitions that make sense; the specifics are Claude's proposal and get tuned on Olda's phone.

**Principles**

- **Follow the finger:** anything dragged or swiped moves 1:1 with the finger, then settles with a spring that carries its speed.
- **Interruptible:** the next touch can catch any animation midway; it reverses from where it is.
- **Spatial sense:** zooming in (Month → Day, row → detail) grows what you tapped; going back shrinks it into the same place. Sideways moves (next day, next week) slide sideways.
- **One thing at a time:** one main movement per action; secondary changes (a counter, a ring) follow 50–100 ms later.
- **Fast:** most transitions settle in 150–350 ms.
- **Feel it too:** drops, snaps and ticks get a light vibration; the drag also clicks. See **Feel** below.

**Springs (starting values, all motion uses these)**

| Name | For | Compose spec |
| --- | --- | --- |
| Quick | taps, selection, colour and fade changes | `spring(dampingRatio = 1f, stiffness = 1500f)`, about 150 ms |
| Move | anything changing place or size: view switches, items moving, sheets | `spring(dampingRatio = 0.9f, stiffness = 400f)`, about 300 ms |
| Playful | things landing: a dropped Inbox item, a ticked task, an accepted suggestion | `spring(dampingRatio = 0.65f, stiffness = 400f)`, one small overshoot |

These three are Material 3 Expressive's motion system in all but name — springs by damping and stiffness, not durations — and they land close to its own tokens: Quick against the effects default (1.0 / 1600), Move against the *expressive* spatial default (0.8 / 380), Playful in the bouncy register nothing in the standard scheme reaches. They stay as they are, because they were tuned on Olda's phone and his numbers win.

The components Do-day did not write — the Switch, the radio buttons, the time picker, the ripple — ask `MaterialTheme.motionScheme` for six springs: fast, default and slow, each in a *spatial* flavour for anything that changes place or size and an *effects* flavour for colour and alpha. `DoDayMotionScheme` in `ui/motion/` builds those six out of two of the three above rather than borrowing Material's, so nothing in the app moves in a hand of its own:

| | fast | default | slow |
| --- | --- | --- | --- |
| Spatial (Move's 0.9 damping) | 800 | **400** | 200 |
| Effects (Quick's 1.0 damping) | 3000 | **1500** | 750 |

Fast and slow are the default at twice and half the stiffness — which is the spacing Material's own tokens use (expressive spatial runs 800 / 380 / 200, effects 3800 / 1600 / 800), so the six land almost exactly where Material puts them, on Olda's damping. Playful stays out of the scheme on purpose: Material has no slot for "something has landed", and that overshoot belongs to the few places that earn it, not to every switch in the app.

**Every transition**

| Moment | What you see | Built with |
| --- | --- | --- |
| Switch tab | The old screen is pushed off the side and the new one comes in behind it, the way the tabs sit in a row: left for a tab further right, right for one further left, on Move, with no fade over the top of it; the violet tab pill slides to its new place. The tapped tab's icon answers with a movement of its own — Agenda's page turns, Kalendář's grid settles square, Plán's clock hand sweeps once round, Inbox's tray lifts and drops — on Playful, and the icon fills: outlined at rest, filled when chosen, crossfading on Quick with a 1 → 1.12 → 1 pop. Every tap, including a re-tap of the tab you are on; a tap during a movement cancels it and replays from the start, and a tab that becomes current without being touched fills without popping | `AnimatedContent`, animated pill offset, `flourishAt` in `ui/shell/TabIconMotion.kt` through one `graphicsLayer` |
| Day ↔ Week ↔ Month | Zoom between levels: a Month cell grows into the Day view, a Week band opens into the day's grid; going up shrinks it back; the segmented highlight slides | `SharedTransitionLayout` + `sharedBounds` on the day container |
| Next or previous day, week, month | The page follows the finger, then springs to the next one; the title's date rolls the same way | `HorizontalPager`, `AnimatedContent` for the title |
| Open an event | The capsule or row grows into the full-screen detail; a back swipe shrinks it back as you swipe | shared element + predictive back in Navigation Compose |
| Add | The editor sheet grows out of the + button; keyboard and sheet move together | `scaleIn` on Move about a `transformOrigin` from `growthOrigin`, `imePadding`. Not `sharedBounds`: a bottom-anchored sheet growing out of an arbitrary point is a scale about a moving origin, which is also what lets it grow out of a dropped ghost |
| Drag + | A long press picks the + up; a ghost capsule follows the finger on Quick — stiff enough to sit under it rather than chase it — and the same spring carries the fifteen-minute snap, with a tick per step. Dropped on a time, the sheet grows from where it was let go; dropped anywhere that is not a time it springs back to the button on Playful and goes when it arrives; let go without ever moving, it simply goes and nothing opens. | `detectDragGesturesAfterLongPress` beside the button's own `clickable`, the shell's overlay, `DropTarget` |
| Edit | The same sheet, grown out of the detail screen's Upravit button, with the event already in it and no quick-add line. For a repeating event, saving raises the three-way question — just this one, this and all following, all of them — with the first chosen; nothing is written until it is answered | the editor sheet, `ScopeDialog` |
| Typing a quick-add | Recognised words get a colour with a small pop (to 106 % and back); tapping one fades it back to plain text | `animateColorAsState`, Playful spring |
| Accept a suggestion | The ghost capsule fills from the + outwards, its dashed border turns solid, the Inbox count rolls down by one | animated fill fraction on Move, `GhostCapsule` in `ui/day/GhostCapsule.kt`. Built in Phase 5; the fill is a flourish and never a gate, so the write goes out on the tap |
| Drag from the Inbox (Plán) | Long-press lifts the chip (bigger, deeper shadow, vibration); free slots light up; neighbours make room; drop snaps in with Playful + a tick; letting go outside flies it home | long-press drag, `graphicsLayer`, haptic feedback |
| Change an event's length | Drag its bottom edge; it stretches with the finger and snaps to 15-minute steps with a tick per step | draggable edge, haptics per step |
| Tick a task | Circle fills, a check draws itself, the title strikes through; after a short pause the row folds away, with Undo | path animation, `animateItem` |
| List changes | Rows that appear, disappear or move slide into place | `Modifier.animateItem()` |
| Scroll | The bottom bar slims (labels fold away) when scrolling down, returns on the way up; in Agenda and Day the week strip tucks under the title | nested scroll connection, animated height |
| Time passes | The now line glides to its new minute; progress rings sweep to their new value | `animateFloatAsState` with Move |
| Loading | No spinners over content; new data fades in where it belongs | fade-in on first data |

**Keeping it smooth**

- Animate position, scale and transparency through `graphicsLayer` and lambda modifiers, so a frame doesn't redo layout.
- Judge smoothness only in a release build with R8 on (`./gradlew installRelease`); debug builds of Compose are much slower.
- A baseline profile in the polish phase removes first-run stutter.
- "Remove animations": Compose's animation clock follows Android's animator duration scale; at 0 every animation ends on the next frame (MotionDurationScale). Never wait for an animation to finish before saving or moving on.
- Predictive back needs Navigation Compose 2.8+ and `android:enableOnBackInvokedCallback="true"`; shared elements need `SharedTransitionLayout` as the outer layout.

**Feel**

Haptics lead, sound adds: without the sound the vibration alone still tells the story, so a phone on silent loses nothing but the click. Four feelings and no more, named in `ui/motion/Feel.kt` so no screen picks a constant for itself, and every one of them fires on the action rather than at the end of an animation — they all still speak with "Remove animations" on.

| Feeling | When | Compose |
| --- | --- | --- |
| Tick | each fifteen-minute step of a drag: the + carried onto the grid, a Plán chip, an event moved, an event stretched. Also the Plán chip's lift — but a lift gets the vibration alone, because the sound belongs to a step | `SegmentTick` |
| Done | an event saved, moved or stretched; a suggestion taken; a goal slot or an Inbox item given its hour | `Confirm` |
| Undone | Undo, tapped in the bar | `ToggleOff` |
| Gone | the delete he tapped: the event is hidden everywhere and the screen pops back, so that is the moment, not the end of the five-second window | `Reject` |

One sound, `res/raw/tik.ogg`, played beside a Tick that is a step and nowhere else. Respecting the phone takes two things, not one, and only the first comes free:

- The `SoundPool` is built with `USAGE_ASSISTANCE_SONIFICATION`, which puts the click on the system stream. Silent, vibrate, Do Not Disturb and the system volume all govern it from there.
- That usage does **not** reach Android's "Zvuky při dotyku" switch. That switch writes `SOUND_EFFECTS_ENABLED`, which only `AudioManager.playSoundEffect` and `View.playSoundEffect` consult — no `SoundPool`, `AudioTrack` or `MediaPlayer` reads it. So Do-day reads it itself, through `WhenTouchSoundsOn` in front of the player, and watches it with a `ContentObserver` rather than asking Android inside the gesture.

Together those are why Do-day needs no switch of its own in Nastavení: his one setting really does govern it. `Clicks` is the interface; the `SoundPool` lives behind it in `ui/motion/AndroidClicks.kt`, and the tree is silent unless `ProvideClicks` turned it on, which only the running app does.

The other six sounds in `docs/proposals/2026-12-03-sound-profile.md` are not built, and neither are the two reminder vibrations: both reminder entries need new notification channels, and a new channel silently loses whatever Olda set for the old one. That is his decision, not something to slip in beside a haptic.


## Data

Events stay in the phone's calendar storage, tasks and the Inbox stay in the task app, and Do-day keeps only the links between them.

- **Do-day** (this app): Agenda, Day, Week, Month, Plan, Inbox screens; its own small store keeps only links (event ↔ Inbox item).
- **Phone's calendar storage:** every calendar on the phone (Google, Samsung or local). Do-day reads and writes events here; Android syncs it with **Google Calendar** through the Google account.
- **Task app:** tasks, lists, someday and every-week Inbox; shares them with Do-day only (apps signed with Olda's key). Its own sync talks to **Google Tasks** (task app Phase 4).

**Inbox: option A (in the task app).** One list in both apps, synced to Google Tasks. Do-day codes against an `InboxSource` interface: Phase 4 runs on a local stand-in and switches to the task app when its sharing is ready, with no screen changes.

**Rules (proposed)**

- A planned Inbox item becomes a real event in a calendar Olda picks (for example a "Plán" calendar in Google), so it shows on every device.
- Free time = the day's window minus events and tasks that have a length. The window is Olda's, set in Nastavení → Volný čas as whole hours and carried as a `FreeWindow` into every figure that depends on it (`ui/free/FreeWindow.kt`); 06:00–22:00 is the default, which is what Phase 2 pinned rather than the 8:00–20:00 this doc first proposed — forty of Olda's hundred-odd monthly events start in the six o'clock hour, and at 8–20 his busiest hour would not have appeared on the Week screen at all. Time that has gone is not free, so today counts from the clock and a day already over has nothing left. An event wholly outside the window costs no free hours but still stops the day being free — Olda's call, 28 November: free hours ask how much of his day is left, a free day asks whether the day is his, and the dentist at seven in the morning answers the second question whatever the window says. Events on a calendar ticked as *Rutina*, and events that repeat, do not count against a free day.
- Goal progress ("1 ze 2 tento týden") counts the linked events in the current week or month.
- Holidays come from Expressive Calendar's holiday source (needs internet); Czech by default.
- Ready for Windows: Android-only parts (calendar storage, notifications, the widget) sit behind small interfaces, as in the task app.

## Starting point

Do-day keeps Expressive Calendar's engine (about 1,700 lines) and replaces its screens (about 5,000 lines). The MIT licence asks that its copyright notice stays: keep `LICENSE` and a credit line in the README.

| Part | Files | Plan |
| --- | --- | --- |
| Events from the phone's calendars | `data/CalendarRepository.kt` | keep, add a small interface in front of it |
| Holidays | `data/HolidayRepository.kt` | keep, Czech by default |
| .ics import and backup | `data/Ics.kt`, `data/CalendarBackup.kt` | keep |
| Settings | `data/Settings.kt` | done, 28 November: his calendars, the free-time window, a default reminder, holiday countries and dark mode; four stored options that described nothing are gone. The planning calendar is still Phase 5's |
| Reminders | `notify/ReminderNotifications.kt` | keep |
| Home-screen widgets | `widget/` — one provider and one content builder per widget, one loader (`WidgetData.kt`), one palette, one refresh file | Měsíc is as it was. **Přidat (4×1) built on 3 December**, and with it the shared pieces: the loader, `WidgetPalette`, the icons as VectorDrawables, the two new ways into the app. **Další (2×2, down to 2×1 and across to 4×1), Dnes (4×2, wider only) and Cíle (2×2, to 2×3 and 4×2) built on 3 December**, with the refresh plumbing in `WidgetWatch.kt`. **Agenda (4×4, from 4×3 up) built on 5 December**, the only one of them that scrolls: its rows come from `AgendaContent.kt` and are handed to the launcher one at a time by `AgendaRowsService.kt`. See the table below |
| Screens, dock, glass, ten colour themes | everything in `ui/` | replace with the Option 2 screens |

**Changes in Phase 0**

- App id `com.ndev.expressive.calendar` → `cz.olda.doday`; code package `app.expressivecalendar` → `cz.olda.doday`; app name "Do-day".
- Minimum Android 8.0 (API 26) → Android 10 (API 29), the same as the task app.
- Alpha Compose BOM + Material 3 `1.5.0-alpha25` → the latest stable Compose BOM and its Material 3; Option 2 draws its own components.
- Add Navigation Compose (tabs, back swipe, shared elements); replace Google Sans Flex with Nunito (bundled).
- Keep Kotlin 2.4 and AGP 9.2 for now; line both apps up later.


## The home screen

Four cards, each a window onto one tab. Every one takes its light-or-dark from Olda's own setting
rather than the phone's, reads its numbers from one loader (`widget/WidgetData.kt`) so two cards
on one home screen cannot show two different Tuesdays, and draws its words in bundled Manrope —
a launcher does render a bundled family, which is what part two waited to find out.

| Card | Size | What it says | A tap opens |
|------|------|--------------|-------------|
| **Přidat** | 4×1 | a pill saying what to type, and a + | the editor, quick-add line focused |
| **Další** | 2×2, down to 2×1 and across to 4×1 | the one next event, where it is, and how soon ("za 25 minut"); at 2×2 also what is after it | that event's own detail |
| **Dnes** | 4×2, wider only | the date on a cookie, how many events the day holds, how many hours are free, the day as one bar across his free window with a tick at now, and the next two things under it | the capsule's event, or Agenda from anywhere else |
| **Cíle** | 2×2, to 2×3 and 4×2 | "Pravidelně" and the week, then a ring per goal with "1 ze 2 tento týden" — as many rows as fit, three at 2×2 | Inbox |
| **Měsíc** | as it was | the month, with holidays and event dots | the app |

Two rules the cards follow and the app does not have to:

- **Every number is the app's own.** Dnes' free hours come from `freeMinutesOn` with his window;
  Cíle counts with the Inbox's `counted` over the Inbox's `periodOf` and words it with the
  Inbox's own strings. A card that counted its own way would tell him he is behind on a screen
  where he is not, and he would have no way of telling which had it right.
- **A widget may never throw.** The loader catches everything and answers null, and null draws
  the "allow access" line rather than an empty card — a provider that throws disappears off the
  wallpaper and does not come back until the phone is rebooted.

What keeps them current (`widget/WidgetWatch.kt`):

- A **JobScheduler content trigger** on the calendar provider, so an event added on the laptop
  arrives in seconds. It waits ten seconds for a sync to settle, and re-schedules itself,
  because a content-trigger job runs once.
- An **inexact alarm** at `nextWake()`: every five minutes while a countdown is on screen, every
  quarter hour otherwise, and at every event's start and end. Inexact on purpose — the app holds
  `USE_EXACT_ALARM` for reminders, which are promises, and a card two minutes late with a
  countdown is not one.
- **Each provider arms the next wake and makes sure of the watch after it renders**, so a reboot
  or a force-stop heals itself at the next half-hourly tick. The job is not asked to persist
  across a reboot — that would be a permission — and `onEnabled` fires only for the first widget
  placed, so without this the watch would have been gone for good after every restart and an
  event added on the laptop would have taken half an hour instead of seconds.
- A **poke from the app** when a setting the home screen can see changes (`widgetNeedsRefresh`),
  and from the Inbox whenever a goal is written — `LocalInbox` before Phase 6, `ProviderInbox`
  since, which also wakes on the task app's own changes through the watch job above.
- `updatePeriodMillis` of **30 minutes**, the system floor, in case everything above is dropped.
  Přidat keeps 0: it has nothing that goes stale.

Only the shapes are bitmaps — Dnes' cookie and its bar, Cíle's rings — because neither is a shape
`RemoteViews` can describe and `setViewLayoutWidth`, which would let a plain `View` stand in for a
segment, arrived in API 31, two above this app's floor. Everything made of words is a real
`TextView`, so his font-size setting still moves it, and each drawn part carries its own content
description for TalkBack.

## Roadmap

Eight phases, about 12–14 weekends plus the task app link (rough estimates). Usable for reading the day after Phase 1; planning from the Inbox arrives in Phase 5. Every phase ships its own animations.

| Phase | What's in it | Rough effort | Done when |
| --- | --- | --- | --- |
| 0 · Set-up | new name, Option 2 theme, motion tokens, tab bar with animations | 1 weekend | The app with the new name, theme and bar runs on Olda's phone; tabs switch with their animation |
| 1 · Agenda + Day | real events, now line, swipe between days, event detail | 2 weekends | A week of reading the day here instead of Google Calendar; swipes and the detail transition feel smooth in a release build |
| 2 · Week + Month | week bands, month grid, zoom between views | 2 weekends | A free evening found in two taps; Month → Day → Month feels like one surface |
| 3 · Create + edit | editor sheet from +, Czech/English quick-add, drag to resize, reminders | 2–3 weekends | A week of creating every event here; quick-add gets typical phrases right |
| 4 · Inbox | someday items and every-week/month goals, suggestions in gaps | 2 weekends | **Built on 29 November.** Two weeks of goals counted correctly, and suggestions only where they fit, is Olda's own acceptance and is still running |
| 5 · Plan | drag Inbox items into free time, haptics | 2 weekends | **Built on 29 November.** A week planned in under five minutes by dragging is Olda's own acceptance and is still running |
| 6 · Task app link | tasks in the calendar, one shared Inbox | after the task app's sharing phase | A task ticked in one app shows as done in the other within a second |
| 7 · Polish | widget restyle, baseline profile, legibility and reach, the five home-screen widgets | 1–2 weekends | **Built on 29–30 November.** No stutter on first start; the widget matches the app; every word legible at the biggest font and every control hittable with a thumb, with nothing reachable by dragging alone. Olda's own checks on the phone are still to come. **All five new widgets are built: Přidat, Další, Dnes and Cíle on 3 December with the plumbing that keeps them current, and Agenda — the scrolling one — on 5 December.** See The home screen above |

A Windows version follows the task app's Phase 8.

## Carried out of Phase 0 into Phase 1

Found by the end-of-phase review, left deliberately rather than patched into Phase 0.

- ~~**Nothing can ask for calendar access any more.** Until Phase 1 adds a runtime request, `READ_CALENDAR` is denied: the month widget draws its grid and holidays but can never show an event, and a reminder can never post.~~ **Closed in Phase 1.** The permission screen is back (`ui/permission/CalendarPermission.kt`) and re-reads access whenever Do-day returns to the foreground, so granting it in Android's own settings and coming back shows the day. The widget reads events again, and reminders post again — and a tapped reminder now opens the event it is about rather than the front door.
- The launcher icon is still Expressive Calendar's cyan one, under the new name. Olda picks Do-day's icon.
- `CalendarRepository.createLocalCalendar` names its account "Expressive Calendar" and its calendar "My calendar", which become user-visible the moment that function is used again; they need Czech strings in `strings.xml` first. (The English `label`s on `CalendarView` and `WeekStart` went with those two enums on 28 November, and `DarkMode.label` is now unread — the Settings sheet spells the three choices in Czech from `strings.xml`. `reminderLabel` and `Repeat`'s labels were the two the editor made visible, and Phase 3 moved both into `strings.xml`.)
- ~~The month widget colours itself from `android.R.color.system_*`, which is dynamic colour and against the spec.~~ **Closed in Phase 7, 29 November.** The dynamic palette and the teal fallback behind it are both gone: the widget draws from `WidgetPalette`, the Soft colours written out as ints, and a device test reads both sides and fails if a role drifts from the app's. It also takes light-or-dark from Olda's own setting now rather than the phone's, and a settings change he makes pokes it — until Phase 7 nothing in the app ever redrew the widget, so the home screen kept yesterday's answer until midnight. What it marks follows Měsíc: a public holiday's number is red, weekends wear no colour of their own, and an observance keeps its dot in the secondary grey.
- ~~On the phone, `connectedDebugAndroidTest` fails spuriously about one run in four with "no compose hierarchies found" — the test runner racing the activity it just launched. Re-run before believing a red device suite.~~ **Solved in Phase 1, and it was never a race.** A sleeping phone never resumes the activity the Compose test rule launches, so nothing composes: measured at 42 failures out of 48 with the screen off and 0 with it on. Waking it before the run was not enough either — it dozes again part way through. `WakefulRunner` holds a screen-bright wake lock for the whole instrumentation (test code and a debug-only WAKE_LOCK; neither ships), and `wakeTheDevice` dismisses the keyguard. Four consecutive runs from a sleeping phone, all green, so a red device suite now means a real failure. A phone with a PIN on the lock screen still needs unlocking by hand.

## Carried out of Phase 1

Found by the check on the phone and the end-of-phase review on 26 November, left deliberately rather than widened into Phase 1.

- ~~**Czech holidays are now shown nowhere in the app.**~~ **Closed in Phase 2.** `HolidaySource` reads `HolidayRepository` for the app itself: the name sits in the day header in Agenda and Den, and the date turns red in the Měsíc grid.

- ~~Birthdays arrive twice.~~ **Closed in Phase 2** — `ui/free/Collapse.kt` folds a title that appears twice on one day as an all-day event from two calendars into one row.
- ~~Editing and deleting an event are Phase 3.~~ **Closed in Phase 3.** Upravit and Smazat sit together on the detail screen, a repeating event is asked about before either happens, and a delete waits five seconds behind an Undo.
- ~~An unticked calendar can still buzz.~~ **Closed in Phase 3.** `postDue` takes Olda's ticks and drops alerts from calendars Do-day does not show, while still marking them fired so they do not come round again.
- Olda's own acceptance — a week of reading his day in Do-day instead of Google Calendar — is still running.

## Carried out of Phase 2

Checked on the phone in a release build on 27 November: all three levels, the zoom, the free counts and the new Den header read right to Olda.

- Icons are drawn in Agenda, Den's capsules and Měsíc's day list, and deliberately nowhere else: a glyph does not fit a Týden block, and in a Month cell it would crowd out the dots, which are that screen's whole signal.
- ~~The free-time window is not settable.~~ **Closed on 28 November.** It is a `FreeWindow` value in `ui/free/FreeWindow.kt`, stored in two preference keys and set in Nastavení → Volný čas; the free hours in Den and Týden, the free days in Měsíc, and the Týden bands and axis all read the one he picked.
- Dots in a Měsíc cell stop at three, and all-day events earn none, so a cell cannot say how much is on a crowded day — only that it is not free. The day list below is where that is read.
- No per-band free-hours figure in Týden, and no minimum usable gap anywhere: a twenty-minute hole counts as twenty minutes. Phase 4's suggestions will need a threshold; inventing one here would have changed a rule two phases are built on.
- ~~An all-day commitment is marked but still counted free.~~ **Closed on 29 November: dovolená den bere.** A non-routine all-day event — leave, a conference — costs the day its free status *and* all its free hours. `isAway` in `ui/free/FreeTime.kt` is the one rule, read by `isFreeDay`, by `freeMinutesOn` and so by every bar and figure, and by Phase 4's suggester. A birthday or a name day still costs nothing: it repeats, or it sits on a calendar marked as routine.
- ~~**One calendar query per thing on screen.**~~ **Closed on 1 December.** `CalendarStore` keys on the day now, so a window it already has the days for is answered without a word to the provider, and a window half covered asks for the half it has not seen.
- ~~**Holidays are read and parsed on the main thread.**~~ **Closed on 1 December.** The repository takes its dispatcher as a seam, defaulting to IO, and the whole read goes through it rather than only the network leg.
- ~~**Two icon keywords are too eager.**~~ **Closed on 1 December.** A keyword has to start where a word starts, so "let" no longer finds "balet" nor "hovor" "rozhovor"; and an audit moved from the meeting glyph to work.
- The device suite's old "no compose hierarchies found" race is **back under some conditions** — the activity-launch half of it, not the sleeping-phone half that `WakefulRunner` closed. On 27 November it cost two to six tests a run while the phone was on wireless debugging and in use, and the same was measured on the commit before that day's fixes, so it is the environment and not the code. Each class passes; run the suite in a couple of class-filtered batches when a full run keeps coming back red.

## Carried out of Phase 3

Reviewed on 28 November, a day late — the report is
[`docs/superpowers/reviews/2026-11-28-phase-3-review.md`](superpowers/reviews/2026-11-28-phase-3-review.md).
Seven findings, all fixed the same day; three of them had been losing real events. An occurrence
he had moved and then deleted came back, because deleting an exception row hands the day back to
the series; a cut left the series' own exceptions behind it, so "this and following" made a
duplicate and "delete this and following" left an event he had deleted; and two deletes inside
the five-second Undo window kept the first event, with a test pinning that as intended. Also: a
counted series split past an occurrence he had cancelled or moved ran one time too many; any
Czech word beginning like a weekday was eaten as one ("čtvrtletí" → Thursday); and a calendar
changed on a single occurrence was thrown away silently, which the scope question now refuses to
let him do.


- ~~**The editor has no date or time pickers.**~~ **Closed on 28 November** by "setting a time",
  which is the section below: the line turned out not to be enough on the very first edit, as
  this note predicted it might.
- ~~**The quick-add line is not coloured.**~~ **Closed on 1 December.** The recognised words are
  coloured where they were typed, and the ones that have just arrived pop to 106 % on Playful
  and back on Quick. The chips keep the tap that gives a word back: inside an editable line a
  tap belongs to the cursor.
- **The Inbox was a stand-in**: `InboxSource` with a local JSON store and a plain list. Phase 4
  built the real one — goals, free time as bars, suggestions in the gaps — and Phase 6 handed it
  to the task app: `rememberInbox()` returns `ProviderInbox`, which reads and writes the task
  app's rows through its provider, and `LocalInbox` stays behind as a safety copy that no screen
  reads.
- **Left out on purpose**, all named in the Phase 3 design: dragging an event to another time or
  day (Phase 5's gesture), recurrences more complicated than the five frequencies, guests, and
  more than one reminder per event.
- ~~**Leave is marked but still counted free**~~ — carried on from Phase 2 and **closed on
  29 November**: it now costs the day. See Phase 2's list for the rule.

**Running the tests after Phase 3.** Most of the suite is `gradlew.bat testDebugUnitTest` and
`gradlew.bat connectedDebugAndroidTest --rerun` as before, but ten tests write to the real
calendar provider — the eight recurring writes and the two reminder ones — and those skip under
a normal run, because the debug build is a package of its own that Gradle reinstalls (and this
phone wipes its permissions when it does). To run them:

```
gradlew.bat assembleDebug assembleDebugAndroidTest
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class cz.olda.doday.data.RecurringWriteTest cz.olda.doday.debug.test/cz.olda.doday.WakefulRunner
```

`-g` grants the runtime permissions at install time, which this phone allows although it refuses
`pm grant`. Two warnings worth keeping: a skipped assumption prints **"OK (2 tests)"** under `am
instrument`, with no dots and no mention of skipping, so a green line there can mean nothing ran;
and **a test that ends with a dialog still open takes the next test's activity launch with it** —
four or five "no compose hierarchies found" failures a run, on a phone that was awake the whole
time. Close dialogs before a test ends.

## Carried out of Settings

Built on 28 November, after Olda's *"v nastavení není prakticky nic kromě kalendářů"*.

- **The window is one pair for every day.** No different hours at weekends, and no per-day
  window: Phase 2 settled on one and nothing since has argued with it. It is whole hours only,
  with the end at least two hours after the start, because this is the one setting that can make
  every free figure in the app nonsense.
- **Left out on purpose**, all named in the Settings design: week start (Monday is pinned in
  `DayFormats`; Olda's phone is en-CZ, so following the region would start his week on Sunday),
  a default view (Kalendář remembers the level he used last), a show-holidays switch (they are
  always drawn; the useful control is which countries), week numbers, dynamic colour and AMOLED
  black.
- **Five countries, not a picker.** Česko, Slovensko, Rakousko, Německo, Polsko, with nothing
  ticked meaning the phone's own region. A search screen for a thing he sets once would be a
  search screen he never opens.
- **The widget now follows the app.** Deleting `weekStart` and `showHolidays` means
  `MonthWidgetProvider` reads `DayFormats.weekStart()` and always draws holidays, so the home
  screen can no longer disagree with the thing it is a window onto. Its restyle is still Phase 7's.
- **Nothing in the sheet is a section of its own.** Five sections in one scrolling sheet; if it
  grows again, that is when it becomes a screen.
- **The default reminder reaches exactly one place** — a new draft. An event Olda opens to edit
  keeps the reminder it already has, whatever is set here.

## Carried out of setting a time

Built on 28 November, after Olda found on the phone that an event's time could not be changed at
all — the quick-add line is hidden on an edit, by design, and the start and end were two words
that were not clickable. Phase 3's own carried-out list had predicted it: *"The first thing to
add if the line turns out not to be enough."*

- **The date picker is only tested as far as opening.** Material's calendar is driven by
  localised content descriptions, so a test that picked a day would be a test of Czech date
  formatting; the time path is tested end to end through the keyboard half of the dialog, and
  `movedStart` / `movedEnd` are unit-tested at every edge. Picking a date is on Olda's list.
- **No edge auto-scroll while dragging.** The grid is twenty-four hours tall inside a scroll and
  the bottom of it sits behind the floating bar, so some visible hours cannot be dropped on: he
  scrolls to the hour first, then drags. The first thing to add if the gesture turns out to be
  cramped.
- **No long press in Týden**, and no dragging of an existing event — the second is Phase 5's
  gesture and the roadmap says so.
- **A Týden band snaps to the hour, Den's grid to the quarter.** One rounding function, two
  grains: sixteen hours across a thumb's width makes a quarter of an hour half a millimetre.
- **The sheet's growth is approximate on the very first opening**, because the origin is a
  fraction of bounds that have not been measured yet; it comes up from the bottom that once.
- **Found on the way and fixed**: the editor's state was keyed on a clock that ticks every
  minute, so a sheet left open quietly forgot what was in it. The builder check found it by
  reading the design, not by anyone losing a line.

## Carried out of Phase 4

Built on 29 November. Olda's own checks on the phone — his real goals counted against what he
knows he did, each suggestion judged as a time he would actually choose, the bars against
Týden's figure for the same week, and the ring, the expansion and the bars in a release build —
are still to come, and so is the roadmap's acceptance of two weeks of correct counts.

- **No "Najít čas".** The Screens table promised a button that places everything at once; the
  design's builder check cut it, because one slot per goal is already the answer to "what now"
  and a button that rearranges a week belongs to Phase 5's Plán, where dragging makes it
  correctable. The row has been changed to match.
- **The bars are not tappable** and carry no number. Tapping a day belongs to Týden, and a bar
  that looked like a button but opened nothing would be worse than one that plainly is not.
  **The second half of that was reversed on 5 December**: the mockup writes the hours over each
  bar, and the mockup wins. The audit's reason is the same one that makes the bars readable at
  all — they are scaled to the week's fullest day, so an hour and four hours can draw the same
  short stub, and a day already behind him drew that stub too. The hours are written now, and a
  day that is over says nothing and is dimmed instead. Still not tappable.
- **No dragging in the Inbox** — a goal is placed by accepting its chip, which opens the editor.
  Dragging an item into a gap is Phase 5's gesture and the roadmap says so.
- **No streaks and no history.** A goal knows this week (or this month) and nothing else: the
  count is read off his calendar every time, so there is nowhere for a streak to live and
  nothing to lose when a goal is renamed.
- **A goal is matched on the title alone**, as a plain substring of the folded title, so "Gym"
  counts "Gymnázium". That is deliberate and it is why a row opens to the events it counted —
  showing them is how he notices — but it means a short goal name can quietly over-count. Narrow
  the name; there is no exclude list.
- ~~The suggester is stricter about all-day events than the free-hours figure beside it.~~
  **Closed the same day.** The suggester refused a day he is away while the bar beside it drew
  that day wide open, because an all-day event consumed no hours. Asked about it, Olda settled
  the question Phases 2 and 3 had both carried: *dovolená den bere*. There is now one rule,
  `isAway`, and the bar, the free-day count and the suggester all read it.
- **A preferred hour is the median of the past four weeks** of a goal's own occurrences, with
  all-day ones left out — and the spec's "last eight occurrences" is not enforced, because four
  weeks of a twice-weekly goal is the same set. It would start to matter only if the window ever
  widened. A goal with nothing behind it gets five in the afternoon in the earliest gap that can
  hold it, and a hour that snaps past midnight is ignored rather than used.
- **One slot per goal, and the order between goals is fixed**: the goals with least room left to
  catch up go first, then the longest. A slot handed out is held as booked for the rest of the
  pass, so two chips never overlap — but nothing rearranges what he has already accepted.
- ~~The Motion table's "Accept a suggestion" row is still owed.~~ **Built in Phase 5**, with the ghost capsules in Agenda and Den.
- **A ticked holiday calendar would blank a holiday out.** Any day carrying a non-routine
  all-day event now costs its hours, and Google's holiday feeds write individual all-day events
  with no RRULE — so a ticked, non-routine holiday calendar would read a public holiday as a day
  he is away: no free hours, no free day, no slot, on what is prime gym time. Olda has none
  ticked as of 29 November, so it does not bite today; if he ever ticks one, it has to be marked
  as routine in Nastavení. Birthdays are safe, since Contacts writes them yearly.
- **Found on the way and fixed**: a prefilled draft bypassed his reminder default from
  Nastavení. The editor read the draft's own reminder, and a draft nobody has given one carries
  `EventDraft`'s inherited ten minutes — so every captured Inbox line saved since Phase 3 went in
  with ten minutes. The builder check predicted it; the fix is one line in `EditorState` and
  covers both paths.

## Carried out of Phase 5

Built on 29 November, to the approved "Plánovat" mockup. Olda's own checks on the phone — a real
week emptied out of his store and timed, a planned thing found in the calendar he chose, a
refusal, an undo, the move gesture on a one-off and on a series, the ghosts in Agenda and Den,
and all of it in a release build — are still to come, and so is the roadmap's acceptance of a
week planned in under five minutes.

- **Den still has no edge auto-scroll.** Moving an event from the morning to the evening there
  means scrolling first, then dragging. Plán is where long moves are made now, because it draws
  the whole window without scrolling; that is why the gesture could ship without it.
- **No dragging across days in Plán.** The screen shows one day and the arrows change it.
  Dragging a chip to "next Tuesday" would need a week on screen, which the mockup does not have.
- **The arrows are bounded** to the window the events are loaded for — the current month plus
  the week around it. Past that the screen would draw a day whose events were never fetched.
- **No automatic planning.** Nothing arranges the week; "Najít čas" stays cut.
- **A scoped move cannot be undone, and does not offer to be.** A one-off move is taken back by
  writing the old time; "this one" leaves an exception row behind and "this and the rest" splits
  the series in two, and neither is reversed that way. The scope question is the deliberate step
  there instead.
- **"Neighbours make room" was not built.** The Motion table asks for it when a chip is lifted;
  doing it would mean re-laying out the grid on every frame, which the design's own rule
  forbids. What the grid does instead is dim the stretches that cannot take what is in the air.
- **A goal's count on Plán is read against the day on screen**, not today, so walking into next
  week shows next week's number. The Inbox's rows still count against today, because that is the
  week they are about.
- **The wide window is no longer gated on a tab.** Four screens read it now, so it is loaded once
  the calendar permission is granted — which is also the gate that keeps a query from reaching
  the provider before Olda has said yes.
- **A planned thing carries nothing but its word, its time and his reminder.** No note saying it
  came from the Inbox, no colour of its own: it is an event like any other, which is the whole
  point of not keeping a second record.
- ~~Known, not fixed: the very first drag on Plán's opening day can be refused.~~ **Fixed on 29
  November, and it was three things at once.** The one that made it look like the opening day:
  the chip's lift is a `graphicsLayer` that scales it by eight per cent, and it sat *outside* the
  gesture — so Compose handed the gesture coordinates in the layer's own scale and every drag
  arrived 8 % short. On the opening day the only free stretch is the evening, which is the
  longest drag on the screen, and 8 % of it is most of an hour: the drop landed before the
  stretch and was refused. Walk to tomorrow, where the whole window is free, and the same error
  lands inside a gap, which is why no test and no arrow tap ever saw it. The gesture now sits
  above the lift and reads the finger's own position instead of adding up deltas. The other two
  were in `dropAt`, and both made a lit outline refuse: the quarter-hour snap was applied before
  the stretch was looked up, so the top of any stretch that begins off the quarter rounded
  backwards out of it — and on today every stretch begins at the clock; and a point too near a
  stretch's end was refused rather than slid back to the last minute that fits. A lit outline now
  takes the thing anywhere inside it, and the ghost shows the slot for the whole drag, so what he
  lets go of is what he was looking at. The four earlier attempts (drop-target ownership,
  re-registration order, reading the latest values, where the measurement is remembered) each
  fixed something real and none of them was this; what found it was logging the numbers on the
  phone rather than reasoning about the code.

## Carried out of Phase 7

Being built on 29 November, to the design in
`docs/superpowers/specs/2026-11-29-phase-7-polish-design.md`.

- **The screen reader is out, not owed.** The roadmap row used to say "TalkBack reaches every
  action". Asked on 29 November what that meant to him, Olda said he has never used TalkBack and
  what he needs here is visual. So the row now says what it is for: legible at the biggest font,
  hittable with a thumb, and nothing reachable by dragging alone. This is a decision, not a
  postponement — Do-day is one sighted person's calendar, and a screen-reader pass would be a
  weekend spent on a user who does not exist. If that ever changes, the work starts from the
  `contentDescription`s that are already on every icon.
- **Nothing is reachable only by dragging any more.** Plán's chips had no tap at all, which made
  emptying the store a long-press drag or nothing. A tap now plans the thing in the earliest free
  stretch that can hold it, through the same writer the drag ends in.
- **Forty-eight dp is reserved, not painted.** `ui/layout/touchTarget()` grows the box that
  answers a finger; `ThumbTarget` is that box with the tap and the test tag on it, for the six
  controls that paint themselves and so cannot share a chain with the reservation. Plán's arrows
  were 40 dp, Agenda's settings and the detail screen's back 44, the ghosts' accept and dismiss 24
  and 28, the Inbox's slot chip and its words 29, Nastavení's *Rutina* chip 25 and its colour
  swatches 28, the detail screen's two words 40. The drawn sizes are all unchanged, and a device
  test reads both the room and the paint so that cannot quietly stop being true — it was not true
  for a few hours: four of the first nine applications replaced a `size` instead of nesting inside
  it, which grew two circles by 4 dp and two chevrons from a 24 dp vector to 32, because an `Icon`
  scales its glyph to the room it is given.
- **The resize handle takes a third of its capsule, not half.** It lives inside a clipped capsule,
  so its hit area can only grow inwards, and half put its top edge exactly on the middle of a
  ninety-minute event — a drag from the middle resized instead of moving, and ninety minutes came
  out a hundred and ninety-five. A third keeps the centre on the move side for any capsule, and it
  never goes below the 14 dp strip it has been since Phase 3. A capsule too short to spare a third
  keeps that strip, which covers its own middle as it always did; the editor is how a short event's
  end gets changed.

- **The baseline profile earned its module.** The risk the spec wrote a rule for did not happen:
  `androidx.baselineprofile` 1.5.0 configures on AGP 9.5.2 without complaint, so the test-only
  `:baselineprofile` module stands and `CLAUDE.md` records the bend. Measured on the phone,
  release build, first run after install, before and after:

  | | Before | After |
  | --- | --- | --- |
  | Compilation at install | `status=verify` | `status=speed-profile`, `reason=install-dm` |
  | Cold start, median of five | 246 ms | **218 ms** |
  | First Agenda scroll | 294 frames, 15 janky (5.1 %) | 306 frames, 11 janky (3.6 %) |
  | Worst frame in that scroll (99th) | 93 ms | **26 ms** |

  The start was never the problem; the 93 ms frame was, and it is gone. That frame is the hitch
  the roadmap's "no stutter on first start" was about, so the number to keep an eye on in later
  phases is the 99th percentile, not the start.

- **The profile has to be installed with its `.dm` beside the APK.** `adb install -r app-release.apk`
  on its own leaves `status=verify` and buys nothing: the profile ships inside the APK, but plain
  `adb install` does not act on it. Gradle's `installRelease` passes the `.dm` and so gets
  `install-dm`. To have the permission granted *and* the profile applied in one go:
  `adb install-multiple -r -g base.apk base.dm`, with the `.dm` from
  `app/build/intermediates/dex_metadata_directory/release/compileReleaseArtProfile/0/`.

- **Test tags now reach UiAutomator**, through one `testTagsAsResourceId` on the shell in
  `MainActivity`. The generator's journey had no other way to find a tab: it runs from another
  module, so it cannot read a Czech string from `strings.xml`, and clicking by coordinates would
  be a journey that silently stops matching the app. In Compose 1.13 the import is
  `androidx.compose.ui.semantics.testTagsAsResourceId`, not the `ui.platform` one every older
  example shows.

- **The profile covers what it was collected for, and not the widget.** 94 of its lines are
  Agenda's own classes, 104 Týden's, 53 Plán's — and none the widget's or Měsíc's, which is
  correct: a home-screen widget is not on the path of a cold start, and Měsíc is not a screen a
  first minute with Do-day reaches. If Měsíc ever becomes one, the journey is where to add it.
  **Revised 5 December.** The journey now visits Měsíc, pages it once either way, visits Inbox
  and opens the editor, because the audit that day found the only frames the app still drops
  being dropped on a screen the profile did not cover. A profile is not only about cold start:
  the classes a screen loads on first sight are loaded once whenever that first sight happens,
  and paying for them during a page change is paying for them at the worst moment. The widget
  stays out, for the reason above. An event's detail stays out too, and for a different reason:
  the journey insists on everything it looks for, and reaching a detail screen means tapping an
  event that exists, so a day with nothing on it would turn a profile run red about nothing.

## Carried out of the tab change, 30 November

Olda, on his phone: "při přechodu z agendy do kalendáře se podivně překrývají události". Frames
of the change, caught with the test clock held and read off the screen, showed two faults, both
invisible at full speed and obvious at 66 ms.

- **A tab change is sideways now, not a fade.** Agenda and Den are both lists of the same day,
  and neither painted a background, so a cross-fade drew Agenda's dates over Den's hour labels
  for the length of it. Every tab now paints its own background and the two slide past each
  other in the order they sit in the bar, on Move — `tabStep` in `ui/shell/TabStep.kt` says
  which way, and answers null for anything that is not a tab change, so opening an event keeps
  the fade it grew out of. No cross-fade between two screens can avoid this: the only cures are
  a gap in the middle, which costs 150 ms of hand-picked waiting on every tap, or moving them
  apart, which is what the bar already says is happening.
- **A shared element is one drawing, not one event.** `eventKey` named the event and the day
  alone, so Agenda's row and Den's capsule for the same hour were, to Compose, one thing. While
  both screens were on stage it paired them, lifted both out of the screens they belong to —
  and painted neither: 14 788 pixels of capsule before the change, 0 in the middle of it. The
  key now carries the surface it is drawn on (`EventSurface`: Agenda, Den, Měsíc, or nowhere for
  a detail opened from a notification), and the detail route carries the surface it was opened
  from, so a row still grows into the detail it opened and pairs with nothing else.

## Checked against M3 Expressive, 30 November

Olda asked whether the motion follows Material 3 Expressive. Compared against the tokens
themselves — `ExpressiveMotionTokens.kt` and `StandardMotionTokens.kt` in androidx — rather than
against anyone's summary of them.

- **In substance, yes.** The app is spring-driven throughout: every `animate*AsState`, every
  enter and exit in the whole of `app/src/main` names Quick, Move or Playful, and there is no
  `tween`, no `durationMillis` and no animation left on a Compose default anywhere. That move
  from durations to springs is the whole of what M3 Expressive changed about motion.
- **The components were the exception, and now are not.** They were on Material's standard
  scheme, which is stiffer than anything here and never overshoots. They now move on
  `DoDayMotionScheme`, which is Move and Quick spread into the six springs Material asks for:
  see the table under the springs above. Taking Material's own expressive scheme was the
  easier answer and was what we did first; building it from Do-day's springs means the answer
  stays right when Olda next retunes them on his phone.
- **Two deviations stand, knowingly.** Quick carries the Plán chip under the finger and its lift,
  which by M3's letter is spatial motion on an effects spring — but a soft spring there means a
  ghost that chases the finger instead of sitting under it, and the finger is the point. And
  there is no slow register: three springs, where Material has six. A calendar on a phone has
  nothing that wants two hundred stiffness.
- **One thing the Motion table promises and the app does not do.** "List changes · rows that
  appear, disappear or move slide into place · `Modifier.animateItem()`" — `animateItem` is used
  nowhere, so Agenda's list jumps when it changes. Not an M3 question; found while looking.

## Carried out of the rests, 1 December

Olda asked what was left and then said to finish all of it. Eight things this document had
recorded against the code, worked through in order; the plan is
`docs/superpowers/plans/2026-12-01-the-rests.md`.

- **The three the Motion table had promised and the app did not do.** Rows now slide into place
  rather than jumping — `rowMotion()` in `ui/motion/`, on the Inbox's two lists and Měsíc's, and
  Agenda's days animate their own height because their rows are a Column inside one lazy item
  and not items of their own. The + springs back to its button when it is let go over nothing.
  The quick-add line colours what it understood where it was typed.
- **Two performance notes, both closed.** `CalendarStore` is keyed on the day, and the holiday
  cache is read off the main thread.
- **The icon table matches on word starts**, which is a rule rather than a patch: the two
  keywords this document named were two instances of `in` not knowing where words begin.
- **The editor sheet was measured at twice the font** and nothing needed repairing, which is
  the same answer Phase 7 got for the other four surfaces.
- **Every device test runs now.** Eighteen of them wanted calendar access the phone would not
  grant, so they skipped themselves on every run — a hole in the safety net with nothing to say
  there was one. 338 of 338, nothing skipped.

Three things were found on the way, none of them on the list:

- **"Ranní let" earned no icon at all**, because the keyword was written `"let "` with a space
  and nothing follows the last word of a title.
- **The day-keyed index was wrong in a way only the device suite could see.** Thirty-eight
  tests went red: a bounded cache can drop the front of a window while the back of it is still
  being written, and Agenda asks for a hundred and eighty days at once. What `load` returns is
  read out before anything is written back.
- **One test passed only because every run uninstalled the app.** `aDarkModeChangePokesTheWidget`
  asserted a change from whatever happened to be stored, and the wipe between runs hid it.

## Carried out of the widgets, 5 December

Agenda, the fifth and last of them, built to `specs/2026-12-03-widgets-design.md` and the plan in
`plans/2026-12-05-widgets-part-three.md`. Four decisions the spec did not make, and one thing it
got wrong.

- **The spec's own constraint was wrong about where the collection API lives.** It said
  `androidx.core.widget.RemoteViewsCompat` and `RemoteCollectionItems` were "already on the
  classpath through `androidx.core`". They are not: `androidx.core:core:1.19.0` holds no
  `androidx/core/widget/RemoteViews*` class at all, and `RemoteViewsCompat` is in a separate
  artifact, `androidx.core:core-remoteviews`, which this build does not depend on. Adding it
  would have been a new library, and `CLAUDE.md` says to ask Olda first. So the list is fed by
  the platform's own `RemoteViewsService` and `RemoteViewsFactory`, in Android since API 11:
  no dependency, and one code path from API 29 up. The platform's `RemoteCollectionItems` is
  API 31 and would have needed a fallback for 29 and 30 anyway, so it would have bought nothing.
- **A mutable `PendingIntent`, deliberately.** A row's tap works by the launcher merging that
  row's extras into the list's one template, and an immutable template reaches the activity with
  none of them — every row would have opened the Agenda tab instead of the event it sat on. The
  template's component stays pinned to `MainActivity`, so what a row can change is the extras and
  nothing else. The card's own two taps, the header and its +, are immutable as everywhere else.
- **No task rows.** The spec said the mockup's task row "waits for Phase 6", and Phase 6 shipped
  on 4 December — but the app's own Agenda screen still draws no task rows, only the button into
  the task app. The widget matches the app. When that screen grows task rows, this list grows
  with them.
- **A day with nothing on it gets no header.** The spec asks for a header for every day after
  today and, separately, for a "Do neděle nic" line when there is nothing ahead; a column of
  seven bare headers is not what that line describes. A day earns a header when it has a row.
- **Sixty rows, and that is the cap.** About cost, not about a crash: the launcher holds every row
  it has been handed and fetches them one at a time, and sixty is far more than a 4×4 card scrolls
  through. This said "one Binder transaction, about a megabyte for all of them together" until the
  review on 5 December — that limit is real, but it belongs to `RemoteCollectionItems`, where the
  rows travel together, and Agenda deliberately uses the rows *service*, where each row crosses on
  its own. A cut never leaves a day header with nothing under it, and the line that stands in for
  a list travels with every read rather than only with an empty one: the header and the rows are
  drawn from two different asks, and when those disagreed the card was a header over a blank body.
- **The card shows seven days and is read from five weeks.** A goal is counted over its whole
  period and offered at the hour Olda usually keeps for it, and both of those look backwards: a
  weekly goal run on Monday is invisible to a window that starts on Thursday, which counts none
  of it and offers him a run he has already had. Agenda reads the Inbox screen's own window, so
  the app and the home screen cannot offer two different Tuesdays. Found in the review.
- **One read per refresh, held for the rows service.** The header and the list are drawn by two
  different asks — the provider's, and the launcher's call into the rows service — so the
  provider's read is kept for half a minute and handed on. Two reads meant two calendar queries
  and two starts of the task app for one refresh, which is the cost part two took out of Dnes.
- **A row's tap carries the row's own intent and nothing else.** The launcher merges a row's
  extras *into* the list's template and never over it, so a template that asked for the Agenda
  tab asked for it on top of every row: the event's detail opened and the tab switch behind it
  popped the detail off again. The template is the app alone. Found in the review.
- **Midnight has to be answered, not just filtered.** `AppWidgetProvider` handles the
  `APPWIDGET_*` actions and drops everything else, so the manifest's `DATE_CHANGED`, `TIME_SET`
  and `TIMEZONE_CHANGED` reach the card only because `onReceive` is overridden. Agenda needs it
  most: at midnight every header moves down a day and "Zítra" becomes today.
- **A multi-day event reads as the day its row is on.** Four readings of one event: the day it
  begins says when and "pokračuje"; a day it swallows whole says "celý den", which is what Den
  does with the same event and what a real all-day event says; the day it ends says "do 09:00",
  because its start belongs to another day. It drew "18:00 · do 09:00" on all four days of a
  Friday-to-Monday trip until 5 December — on the Saturday between, two times that happen in
  neither of that row's hours. The same reading fixed an all-day event saying "do 00:00".
- **A header says the weekday once.** "Sobota" on the left and "sobota 5. prosince" on the right
  was one word twice, and TalkBack read it twice. The date keeps its weekday only when the word
  on the left is a relative one — "Zítra" / "pátek 4. prosince", the spec's own pairing — and
  drops it when the left-hand word is the weekday itself: "Sobota" / "5. prosince".
- **"Do středy nic" needs a word list.** Czech puts the weekday in the genitive after "do" and
  the platform only knows the nominative, so the seven forms are a `string-array` in
  `strings.xml` indexed by `DayOfWeek`.
- **Olda's own checks on the phone are still to come**: placing it, scrolling it, resizing it from
  4×4 down to 4×3, a tap on a row, on a suggestion's + and on the header, and watching it catch up
  after an event is added in Google Calendar on the laptop.

## Carried out of the audit, 5 December

Olda asked for a whole look at the app — "jestli je v aplikaci vše optimalizované jak jen může
být" — so every number below was measured on his own phone, on a release build, and the ones
worth keeping are written down here. Measurement first, opinion second.

- **Startup is not a problem and the profile works.** Six cold starts: 231, 245, 235, 245, 266,
  305 ms. The shipped profile is `assets/dexopt/baseline.prof`, 8.5 kB.
- **One screen dropped frames, and only one.** On a 120 Hz phone (8.3 ms a frame): Agenda
  scrolling 0.45 % janky, Kalendář scrolling 0.34 %, Kalendář paging 2.86 %, Den scrolling
  0.91 % — and **Měsíc paging 11.76 %, 40 ms at the 99th percentile**. The cause was in
  composition on the main thread: forty-two cells each walking the month's events twice, plus
  the header's free-day count walking them once a day, eighty-five passes a page. One pass
  (`eventsByDay`) took it to 4.21 % and 16 ms, which is where the other pagers are. No
  background dispatch was needed, so nothing appears a frame late.
- **A baseline profile is not only about cold start.** The journey covered the four screens a
  first minute touches, so the classes Měsíc needs were being compiled during a page change.
  See the profile note above.
- **The floating bar needs one clearance, not six.** Plán's was forty dp short, which put the
  last hour of his day behind an opaque bar — drawn, measured, droppable, invisible. `BarClearance`
  in `DoDayApp.kt` is read from the bar's own height now. The lesson for tests: `assertIsDisplayed`
  says nothing about what is on top, so the new test compares bounds.
- **The widgets cost nothing to run.** One refresh wakes five providers that each read the
  calendar separately, which is work that could be shared — but over 1 h 18 min of the phone's
  own battery accounting Do-day used 13.2 s of user and 6.9 s of system CPU, and about 20 ms of
  it with the screen off. Measured, not a problem, left alone.
- **Already as good as it needs to be,** each checked rather than assumed: the APK is 3.5 MB and
  the release build both minifies and shrinks (the widget provider, its service and all fifteen
  Agenda resources verified present in the APK with `aapt2`); every calendar query runs on
  `Dispatchers.IO`; Agenda's list has keys and content padding; memory sat at 96 MB PSS with one
  Activity, fifteen Views and no leaked Context; `ContrastTest` already holds sixteen
  text-and-icon pairings to WCAG in both themes; touch targets are 48 dp.
- **The Inbox bars could not be read, and the mockup had the answer.** They are scaled to the
  week's fullest day, so an hour and four hours draw the same short stub — and so does a day
  already gone. The hours are written over each bar now, as the mockup has them, carried down
  with the bar's own top by the number that scales it so nothing re-lays out while a bar grows.
  A day that is over says nothing and is dimmed. This reverses half of a Phase 4 decision; see
  Carried out of Phase 4.
- **One leak of my own, from the same day.** `AgendaSnapshot.take` refused a stale read but went
  on holding it, so five weeks of instances stayed alive for the life of the widget process. It
  is cleared now.
- **Two things the audit wanted to change and the mockup settled.** Měsíc's "6 volných dnů" does
  not say that it counts forward, which reads oddly on the last day of a month — but that is the
  wording the approved mockup carries, so it stands. And Plán's Inbox strip is a third of the
  phone wide by design; its empty line gets a non-breaking space so it breaks after "nečeká"
  rather than orphaning "čas".
- **Two screens looked unfinished rather than broken.** Měsíc showed its grid and then nothing
  until a cell was tapped, where the mockup has a day listed under it — fixed, `openOn`. Týden's
  bands fill a little over half the screen and the mockup fills the rest with **"Najdi čas tento
  týden"**, the same goal rows and time chips the Inbox draws. That section has never been built.
  It is a feature, not a fix, and it is the next thing Týden wants.

## Najdi čas tento týden, 6 December

Týden's bottom half, built from the mockup — and with it the dashed marks on the bands, which
the mockup's own caption ("čárkovaně v pásech") points at and which had never been drawn either.
The two are one feature: a section that names a time and bands that do not show it would have
been a caption about nothing. Plan: `superpowers/plans/2026-12-06-find-time-this-week.md`.

- **Nothing new decides when a goal should go.** `slots` already answers that, and the Inbox's
  chip, Den's and Agenda's ghosts and the five widgets all read it. `offersFor` wraps it rather
  than repeating it, and the shell now derives its ghosts from those offers instead of running
  the suggester a second time — computed twice they could drift, which is the one thing that
  machinery exists to stop.
- **Two chips, where the week has two days to give.** The mockup draws a filled one and a soft
  one, which is how it says the pair are not equals without writing "nebo" on the screen. The
  second is the same question asked again with the chosen day struck off, so "or else" always
  means another day: two chips an hour apart would offer him two halves of one evening and call
  it a choice. Each one is held as busy and joins the next goal's `taken`, so of the two times
  per goal no two are ever the same minute — he can accept any of them, in any order.
- **The section sits outside the pager.** It is always about *this* week however far ahead the
  bands are scrolled, and repeating three rows across a hundred and five pages would be a
  hundred and five copies of one answer. The dashed marks are placed by date, so they appear on
  the week that holds them and nowhere else, which is what makes the caption true.
- **The pager keeps the whole screen when there is nothing to suggest.** Without that, the empty
  half below the bands stopped paging the week — the one gesture this screen has. Found by a
  test that already existed and went red the moment the layout changed.
- **Two deviations from the mockup, knowingly.** The row's second line says "1 ze 2 tento týden",
  the Inbox's own wording, rather than the mockup's "2× týdně · 1 ze 2": the Inbox already
  departed from the mockup here in Phase 4 and shipped, and two screens saying one fact two ways
  is worse than either wording. And the chip says "čt 3. 17:00" rather than "dnes 15:40", again
  because that is what the Inbox's chip says — the day of month is there so a monthly goal's
  four Thursdays can be told apart.
- **One ring and one set of words, for both screens.** `GoalRing` and `GoalWords.kt` come out of
  `GoalRow` whole. Nothing about them changed; two copies would eventually be two rings.

## Agenda says how today is going, 6 December

The card the mockup has carried since the start and the app never drew. It was nowhere recorded
as a decision — the Screens table lists it as the first thing Agenda does — so it was simply
missed, and the Dnes widget on the home screen had meanwhile been working the same numbers out
and showing them while the screen it is a window onto said nothing.

- **Three answers, none of them new.** The count is the day's events as the Dnes widget counts
  them, all-day ones included, because a birthday is still something on today. The free minutes
  are `freeMinutesOn` to the minute. The bar is `bandBlocks` — the very placement a week band
  uses, so today drawn here and today drawn on Týden are one picture at two widths. `DaySummary`
  in `ui/agenda` is pure and holds the lot.
- **Under the "Dnes" header, not pinned to the top.** That is where the mockup has it, and the
  list reaches a month back: thirty answers to a question about one day is none.
- **A tick where the clock is, and none outside the window.** Pinned to the left edge at five in
  the morning a tick would say the day has not started, when what is true is that his window has
  not.
- **Tasks are left out on purpose.** The mockup's middle figure is "2 úkoly" and Agenda has no
  task rows yet; a count that is always nought says less than a gap. The place for it is kept in
  `DaySummaryCard`, between the two figures that are there.
- **`widget_today_events_*` is now `events_count_*`.** The card and the widget say "3 události"
  with one set of words, as the Inbox and Týden have done since this morning.

## Open questions

- [x] Home-screen widgets: five new ones (Dnes, Další, Cíle, Agenda, Přidat), approved on 3 December, designed in `superpowers/specs/2026-12-03-widgets-design.md`. **All five are built:** Přidat and the shared pieces in part one, then Další, Dnes and Cíle with the refresh plumbing in part two, both on 3 December, and Agenda on 5 December (`plans/2026-12-05-widgets-part-three.md`). The Manrope question part two waited on is answered: a launcher does render a bundled family, so every word on these cards is a real `TextView` and only the shapes are bitmaps. Agenda's list is **not** `RemoteCollectionItems`, which the spec's Constraints said was already on the classpath and is not — see Carried out of the widgets below.
- [x] App icon: **direction 4 "Vybraný den"**, chosen by Olda on 3 December and built the same day. See `proposals/2026-12-03-app-icon.md` for the three that were not chosen and for the one way the built icon differs from the proposal (the monochrome layer).
- [x] Sound profile: the haptic half and the drag click are built (`proposals/2026-12-03-sound-profile.md`, and Motion -> Feel above). The other six sounds and the two reminder vibrations wait on Olda, because both reminder entries need new notification channels and a new channel loses his per-channel settings.

- [ ] Which calendar planned Inbox items go into: a new "Plán" calendar in Google, or an existing one.
- [ ] Whether the task app gets a button back into Do-day. The door is one-way for now; the other side is its own repository and its own change.
- [ ] How long Nunito stays beside Manrope in Nastavení → Vzhled → Písmo. When Olda is done living with the pair, the row and everything behind it goes. See Look above.
- [x] Working hours for free time: decided in Phase 2, 26 November — one window every day, the same at weekends, counted forward from the clock. A per-calendar *Rutina* tick says what does not count. Since 28 November the window itself is a Settings row, defaulting to the 06:00–22:00 Phase 2 chose.
- [x] Dark theme colours: confirmed on the phone in Phase 0, 24 November, unchanged from the proposal. They are in the Look table above.

## The editor dressed like the rest of the app, 6 December

Olda: "zvládneme předělat obrazovku pro novou událost trochu profesionálněji? … ocenil bych
jednodušší orientaci v menu, vizuálně diferencovat mezi poli, jak to dělá např. Google kalendář
s místem události." Design: `docs/superpowers/specs/2026-12-06-editor-look-design.md`.

**The editor was the only screen with no mockup.** The six in `mockups/screens.png` were drawn
and approved; this one was assembled from whatever Material offers by default, and it was the one
place in the app where that showed — four outlined boxes with grey borders, a stock grey switch,
two different conventions for a label, eleven fields in a flat column with nothing saying what
belonged to what, and Uložit under the fold on every opening.

Five layouts were drawn for him. He chose the third and moved one thing:

- **Icons in soft circles** (chosen) — the gutter idea in the shape the app already uses, over
  rows with the label left and the value right, which is what Settings does. The two sheets now
  read as one piece of work.
- Icons in a bare gutter, Google's own answer; three cards Kdy · Kam · Podrobnosti, the strongest
  grouping and the tallest sheet; only the essentials with the rest under "Více"; the fields as
  tappable chips. The fourth's pinned save button was taken into the third.

**Kalendář is second, under the name.** His change, and the right one: it is the only field the
quick-add line never fills — it starts empty every time by his own decision, and without it the
line is captured to the Inbox rather than written to a calendar. It used to be ninth of eleven.
Its circle wears the chosen calendar's own capsule colour, which is the only thing on the sheet
that says which calendar by anything but its name; a calendar the phone no longer has gets the
accent.

**Od and Do share one gutter.** Two clocks stacked is a column of the same mark.

**Uložit is pinned below the scrolling fields**, and so is the failure message — a failure you
have to go looking for is a failure not said. Sixteen tests scrolled to that button and now do
not, which is the feature stated as a diff.

**The header says Upravit when that is what you are doing.** It said "Nová událost" on both paths
until now, including on the way in from the detail screen's Upravit button. A × closes the sheet;
the scrim and the back gesture always did, and neither is visible.

**Review Focus 2 caught a real one**: a calendar someone else named — "Pracovní kalendář s velmi
dlouhým názvem 2026" — took the whole row and left the label with nothing, so the row said a name
and not what it was the name of. `Picked`'s value is now weighted and ellipsised after two lines,
which fixes the Settings sheet's own version of the same bug. Weighted and *filled*: the first fix
let the value shrink to its own words, which stopped a short value — "Nevybráno", "Neopakuje se" —
from reaching the row's right edge, and a column of values that do not line up is the opposite of
the orientation he asked for.

**The review caught two more.** The borderless rows were one line of text tall, about 20 dp, where
Material's box they replaced was 56 — they now carry a 48 dp decoration box, and the placeholder
rides inside it so the words and the tap target are one rectangle. And the placeholder was the
only label those fields had, so a filled Místo told a screen reader "Brno" and not what Brno
answered; the hint is now the field's name whether it is empty or full.

**Od and Do stack at a big font.** A label, a day and a time cannot share 360 dp at twice the text
size: the label is the weighted child, so at 2.0 it measured 0 dp wide and the row showed two times
with nothing saying what they were. Past 1.3× the row puts the label on its own line and the two
pickers under it, indented to the gutter. Measured, not guessed — at 1.3 the three pieces still fit
with room to spare, so the break happens before the squeeze.

What is deliberately **not** on the sheet: a "Více" expander. Every field he uses weekly is still
one tap away, which was the anti-goal the five layouts were judged against.
