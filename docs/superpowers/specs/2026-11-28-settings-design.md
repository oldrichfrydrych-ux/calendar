# Settings — design

28 November 2026. A small change by the measure of screens, a real one by the measure of what it
touches: one of these settings decides what "free" means everywhere in the app.

## Intent

Olda, on the phone, after Phase 3: *"V nastavení není prakticky nic kromě kalendářů — potřebuju
větší detail"*, and then, asked what kind: **more things you can change**.

Today the sheet has two sections — his calendars, and one switch for reminders. Everything else
Do-day decides for him, and in two places the decision is a number I chose: the day runs
06:00–22:00, and a new event gets no reminder. Those are good defaults and bad rules, because
they are the two most personal things in the app.

## Goals

1. **The free-time window is his.** Start and end, one pair for every day, read by the free-hours
   figures in Den and Týden, the free-day count in Měsíc, and the Týden bands and their axis.
2. **A default reminder for new events**, with "none" still the default.
3. **Which countries' holidays are drawn.** Already stored and already read; never settable.
4. **Dark mode: system, light or dark.** Stored since Phase 0 and ignored ever since — the theme
   follows the phone and nothing else.
5. **The dead options go.** Four stored settings describe behaviour the app decides elsewhere;
   they are deleted rather than given a screen.

## Non-goals

- **Week start.** Monday is pinned in `DayFormats` on purpose: Olda's phone is en-CZ, and
  following the region would start his week on Sunday. A setting here would be a way to break it.
- **Default view.** Kalendář remembers whichever of Den/Týden/Měsíc he used last, which is what
  `docs/design.md` asks for. A "default view" would fight that every time he opened the tab.
- **A show-holidays switch.** Phase 2 draws them always; the useful control is *which countries*,
  which this adds.
- **Week numbers, dynamic colour, AMOLED black.** Inherited fields. Týden names its own week;
  dynamic colour is against the Look section; AMOLED is a look the design never had.
- **A different window per day of the week.** Phase 2 settled on one window, the same at
  weekends, and nothing since has argued with it.
- **A full country picker.** A short list of neighbours covers his life; the rest is a search
  screen for a thing he will set once.

## Anti-goals

- **Settings that lie.** A screen full of switches that change nothing is worse than a short
  screen: it teaches him the app's own controls are decoration. This is why the four go rather
  than being drawn.
- **A window that half the app believes.** The hours decide free time in four places. If one of
  them keeps the old constant, Měsíc and Týden will disagree about the same week, and the number
  he is asked to trust is the one that is wrong.
- **A reminder default that surprises.** Do-day is not his only calendar app. Whatever he picks
  here applies to events *he creates from now on* and to nothing else.

## Constraints

- `CLAUDE.md`: Kotlin + Compose, Czech user-facing text only in `strings.xml`, English
  identifiers, no `android.*` in core logic, the three springs, no new dependency, small files.
- `docs/design.md` → Look: no dynamic colour. The dark palette was confirmed on the phone in
  Phase 0 and is unchanged.
- `CalendarSettings` already carries `theme`, `defaultReminderMinutes`, `holidayCountries`,
  `eventNotifications` and `calendarChoices`; `DeviceHolidays` already reads `effectiveCountries`.
  So three of the four goals are a screen over storage that exists.
- The window is not stored at all: `DAY_START`, `DAY_END` and `WINDOW_MINUTES` are constants in
  `ui/free/FreeTime.kt`, read there and in `ui/week/WeekBands.kt`, with the axis labels written
  out again in `ui/week/WeekScreen.kt`. Phase 2's design named that constant as the place a
  setting would read from.
- `DoDayTheme(darkTheme = isSystemInDarkTheme())` — the stored `DarkMode` reaches nothing today.

## Approaches

**The window's shape.** Three ways were open:

- **A `FreeWindow(start, end)` passed into the free-time functions**, defaulting to 06:00–22:00
  so every existing call site and test still compiles and means the same thing. **Chosen.** The
  core stays pure and testable at a fixed window, and the screens are the only things that have
  to know where the real one comes from.
- A global mutable constant the settings write into: smaller diff, and the thing Phase 2's whole
  free-time design was kept pure to avoid.
- Reading DataStore inside `FreeTime`: puts `Context` into the one file most carefully kept free
  of it.

**The screen.** The sheet grows rather than becoming a screen of its own. It already scrolls, the
mockups have no Settings screen to contradict, and a sheet keeps the bar and the day behind it —
which is what makes it feel like a panel over the app rather than a place you go.

## The how, as decided

Sections in this order, which is most-used first:

| Section | What it holds |
| --- | --- |
| **Kalendáře** | as today: tick, colour, *Rutina*, the hint |
| **Volný čas** | the window: from (default 06:00) and to (default 22:00), whole hours |
| **Připomenutí** | the existing switch, plus the default reminder for new events — none, at the time, 10 min, 30 min, 1 h, 1 day, with **none** the default |
| **Svátky** | ticks for Česko, Slovensko, Rakousko, Německo, Polsko; none ticked follows the phone's region, as `effectiveCountries` already does |
| **Vzhled** | Systém / Světlý / Tmavý |

**The window.** `data class FreeWindow(val start: LocalTime, val end: LocalTime)` in
`ui/free/`, with `FreeWindow.Default` at 06:00–22:00 and a `minutes` length. Every function in
`FreeTime.kt` and `WeekBands.kt` takes one, defaulted to `Default`. Whole hours only, the end
after the start by at least two hours — a window of twenty minutes makes every screen in the app
nonsense, and this is the one setting that can do that. The Týden axis labels are computed from
the window rather than written out.

**The reminder default** reaches exactly one place: a new draft in `EditorState`. An event being
edited keeps what it has.

**Dark mode** reaches `DoDayTheme` through `MainActivity`, which already reads settings for the
reminder switch. `SYSTEM` keeps `isSystemInDarkTheme()`.

**The four that go** — `weekStart`, `defaultView`, `showHolidays`, `showWeekNumbers`, plus
`dynamicColor` and `amoledBlack` on `ThemeSettings` — are deleted from `CalendarSettings`, along
with the `CalendarView` and `WeekStart` enums, whose English labels are two of the three left in
the carried-out list from Phase 0.

## What is left to the builder

- The Czech wording of every new label, checked by Olda on the phone.
- How the hours are picked: two short lists, a Material time picker, or plus/minus buttons. Two
  taps, no keyboard.
- Whether the sheet's sections get dividers or just their existing labels.
- What the window does to an event that starts before it — the Týden band already clips, and
  nothing else needs an answer.

## Done when

On Olda's phone, in a release build:

- Changing the window to, say, 05:00–23:00 changes the free hours in Den and Týden, the free-day
  count in Měsíc, and where the blocks sit on the Týden bands — all four agreeing.
- A new event he creates picks up whatever default reminder he set, and an edited one keeps its
  own.
- Ticking Slovensko puts Slovak holidays in the day headers and red in Měsíc.
- Tmavý holds the dark theme with the phone in light mode.
- Nothing in the sheet does nothing.
