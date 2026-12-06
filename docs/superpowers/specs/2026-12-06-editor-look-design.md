# The editor sheet, dressed like the rest of the app — 6 December

Short design. Olda: "zvládneme předělat obrazovku pro novou událost trochu profesionálněji?
… ocenil bych jednodušší orientaci v menu, vizuálně diferencovat mezi poli, jak to dělá např.
Google kalendář s místem události." He then chose approach 3 of five drawn for him, and added:
the calendar must sit higher.

## Why

The editor is the only screen in Do-day with no mockup. Every other one Olda approved as a
drawing; this one was built from whatever Material offers by default, and it is the only place
in the app where that shows: four outlined boxes with grey borders, a stock grey switch, two
different conventions for a label (inside the box, and beside it), twelve things in one flat
column with 10 dp between them and nothing saying what belongs to what, and a save button below
the fold.

## Goals

- Tell the fields apart at a glance, by an icon at the start of each row.
- One convention for a label, not two.
- The calendar — the field that decides whether this is an event at all — near the top.
- Save without scrolling.

## Non-goals

- The date and time dialogs. They work and they are already in Do-day's colours.
- What any field does, what the quick-add line parses, or where a line with no calendar goes.
- The Settings sheet. It shares `Picked`, so it gains the option of an icon and uses none.
- Hiding fields behind a "Více" expander. That was approach 4 and Olda did not pick it.

## Anti-goal

Prettier at the cost of more taps. If the new sheet needs one more tap than the old one for any
field he uses weekly, it has failed, however it looks.

## Approaches

Five were drawn and Olda chose the third.

1. **Icons in a gutter, no boxes** — Google Calendar's own answer. Rejected as the second choice:
   it reads well but wears nobody's face.
2. **Three cards: Kdy · Kam · Podrobnosti** — the strongest grouping, and the tallest sheet of
   the five. Rejected for the scrolling.
3. **Icons in soft circles, one row each (chosen)** — the gutter idea in the shape the app
   already uses: the icon-in-a-circle that sits in event capsules and on the floating buttons,
   over rows with the label left and the value right, which is what the Settings sheet already
   does. The two sheets come to look like one piece of work.
4. **Only the essentials, the rest under "Více"** — fewest things on screen, but reminders and
   repeat cost a tap every time. Rejected as a whole; its pinned save button is taken.
5. **Fields as tappable chips** — the boldest, and the least familiar; long values do not fit in
   a chip. Rejected.

## The sheet, top to bottom

| | Row | Icon |
| --- | --- | --- |
| | Header: **Nová událost** / **Upravit**, with a × at the right | `Close` |
| | The quick-add line — only when making something new | `AutoAwesome` |
| | What it understood: the chips, unchanged | |
| | **Název** — a large borderless field with a hairline under it | |
| 1 | **Kalendář** | `CalendarMonth` |
| 2 | **Od** | `Schedule` |
| 3 | **Do** | — (shares the row above's gutter, empty) |
| 4 | **Celý den** | `WbSunny` |
| 5 | **Opakování** | `Repeat` |
| 6 | **Připomenutí** | `Notifications` |
| 7 | **Místo** | `Place` |
| 8 | **Poznámka** | `Notes` |
| | **Uložit**, pinned below the scroll | |

**Kalendář goes second**, under the name, because it is the one field the quick-add line never
fills — it starts empty every time by Olda's own decision, and without it the line is captured
to the Inbox rather than written to a calendar. It was ninth of eleven.

**Od and Do keep one gutter between them.** Two clocks stacked is a column of the same mark;
the second row's words say which end it is.

## Decisions I made, for him to strike

- **The circle wears the calendar's colour** once one is chosen: that calendar's capsule fill
  behind its strong colour, from the table in `design.md`. Nothing else in the sheet says which
  calendar by anything but its name.
- **Místo and Poznámka become rows too** — the icon in its circle, and the text typed inline
  beside it with no box. Otherwise two outlined rectangles survive in a sheet that has none.
- **The quick-add line keeps a shape of its own**: a soft violet capsule rather than a row,
  because it is a sentence to type, not a value to set.
- **A × in the header.** The sheet closes on the scrim and on back today, neither of which is
  visible. This is the professional-looking part he asked for that costs one icon.
- **The switch stays a switch**, in the accent colour rather than Material's grey.

## Constraints

- `docs/design.md` → Look rules the colours, the type and the radii; no new ones.
- Czech only in `strings.xml`; the labels are all there already.
- Motion: the sheet's growth, the chip pop and `imePadding` are unchanged.
- No new library. The icons are `Icons.Rounded.*`, which the app already uses.

## What is left to the builder

- `Picked` gains an optional leading icon; Settings passes none and is untouched.
- A `FieldRow` for the icon-in-a-circle gutter, shared by the rows and by the two inline fields.
- **Every `testTag` the sheet has today survives.** The behaviour tests are the proof that a
  restyle changed only the looks; a tag renamed in passing throws that proof away.
