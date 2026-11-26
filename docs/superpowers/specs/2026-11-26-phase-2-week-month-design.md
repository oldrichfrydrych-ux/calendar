# Phase 2 — Week + Month

Design, 26 November 2026. Written after brainstorming with Olda and checked by a builder who had
not seen the conversation. The screen mockups in `docs/mockups/screens.png` are the settled
design and win over anything here that contradicts them, **except where this document says Olda
has overruled them** — there is one such place, the day window.

## Intent

Kalendář gains its other two levels. Olda said what he wants from them in one line: **to see free
days ahead.** Agenda already answers "what is coming"; Week and Month answer "when am I not
busy", at two scales — a free evening this week, and a free day this month.

Everything in this phase is measured against that. A screen that shows his events beautifully
and leaves him counting gaps by eye has failed.

## Goals

1. **Měsíc** — the month grid from the mockup: weekdays Po–Ne, dots under each day, today in a
   violet circle, the selected day's events listed below, a count of free days in the header
   ("2026 · 6 volných dnů"), and holidays as a red date.
2. **Týden** — seven bands, one per day, events drawn as coloured blocks along a time axis, a
   count of free hours in the header ("23.–29. listopadu · 22 h volna"), and paging between
   weeks.
3. **The Den / Týden / Měsíc switch** at the top of Kalendář, with arrows to page. Kalendář
   remembers which of the three was last shown.
4. **Zoom between the levels.** A Month cell grows into that day; a Week band opens into the
   day's grid; going back shrinks into the same place.
5. **Den gains its mockup header** — "Úterý 24.", the subtitle "listopad · 4 h volno", and the
   Dnes pill — now that the free-hours arithmetic exists.
6. **A "routine" tick per calendar** in the Settings sheet, which is what the free-day rule
   reads.
7. **Czech holidays are drawn.** Phase 1 hid Google's four holiday calendars and put nothing in
   their place; this phase closes that.
8. **An icon per event, from its own words**, in Agenda, Den and Měsíc's day-list.
9. **Doubled birthdays collapse to one.**

## Non-goals

Phase 4 owns the Inbox and goals, so none of this is here even though the Týden mockup shows it:
the dashed slots inside the bands, "Najdi čas tento týden", the suggested-slot buttons, progress
rings. Tasks with checkboxes are Phase 6. Editing anything is Phase 3. Plán is Phase 5.

## Anti-goals

- **A day shown as free when it is not.** Worse than no count at all: he would stop trusting it
  and go back to Google Calendar, which is the whole measure of this app.
- **A Month that reads busy everywhere.** His routine puts something on all thirty days; a grid
  of a dot per event would show thirty full cells and hide the thing he opens it for.
- **Losing the mornings.** Forty of his 106 timed events in a month start in the six o'clock
  hour.

## Constraints

- Built on Phase 1: `EventSource`, `CalendarRepository`, `CalendarStore`, `CalendarChoices`,
  `DayFormats`, the shared-element helpers in `ui/motion/SharedEvent.kt`.
- `CLAUDE.md` holds: Kotlin + Compose + Material 3, Czech strings only in `strings.xml`, core
  logic free of `android.*` and `Context`, all motion on the three springs in `ui/motion/Motion.kt`,
  smoothness judged in a release build, works with "Remove animations" on, no new library without
  asking. `material-icons-extended` is already a dependency, so the icons need nothing new.
- `HolidayRepository` already exists and fetches from Nager.Date with a disk cache. It is read
  today only by the month widget.
- Phase 1's back behaviour is pinned by `BackBehaviourTest`: back from any tab returns to Agenda,
  and the back stack never grows past two entries. Phase 2 must not break either.

## Approaches

### What a "free day" means

Three readings were on the table, because his calendar has exactly **one** empty day in the next
thirty:

1. **No events at all.** Honest and useless: one cell a month.
2. **Nothing outside the routine.** Needs a rule for what counts as routine.
3. **Shade each cell by unbooked hours.** No classification needed; free days are the pale ones.

Olda first picked 3, then produced the settled mockups, which show dots and a free-day count
rather than shading — so 2 is what gets built, with his definition: *a day with nothing on it
beyond the routine*.

**Chosen rule:** an event is routine when it **repeats** *or* sits on a calendar Olda has ticked
as routine. A day is free when every timed event on it is routine. Verified against his real
month: **16 free days of 30**, where "no events at all" gives 1. Both halves are needed — Gym and
"10 minut pro sebe" repeat weekly, while "Ráno · Matematika" never repeats (each day is a
different topic) and is caught only by the calendar.

Sixteen of thirty may prove too generous; his Sundays count as free although Lepší život, NW
Plan, Týdenní audit and two hours of Matematika fill the middle of them. Olda accepted that
knowingly, and the Settings tick is what lets him tighten it without a code change.

### Week's layout

Three were drawn to scale from his real week of 30 November:

- **A — bands, events drawn.** One row per day, time left to right, events as coloured blocks.
- **B — bands, free time drawn.** The inverse: events as thin grey marks, the gaps as labelled
  coloured blocks.
