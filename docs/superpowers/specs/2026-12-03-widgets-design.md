# Home-screen widgets — design

**Date:** 3 December 2026
**Status:** **approved by Olda on 3 December 2026; four of the five built the same day, the fifth on 5 December.** `plans/2026-12-03-widgets-foundations.md` built the gate, the shared pieces, the app's new entry points and Přidat; `plans/2026-12-03-widgets-part-two.md` built Další, Dnes, Cíle and the refresh plumbing. Agenda turned out not to belong with them — a scrolling list shares none of their painting — so it was a third plan, `plans/2026-12-05-widgets-part-three.md`, built on 5 December. One of this document's own Constraints was wrong and that plan says so: `RemoteViewsCompat` is not on the classpath, so the list is fed by the platform's `RemoteViewsService` instead. See Task order below.
**Mockups:** https://claude.ai/artifact/2uYHbvgNviwxeAUpsC9Yat — the canvas "Do-day – widgety".
Widgets 1, 2, 4, 6 and 7 are in scope. Widgets 3 (Týden) and 5 (the Měsíc variants) are not.
**Touches:** five new widgets in `widget/`, their layouts and drawables, one shared loader, the
refresh plumbing, two new ways into `MainActivity` (open the editor, open a tab), and one pure
function lifted out of `DoDayApp` so the widgets and the app share their suggestions.

---

## Intent

Olda wants to see his day from the home screen without opening Do-day, and to start the two
things he does most (adding an event, seeing what is next) in one tap. Today there is one widget,
the month grid. This adds a series of five that look like the app's siblings on the home screen:
the same Soft palette, Manrope, 22 dp cards, pastel capsules with icons in white circles, and the
violet accent.

## Goals

1. **Dnes (4×2):** today at a glance: the date, how many events, the free hours left, a day bar
   across his free window, and the next two events as capsules.
2. **Další (2×2, also 2×1 and 4×1):** the one next event, with how soon it starts.
3. **Cíle (2×2):** every-week and every-month goals with progress rings ("1 ze 2 týdně").
4. **Agenda (4×4):** a scrollable list of today and the days after it, with goal suggestions in
   the gaps, as on the Agenda screen.
5. **Přidat (4×1):** one tap into the editor sheet with the quick-add line focused.
6. Every widget follows Olda's own light-or-dark setting, as the month widget does, and reads the
   same numbers the app shows: the same free hours, the same goal counts, the same suggestions.

## Non-goals

- **Týden and the Měsíc variants (mockups 3 and 5).** The existing month widget stays exactly as
  it is: no new sizes, no coloured dots.
- **Tasks.** Task rows and "N úkolů" wait for Phase 6, when the task app shares its data. Until
  then the widgets show events and goal suggestions only. The mockups' task row and "1 úkol" are
  previews of Phase 6.
- **Changing anything from the home screen.** No widget writes to the calendar or the Inbox. The
  + on a suggestion opens the app (see Behaviour). A write from the home screen has no undo, and
  every write in the app has one.
- **New libraries or permissions.** See Constraints.

## Anti-goals — failure even if it ships

- A widget showing different free hours, goal counts or suggestions from the app at the same
  moment.
- A control that does nothing when tapped.
- A widget that stays stale for hours after an event is added in Google Calendar on the laptop.
- A widget that wakes the phone often enough to show up in battery statistics.
- A widget that is dark while the app is light, or the other way round.
- The month widget looking or behaving differently after this work.

## Constraints

- `CLAUDE.md` holds: Kotlin, one `app` module, identifiers in English, user-facing text only in
  Czech in `res/values/strings.xml`, no dynamic colour, no `android.*` or `Context` in domain
  logic, and Android-only work in its own files behind small interfaces.
- **No new library.** Collections in widgets use `androidx.core.widget.RemoteViewsCompat` and
  `RemoteCollectionItems`, which are already on the classpath through `androidx.core`. Glance is
  out (see Approaches).
- **No new permission.** Calendar access is already granted. Refreshing uses `JobScheduler`
  content triggers and inexact `AlarmManager` alarms, which need none. A `JobService` declares
  `android.permission.BIND_JOB_SERVICE`, but that only protects the service and is nothing the
  user grants. Exact alarms are not used here even though the app holds `USE_EXACT_ALARM`.
- **Minimum SDK 29.** Everything must work on Android 10. Newer APIs, such as the size-mapped
  `RemoteViews` on API 31, may be used only with a working fallback.
- **Light or dark comes from Olda's setting, not the phone's.** So colours cannot come from
  `values-night` resources. They are set in code from `WidgetPalette`, resolved by the same
  `darkTheme(...)` the app and the month widget use.
- **Motion:** none. Widgets do not animate. The `CLAUDE.md` motion rules do not apply here.

---

## Approaches

**A — Draw every widget to a bitmap**, as `MonthWidgetProvider` does. Pixel-exact, with Manrope
and the cookie everywhere and no new code paths. Rejected: a bitmap cannot scroll, so Agenda
cannot be a list. Taps work only on the whole widget or on fixed hot zones. TalkBack reads
nothing, and the phone's font size has no effect.

**B — Real widget layouts, with small bitmaps for the decoration (chosen by Olda on 3 December).**
Text, buttons and lists are ordinary `RemoteViews` views: `TextView`, `ImageView`, a `ListView`
fed by `RemoteCollectionItems`. Only the shapes a layout cannot express are drawn to small
bitmaps: the date cookie, the day bar and the goal rings. No new library, real tap targets, a
scrolling Agenda, and TalkBack and font scaling work. One risk: whether the launcher renders
Manrope in a widget's `TextView` (see Task order, the gate).

**C — Glance.** The most comfortable code, but a new library, and Glance cannot use a bundled
font at all. Manrope would never reach the home screen, which breaks the sibling look.
Rejected.

**The gate is answered: yes, 3 December 2026.** A throwaway widget put the word "Čtvrtek" on
Olda's home screen four times — Manrope at 500, 600 and 700, and the platform's own sans in a
contrasting colour under them — and he confirmed the Manrope lines differ from the system one.
So approach B stands as written: the five widgets carry their text in ordinary `TextView`s with
`android:fontFamily="@font/manrope_family"` and `android:textFontWeight`, and nothing has to be
drawn into a bitmap for the sake of the typeface. Neither fallback is needed.

It took two attempts. The first gate wrote "500 · Čtvrtek 3. prosince" on four lines at 15 sp and
the launcher clipped everything after the label, leaving Olda with nothing to judge. A test that
inflated the same `RemoteViews` in the app's own process showed the layout was sound — all four
lines whole, the three weights measuring three different widths — which placed the fault in the
launcher's sizing rather than in the font. The second gate used one short word at 26 sp.
**For part two:** a widget's text is clipped by the launcher's own cell, not by what the layout
measures in-process, so no widget may depend on a long string fitting.

---

## The widgets