- **C — seven columns**, the familiar Google Calendar shape.

Olda chose **A**, which is also what the Týden mockup shows. B answers "where is the free
evening" more directly but hides what is in the way; C puts sixteen hours down a phone screen and
makes every block tiny.

### Where the icon comes from

A **hand-written Czech keyword table**, matched against the event's title. Deterministic, works
offline, no new library, and correctable by editing one file. A model on the device or a service
are out on all three counts.

## The decisions

### Olda's

**The day window is 06:00–22:00, overruling the mockup's axis.** The Týden mockup is labelled 8,
11, 14, 17, 20 and `docs/design.md` says "Seven bands, 8:00–20:00". Olda's own calendar says
otherwise: earliest start 06:00, latest end 23:00, a peak of forty events in the six o'clock
hour and a second peak at 16:00. At 8–20 his mornings would not appear on the Week screen at all.
**The Týden axis is redrawn to 6–22**, and free hours are measured against sixteen hours a day.
This also settles the old open question about weekend hours — his Sundays are busy and count as
busy, with no weekend rule.

**Which calendars are routine is a tick in the Settings sheet**, per calendar, beside the colour.
Not a name match in code. It is where every other calendar decision already lives, and it is how
he tightens the free-day rule himself when sixteen of thirty proves too many.

**Both counts look forward from now.** This week's free hours do not include Monday morning when
read on Thursday; this month's free days do not include days that have gone. A day shown as free
when it is already spent is the anti-goal in miniature. The consequence, stated so it is not
mistaken for a bug: the same week reads a larger number on Monday than on Thursday.

### Claude's

**A dot is drawn only for an event outside the routine.** This is what makes the Month grid work
at all: a free day is a cell with *no* dots, so his month shows sixteen bare cells rather than
thirty full ones, and the header's count and the grid agree. Routine events are not drawn in the
grid; they are on Den and Týden, which is where he looks for them.

**Icons appear in Agenda, Den and Měsíc's day-list — not inside Week blocks or Month cells.** The
mockups put them exactly there. A glyph does not fit a twenty-dp Week block, and in a Month cell
it would crowd out the dots, which are that screen's whole signal.

**An event that matches no keyword gets no icon**, not a generic one. A screen of identical
placeholder glyphs is noise.

**All-day events never consume hours**, and in a Week band one is a small mark at the left end,
never a full-width block, which would be exactly the blackout this guards against. In a Month
cell it is a mark, not a dot.

**Holidays are the date in red** in the Month grid, as the mockup has it — 17 November is red
there. In Agenda and Day the holiday's name sits in the day header.

**Doubled birthdays collapse to one** — same title, same day, both all-day, different calendars.
Google Contacts writes each birthday onto both of his Gmail accounts.

**No minimum usable gap.** A twenty-minute hole counts as twenty minutes, matching
`docs/design.md` → Data: "Free time = working hours from Settings minus events and tasks that
have a length". Phase 4's suggestions will need a threshold; inventing one here would change a
rule two phases are built on.

**No per-band free-hours figure.** The mockup has none at either end of a band, and the bands
show their gaps plainly. The header's weekly total is what carries the count.

**Zoom stays inside the Kalendář tab.** Den, Týden and Měsíc are three states of one navigation
destination, as `Destination.CALENDAR` already is. A zoom sets the level, so back inside the tab
unwinds Den → Měsíc, and back at the top level still leaves for Agenda. Phase 1's two back
invariants survive untouched. A zoom is a level change, so returning to the tab tomorrow lands on
the level he zoomed into.

## What is left to the builder

- How many dots a Month cell shows before it stops, and whether a dot is per event or per
  calendar — now over non-routine events only.
- Band height, and how overlapping events stack inside one Week band. His Tuesday has Háňa
  koncert 16:15–18:00 against Účetnictví 16:30–18:30.
- Whether Week pages with a `HorizontalPager` like Day, or scrolls continuously.
- How a month of events is fetched and cached. `CalendarStore.cached` keys on an exact window, so
  Agenda's 210-day fetch, each Day page's 3-day fetch and a Month's 6-week fetch share nothing. A
  day-keyed index would serve all three; the end-of-Phase-1 review raised the same point.
- The keyword list itself, and how a title is normalised before matching (case, diacritics, the
  `Ráno · ` prefix his routine events carry).
- Where the free-day and free-hour arithmetic lives. It is pure logic over a list of events and a
  clock, and belongs in the `android.*`-free core beside `DayLayout`.
- Whether the switch is a Material segmented button or hand-built, given the Look is "Soft".
- How the routine tick is stored. `serializeChoices` currently writes `id:COLOUR;id:COLOUR`;
  whatever replaces it must still read strings written by Phase 1, since those are on Olda's
  phone now.

## Done when

The Month grid shows his real free days at a glance, a free evening is findable in two taps, and
Month → Day → Month feels like one surface rather than three screens. Judged on his phone, in a
release build.