The mockups rule layout and proportions. Colours, type and radii come from `docs/design.md` →
Look. Sizes below are launcher cells, with the dp the mockups were drawn at (one cell ≈ 80 dp
tall, a 4-cell widget ≈ 372 dp wide on Olda's phone).

### 1 · Dnes — 4×2 (372 × 176 dp), resizable in width only

- **Top row:** the date number in the accent cookie (drawn, 46 dp), the weekday ("Čtvrtek",
  17/700), and under it "prosinec · 3 události" (13/500, `quietInk`; the count through
  `CzechCount`). On the right, a pill "8 h volna" (`accentSoft` fill, `accentText` text). Free
  hours come from `freeMinutesOn(today, …, now, window)`, rounded the way Agenda's summary rounds
  them.
- **Day bar** (drawn): a 10 dp track across **Olda's free window** from Settings, not a fixed
  6–22. It shows each timed event as a segment in its calendar's strong colour, the part of the
  day already gone in a darker track, and a `nowLine` tick. Under it are hour labels at the
  window's start, its end, and two even points between (11/600), and the current time in
  `nowLine`.
- **Two capsules:** the next two timed events that have not ended, side by side. Each has its
  calendar's capsule fill and text colour, a white circle (`card`) with the event's icon from
  `iconFor(title)` (a plain dot when there is none), the title (13/700, one line, ellipsis), and
  the time ("10:00 · za 25 min" when it starts within the hour, otherwise "13:30 – 14:15").
- **Fewer than two left today:** the empty half shows the first event of tomorrow, prefixed
  "zítra". With nothing tomorrow either, it shows "Zbytek dne je volný".
- **All-day events** count in the subtitle but appear in neither the bar nor the capsules.
- **Taps:** a capsule opens that event's detail. Anywhere else opens Agenda.

### 2 · Další — 2×2 (178 × 176), 2×1 (178 × 80), 4×1 (372 × 80)

One widget whose layout follows its size. The next timed event that has not ended:

- **2×2:** the start time large (28/800, tabular), "za 25 min" in `accentText` beside it, a
  capsule with the icon, the title (up to two lines) and "do 11:30 · Zasedačka 3", and at the
  bottom "Potom 13:30 · Porada útvaru" for the event after it.
- **2×1:** the whole widget in the capsule colour: icon circle, title (up to two lines),
  "10:00 · za 25 min".
- **4×1:** the whole widget in the capsule colour: icon circle, title, "10:00 – 11:30 ·
  Zasedačka 3", and a `card` pill "za 25 min" on the right.
- **"za …":** shown only when the event starts within 60 minutes ("za 25 min", "za 1 min"),
  "teď" once it has started, and the plain time otherwise. Czech plurals through `CzechCount`.
- **Nothing ahead in the next 7 days:** "Nic naplánováno" in `quietInk` on the card.
- **Tap:** opens the event's detail. With nothing ahead, opens Agenda.

### 4 · Cíle — 2×2 (178 × 176), resizable to 2×3 and 4×2

- A header "Pravidelně" (15/700) and "týden 49" (12, `quietInk`) on the right. When every goal
  shown is a monthly one, it reads "prosinec" instead.
- One row per goal, most behind first (the order `slots(...)` uses): a ring (drawn, 30 dp), the
  title (13/700), and "1 ze 2 týdně" or "0 z 1 měsíčně" (12/600), worded by the Inbox's own
  `inbox_goal_count_*` strings — which read "1 ze 2 tento týden" and "0 z 1 tento měsíc", so
  that is what shipped: the two examples above were written before this line and the rule wins.
  Progress comes from
  `counted(goal, instances, periodOf(goal, today))`, the same as the Inbox.
- **Ring colour:** `accent` on a `lines` track, as `GoalRow` draws it in the Inbox. The mockup's
  rings in calendar colours were illustrative. A goal has no calendar of its own, and the widget
  does not disagree with the Inbox. *(Claude's call, 3 December.)*
- As many rows as fit: three at 2×2, more when taller or wider.
- **No goals:** "Žádné pravidelné cíle".
- **Tap:** opens the Inbox tab.

### 6 · Agenda — 4×4 (372 × 368), resizable from 4×3 up

- **Header:** "Dnes" (20/700) over "čtvrtek 3. prosince · 8 h volna" (12/600), and an accent +
  circle (40 dp) on the right.
- **A scrolling list** (`ListView` + `RemoteCollectionItems`) covering today from now on and the
  next six days:
  - **Event row:** time (13/700, tabular), title (14/700) over "do 11:30 · place" (12/500), and
    a dot in the calendar's strong colour. All-day events sit at the top of their day with
    "celý den" in place of the time.
  - **Suggestion row:** dashed `accent` border on `accentSoft`. On top, "Volno 18:00–19:30 · cíl"
    (11/700, `accentText`); below, "Běh · 45 min" (13/700); and an accent + circle. These are the
    goal suggestions the Agenda screen shows as ghosts, placed in time order on their day.
  - **Day header** for every day after today: "Zítra" / "Sobota" (13/700) with "pátek 4.
    prosince" on the right, over a `lines` hairline.
  - **Empty:** "Do neděle nic" style text in `quietInk`.
- **Taps:** an event row opens its detail. The suggestion's + opens Agenda, where that suggestion
  can be accepted with the undo the app gives. The header's + opens the editor. The header itself
  opens Agenda.
- The mockup's suggestion shows an Inbox someday item; the real one is a goal suggestion, as in
  the app. The mockup's task row waits for Phase 6.

### 7 · Přidat — 4×1 (372 × 80)

- A pill on `accentSoft` with a pencil icon and the placeholder "zítra v 15 porada #práce"
  (15/600, `quietInk`), and an accent + circle (56 dp) beside it.
- **Tap, either part:** opens Do-day with the editor sheet up and the keyboard on the quick-add
  line.

### Every widget

- **A card**, `card` colour, 22 dp corners, flat with no shadow, like the month widget.
- **Without calendar access:** the card says "Povol Do-day přístup ke kalendáři", and a tap opens
  the app, where the permission screen already lives.
- **Picker names** (strings): "Dnes", "Další událost", "Pravidelné cíle", "Agenda", "Přidat
  událost". Each gets a one-line Czech description and a preview: `previewLayout` on API 31+,
  and a preview image for older launchers.
- **TalkBack:** every drawn bitmap has a content description ("Čtvrtek 3. prosince",
  "Běh: 1 ze 2"). Icon-only buttons are labelled ("Nová událost", "Naplánovat Běh").

---

## Behaviour and plumbing

### One source for the numbers

- **Suggestions.** `DoDayApp` builds `goalSlots` and `ghosts` inside a composable. Lift that
  into one pure function in `ui/inbox/` (no `android.*`), for example `ghostsFor(goals,
  instances, choices, now, window): List<Ghost>`, and call it from both the shell and the
  widgets. Then the app and the home screen can never offer two different Tuesdays. The app's
  in-memory "dismissed" set stays the app's. The widget does not know about dismissals, because
  they are not stored anywhere.
- **Pure content builders**, one per widget, with no `android.*` and unit-tested. They turn
  events, goals, settings and `now` into plain data: the summary line, the bar's segments as
  fractions of the window, the capsules, the "za …" label, the Agenda rows. The `RemoteViews`
  code only paints that data.
- **One loader** for the five widgets: settings, calendar choices, events for the span needed,
  and goals from `InboxSource` (the local stand-in today, the task app after Phase 6). It
  resolves calendars and colours exactly as `MonthWidgetProvider.load` does
  (`calendarsWithChoices`, `colorFor`). The month widget keeps its own code; refactoring it is
  out of scope.

### Painting

- **Colours** are set in code: `setTextColor`, and for cards, capsules and circles an
  `ImageView` with a shape drawable tinted through `setColorFilter` (remotable on API 29). One
  layout per widget size, not one per theme.
- **`WidgetPalette`** grows the roles the new widgets use (`accentSoft`, `accentText`, `lines`,
  `nowLine`, and the seven calendar colours' strong, capsule and on-capsule values).
  `WidgetPaletteTest` is extended to hold every new role to the app's value.
- **Icons:** `EventIcon.vector` is Compose and cannot reach a widget. Add vector drawables for
  the same thirteen Material Rounded icons and one mapping `EventIcon → @DrawableRes` in
  `widget/`. A test must fail when an `EventIcon` has no drawable.
- **Drawn parts** (cookie, day bar, rings) reuse the month widget's `cookie()` path. Make it
  `internal` and shared rather than copied. Each is drawn at the view's real pixel size.

### Getting into the app

- **Open an event:** reuse the reminder's extras (`EXTRA_EVENT_ID`, `EXTRA_BEGIN`,
  `EXTRA_ALL_DAY`), so `reminderEvent()` and the shell's existing path open the detail. Nothing
  new in the shell for this.
- **Open the editor:** a new extra on the `MainActivity` intent that the shell turns into
  `editorOpen = true` with the quick-add line focused, through both `onCreate` and
  `onNewIntent`, as `openEvent` does.
- **Open a tab:** a new extra naming a `Destination` (Agenda, Inbox).
- Each widget's `PendingIntent`s get distinct request codes, so one does not overwrite another.

### Staying current

- **When the calendar changes**, from the app, from Google sync or from anywhere: a
  `JobScheduler` job with a content trigger on `CalendarContract.CONTENT_URI` (descendants
  included) refreshes the five widgets and re-arms itself. It is scheduled when the first of
  them is placed and cancelled when the last is removed.
- **When time moves:** an inexact `AlarmManager` alarm (`setWindow`, no permission) at the next
  moment any widget's text changes. That is the next event's start or end, and the free-hours
  figure, which changes every minute but is rounded, so every 15 minutes is enough. In the
  60 minutes before an event, every 5 minutes for "za … min". Also on `DATE_CHANGED`,
  `TIME_SET` and `TIMEZONE_CHANGED`, as the month widget does.
- **When Settings change:** extend `widgetNeedsRefresh` with what the new widgets read, the free
  window above all. Poke the new widgets as well as the month one.
- **When goals change** in the app (added, edited, deleted): poke Cíle and Agenda.
- **Floor:** `updatePeriodMillis` of 30 minutes, the system minimum, in case everything above is
  dropped.

---

## Task order

**Where it stands, 3 December.** 1–8 and 10–11 are done: 1–5 in
`plans/2026-12-03-widgets-foundations.md`, then 6–8 and 10–11 in
`plans/2026-12-03-widgets-part-two.md`. The gate answered yes — a launcher does render a bundled
Manrope — so no text is drawn into a bitmap and the throwaway widget is gone. **9, Agenda, was part three**, built on 5 December in `plans/2026-12-05-widgets-part-three.md`:
a scrolling list, a `PendingIntent` template per row and the suggestion rows from `ghostsFor`, and
none of that was like the four cards above it. Not `RemoteCollectionItems`, as Constraints above
assumed — it is in `androidx.core:core-remoteviews`, which this build has no dependency on, so
the list is fed by the platform's own `RemoteViewsService`, which needs none.

1. **Gate — Manrope in a widget.** One throwaway widget with three `TextView`s using
   `android:fontFamily="@font/manrope_family"` at 500, 600 and 700, installed on Olda's phone. He
   says whether the launcher shows Manrope. **If it does not, stop and ask him:** system sans for
   widget text, or text drawn into the bitmap where it matters (dates and titles). Remove the
   throwaway widget either way.
2. Lift `ghostsFor` out of `DoDayApp`, test first, with the shell's behaviour unchanged.
3. The shared loader, the pure content builders and their tests, and the `WidgetPalette`
   extension.
4. The app's new entry points (open the editor, open a tab), with device tests.
5. Přidat: the simplest widget, which proves the painting and entry-point plumbing.
6. Další, in all three sizes.
7. Dnes.
8. Cíle.
9. Agenda.
10. Refresh plumbing: the content-trigger job, alarms, the Settings and goal pokes.
11. `docs/design.md`: the widgets in Starting point, a roadmap row, and Open questions if any
    remain.

Each task ends, per `CLAUDE.md`, with a plain-language note to Olda on what to check on the
phone: which widget to place, what it should say at this moment, and what a tap should open.

## Testing

- **Unit tests** (no phone): `ghostsFor`, every content builder (counts, free hours, bar
  fractions against a non-default window, "za …" boundaries at 0, 1, 59 and 60 minutes, Czech
  plurals, the empty cases, all-day handling, the day after the last event), the icon mapping,
  and `widgetNeedsRefresh`.
- **Device tests:** each provider's `RemoteViews` applied to a real `FrameLayout`
  (`views.apply(context, parent)`), checking the expected texts and descriptions, in light and
  dark, and without calendar access. Also: the new `MainActivity` extras open the editor and the
  right tab, and an event intent from a widget opens its detail.
- **By hand on the phone:** placing, resizing Další through its three sizes, adding an event in
  Google Calendar on the laptop and watching Dnes, Další and Agenda catch up, and switching dark
  mode in Nastavení.

## Left to the builder

- File and class names, layout XML structure, and how the Další and Agenda sizes are chosen,
  as long as it works on API 29 and resizing changes the layout.
- Exact rounding of free hours (match Agenda's summary), and exact text for empty states within
  the meaning above.
- How much of the provider plumbing is shared between the five widgets.
