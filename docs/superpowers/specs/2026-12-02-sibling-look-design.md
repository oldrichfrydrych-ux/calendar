# Do-day and the task app as siblings — design

**Date:** 2 December 2026
**Status:** approved by Olda on 2 December 2026, including the authority rule below — the mockups
keep authority over layout, this document takes it over colour, typeface and corner radii.
**Touches:** Do-day's whole look (colour, type, shapes, the bottom bar), one new control, the
month widget, and the end of the font trial started on 1 December.

---

## Intent

Olda has two apps he uses every day: the task app (`cz.olda.tasks`, version 0.7) and Do-day. They
were designed months apart and look like the work of two different people. He wants Do-day to
**correspond to the task app** — recognisably the same hand — while staying **different enough
that a glance tells him which app he is in**. He also wants to get from the calendar into the
tasks without going through the launcher.

Those two wants pull against each other, and the whole design is the line drawn between them: what
the apps share, and what each keeps.

## Goals

1. A person who has used the task app finds Do-day familiar: the same typeface, the same colour
   vocabulary, the same corner radii, the same shape of bottom bar.
2. A glance at either screen says which app it is, with no reading.
3. One tap from Do-day into the task app, from the two screens where that is the natural next
   move.
4. The font trial of 1 December ends; the APK stops carrying four typefaces.
5. Nothing about the layout of any screen changes. Every mockup in `docs/mockups/` stays correct
   about where things are.

## Non-goals

- **The task app does not change.** Nothing here touches its repository. It keeps its own palette,
  which is the warm half of the pair.
- **Do-day does not get the task app's six themes** (Paper, Sepia, Mist, Forest, Carbon, Custom)
  or its custom-colour editor. One palette, two halves, as now.
- **The seven calendar colours do not change.** They are tied to real calendars in Olda's account
  and to a table of contrast figures that already holds.
- **Motion does not change.** Both apps already animate on springs with no hand-picked durations
  and both honour "Remove animations". That part is already a family.

## Anti-goals — what would make this a failure even if it shipped

- Do-day and the task app becoming hard to tell apart at a glance. A shared look that costs him
  orientation is worse than the mismatch it replaces.
- A second font trial. This design settles the typeface.
- Any screen's structure quietly drifting from its mockup because colour work went further than
  colour.
- The jump to the tasks appearing as a dead or erroring control on a phone that has no task app.

## Constraints

- `CLAUDE.md`: Kotlin, Compose, Material 3 from the stable BOM, one `app` module (plus
  `:baselineprofile`), no dynamic colour, user-facing text only in Czech in
  `res/values/strings.xml`, identifiers in English, no `android.*` in domain logic.
- `docs/design.md` says: "Where this document and a mockup disagree, the mockup wins — it is what
  Olda approved." This design changes colour and type, which the mockups also show. **Proposed
  rule, Olda's to accept:** the mockups keep authority over *layout and structure*; this document
  takes authority over *colour, typeface and corner radii* from the moment it is approved, and
  `docs/design.md` → Look is rewritten to match.
- Bundling Manrope adds a fourth font binary to credit under the SIL Open Font License. The three
  trial faces leave at the same time, so the count goes down, not up.
- `ContrastTest` holds every text pair at 4.5:1 and every icon-on-accent pair at 3:1. Every figure
  below was computed before it was written down, and the new pairs join that test.
- The month widget draws through the platform `Typeface` and has its own family XML. It follows
  this design; it is not left behind as it was during the trial.

---

## Approaches

**A — Siblings (chosen).** Do-day takes the task app's typeface, its colour *roles*, and its
shape scale, and gets one palette built deliberately as the cool counterpart of the task app's
warm one. The accent stays Do-day's violet. One palette means the calendar colours are checked
against one background pair, not twelve.

**B — The whole catalogue.** Do-day adopts all six of the task app's themes and its custom-colour
editor, so both apps can be re-skinned together. Rejected for cost and risk: every one of the
seven calendar colours, in capsule and strong form, would have to stay readable on six papers in
two modes — twelve backgrounds instead of two — and a theme Olda never uses would still have to be
right.

**C — Type and shapes only.** Manrope and the radii, colours untouched. Rejected as too thin: the
white screen with the white floating bar is the thing that reads as "a different app", and leaving
it is leaving the request unanswered.

Olda chose **A** on 2 December.

---

## The design

### What the two apps share

| | Task app | Do-day, after this |
| --- | --- | --- |
| Typeface | Manrope, 500–800 | Manrope, 500–700 |
| Paper | tinted, not white (#FAF7F3) | tinted, not white (#F6F5FB) |
| Card | pure white on the tinted paper | pure white on the tinted paper |
| Bottom bar | a dark floating pill, in both themes | a dark floating pill, in both themes |
| Radii | 8 / 12 / 16 / 20 / 22 | 8 / 12 / 16 / 20 / 22 |
| Now line | warm coral, not the accent | warm coral, not the accent |
| Role names | `paper`, `card`, `ink`, `quietInk`, `lines`, `accent`, `bar`… | the same names |

### What keeps them apart

Three things, in the order the eye reads them:

1. **Temperature.** The task app is warm — beige paper, brown ink. Do-day is cool — lilac-white
   paper, blue-black ink. This is the signal that works at arm's length, before any detail.
2. **The accent.** Coral #E2502A in the tasks, violet #5B3FD1 in the calendar. Every add button,
   every selected tab and every highlight in each app carries its own one.
3. **The content.** An hour grid, a week strip and coloured capsules are not a list of tasks.

That is deliberately *not* the typeface and *not* the shapes: nobody identifies an app by its
corner radius, so those are the cheapest things to share and the most useless to differentiate.

### The palette

The roles, named as the task app names them wherever it has the same role. Light is the half
Android's light setting shows, dark the other. Every figure below is a measured contrast ratio
against the background named.

| Role | Light | Dark | Used for |
| --- | --- | --- | --- |
| `paper` | #F6F5FB | #121216 | the background behind everything |
| `card` | #FFFFFF | #1C1B23 | rows, the week strip, chips, sheets |
| `ink` | #1B1B22 | #F1F0F6 | everything you read |
| `quietInk` | #5A5A68 | #A7A6B4 | times, meta lines, hour labels |
| `lines` | #E3E1EC | #2A2933 | row dividers, hour lines |
| `accent` | #5B3FD1 | #9F8CFF | add button, selected day, + on suggestions |
| `onAccent` | #FFFFFF | #1B1430 | icons and text on the accent |
| `accentText` | #432CA6 | #C3B8FF | accent-coloured words |
| `accentSoft` | #EFEDF8 | #2A2442 | selected tab's tint, suggestion rows, segmented control |
| `nowLine` | #C63F22 | #FF7A59 | the line across the hour grid, and the time written beside it |
| `holiday` | #C62828 | #FF8A80 | a public holiday's date number, in Měsíc and on the widget |
| `bar` | #1B1B22 | #231F2E | the floating bottom bar |
| `barSelectedPill` | #332D47 | #3A3350 | the pill behind the selected tab |
| `onBar` | #F1F0F6 | #F1F0F6 | the selected tab's icon and label |
| `onBarUnselected` | #A7A6B4 | #A7A6B4 | the other tabs' icons |
| `barAccent` | #9F8CFF | #9F8CFF | the add button, where it sits on the dark bar |
| `onBarAccent` | #1B1430 | #1B1430 | the + glyph on that button |

`nowLine` is one colour per theme, used for the line and for the time beside it. `barAccent` is the
same value in both themes, and it is **not** `accent`: see *The add button on a dark bar* below.

Measured, with the requirement each has to clear:

| Pair | Light | Dark | Needs |
| --- | --- | --- | --- |
| `ink` on `paper` | 15.80 | 16.49 | 4.5 |
| `ink` on `card` | 17.12 | 15.06 | 4.5 |
| `quietInk` on `paper` | 6.26 | 7.79 | 4.5 |
| `quietInk` on `card` | 6.78 | 7.12 | 4.5 |
| `quietInk` on `accentSoft` | 5.86 | 6.13 | 4.5 |
| `onAccent` on `accent` | 6.83 | 6.45 | 3 |
| `accentText` on `paper` | 9.01 | 10.34 | 4.5 |
| `accentText` on `accentSoft` | 8.44 | 8.13 | 4.5 |
| `nowLine` on `paper` | 4.68 | 7.28 | 4.5 |
| `nowLine` on `card` | 5.08 | 6.65 | 4.5 |
| `holiday` on `paper` | 5.19 | 8.19 | 4.5 |
| `onBar` on `bar` | 15.11 | 14.18 | 4.5 |
| `onBarUnselected` on `bar` | 7.14 | 6.70 | 4.5 |
| `onBar` on `barSelectedPill` | 11.53 | 10.48 | 4.5 |
| `barAccent` on `bar` | 6.25 | 5.87 | 3 |
| `onBarAccent` on `barAccent` | 6.45 | 6.45 | 3 |

The tightest pair in the whole set is `nowLine` on light paper at 4.68. The seven calendar colours
were re-measured against the new paper and all seven clear 3:1 as graphical marks — the lowest is
Money at 4.33 — and their capsule/text pairs are untouched, so the figures already in
`docs/design.md` stand.

**The now line crossing a capsule.** The line is drawn over whatever is under it, so it has to
hold 3:1 against all seven capsule fills, not only against the paper. The light coral is #C63F22
for exactly this reason: at 3.93–4.17 against the seven light fills it clears the bar everywhere,
with Work and Tasks the tightest at 3.93. In the dark theme #FF7A59 scores 4.71–5.40 against the
seven dark fills. No outline, notch or shadow is needed, and `ContrastTest` gains fourteen pairs it
can hold — so this is a measured rule rather than something left to the eye.

A lighter coral was tried first (#E0603F, the task app's own now-line colour) and **rejected**: it
lands at 2.75–2.92 against the capsule fills, under the 3:1 bar. The family resemblance survives
anyway, because what makes it a resemblance is that the now line is a warm colour distinct from
the accent, not that it is the same hex.

**The add button on a dark bar.** Do-day's + sits inside the bottom bar, so moving the bar to
#1B1B22 puts the app's most-used control on a near-black field. The violet accent #5B3FD1 scores
**2.51:1** there — under the 3:1 bar, and in the *light* theme, where it is 7:1 today. The add
button therefore takes `barAccent` #9F8CFF in both themes (6.25:1 on the bar), and its glyph takes
`onBarAccent` #1B1430 rather than white, because white on #9F8CFF is only 2.74:1. Everywhere other
than the bar, `accent` is unchanged.

**Two pairs are deliberately not contrast-gated**, and `ContrastTest` must not be extended to
them: `barSelectedPill` against `bar` (1.31:1) and `onBar` against `onBarUnselected` (2.12:1). The
pill is a quiet tint — the task app's own is 1.38:1 — and what marks the selected tab in Do-day is
that it alone carries a label and is wider than the others. Both icon colours clear 4.5:1 against
the bar on their own, so nothing is unreadable; the selection is simply not carried by colour, and
a 3:1 assertion there would be inventing a requirement the design does not make.

### Type

**Manrope**, the task app's typeface, bundled as the same upstream variable font
(`manrope_variable.ttf`, one `wght` axis, SIL Open Font License).

Weights follow the rule the trial established: the scale's 700/800/900 were chosen for rounded
Nunito, and a grotesk on those numbers shouts, so a grotesk substitutes **500/600/700**. That is
exactly the range the task app uses, which is the point.

| Role | Size | Weight | Line height |
| --- | --- | --- | --- |
| `title` | 32 | 700 | 38 |
| `heading` | 17 | 700 | 22 |
| `body` | 16 | 600 | 21 |
| `bodySoft` | 15 | 500 | 20 |
| `small` | 13 | 500 | 17 |
| `time` | 15 | 600 | 20 |
| `timeSmall` | 13 | 500 | 17 |

Sizes, line heights, letter spacing and the tabular figures on `time` and `timeSmall` are exactly
as they are today. Only the family and the weight numbers move.

**The font trial ends.** Inter, IBM Plex Sans and Noto Sans leave the APK — 3.4 MB of it. Manrope
joins Nunito in the picker for as long as Olda wants to live with the pair, and then the picker,
its Czech strings and the stored `font_face` preference go too. `FontChoice` keeps exactly two
entries in the meantime, so the trial machinery that already exists carries the decision rather
than being rebuilt.

**Manrope is the shipped default**, which means three things have to move with it: the default in
`DoDayTheme`'s `face` parameter, the default in `ThemeSettings`, and the fallback in
`SettingsStore` — all three say `NUNITO` today. A phone with `font_face` stored as `INTER`, `PLEX`
or `NOTO` from the trial reads as **Manrope**, not Nunito: those three are grotesks at 500/600/700
and Manrope is the grotesk that replaced them, so it is the honest successor. Without this, Olda
would install the update and see no change at all until he opened Nastavení, which is goal 1
failing silently.

### Shapes

Material's five roles take the task app's figures: 8 / 12 / 16 / 20 / 22. Today Do-day's
`extraLarge` is 28, which is what makes a bottom sheet's top rounder than anything under it.

Do-day's own shapes keep their jobs: **capsules stay capsules** (radius = half the height, at most
24) because they are the calendar's signature, and cards and sheets come from 24 to **22** to
match. Buttons stay 44–52 dp circles.

### The bottom bar

The single biggest visible change. Today: a white floating bar with a soft shadow, and a
violet-tinted pill behind the selected tab. After: a **dark** floating bar in both themes, with a
violet-tinted pill — the task app's structure, Do-day's colour.

Everything else about it stays: the selected tab keeps its label and its extra width, the other
three are icons alone, and past a text size of 1.5× the labels come off and the four tabs go back
to equal shares.

### The jump into the tasks

- **Where: one place, in Agenda**, as a second floating circle beside the settings circle that
  already sits at the top trailing corner of the list, and it fades on scroll exactly as that one
  does. Neither Agenda nor Inbox has a top bar to hang anything in — Agenda's settings control
  floats over the list, and Inbox has no title row at all — so "the header" does not exist to put
  this in.
- **Not in Inbox**, although its rows are the task app's own data and that is where the door
  belongs by meaning. Giving Inbox somewhere to put it means giving Inbox a header, which is the
  layout change goal 5 and the anti-goals forbid, and `docs/mockups/screens.png` does not show
  one. If Olda wants it there later it is a row at the end of the list, and that is a change to a
  mockup and its own piece of work.
- **What it looks like:** a 44 dp circle matching the settings one, holding a rounded checklist
  icon in `quietInk`, with a Czech content description. No label, no badge, no count.
- **What it does:** starts the task app's launcher activity for `cz.olda.tasks`. Confirmed on
  Olda's phone: that is the installed package, and the task app sets no `applicationIdSuffix`, so
  there is no separate debug package to fall back to.
- **When the task app is not installed:** the button is **not drawn at all**. Not disabled, not a
  toast, not a Play Store link — the app is not on Play.
- **Manifest:** `<queries><package android:name="cz.olda.tasks" /></queries>`. Package visibility
  on API 30 and up otherwise makes the launch intent come back null even when the app is there.
  This is a manifest declaration naming one package, not a permission.
- **Windows-readiness:** the launch sits behind a small interface in its own file, the way calendar
  storage and notifications do, so no domain code gains an `android.*` import.
- **One way only.** The task app gets no button back to Do-day; that is its own repository and its
  own change, and it is not part of this.

### The month widget

A recolour and a font swap, not a redraw. `manrope_family.xml` replaces `nunito_family.xml`, with
Manrope's instances at 500/600/700 where the provider asks for 800/700 today.

**Its base stays the white one.** A widget is a card lying on the wallpaper, not a screen, so it
draws on `card` (#FFFFFF light, #1C1B23 dark) — which is what it draws today under the name
`background`. `paper` has no job on a home screen and the widget does not take it; that is what
keeps this a recolour instead of a redraw.

**Six roles, exactly the six it has today**, renamed and re-valued: `card`, `ink`, `quietInk`,
`accent`, `onAccent` and `holiday`. Not `lines` — `WidgetPalette` has no line colour because the
widget draws no rules, and handing it one would be giving it something new to draw. An earlier
draft of this document listed `lines` and omitted `onAccent`; both were wrong, and `onAccent` is
the one the widget genuinely needs, for today's number on the accent cookie.

**The widget is Manrope unconditionally**, even while Nunito is still in the picker. If Olda
spends a day back in Nunito, the home screen will disagree with the app for that day. That is the
same trade `docs/design.md` already made when it kept the widget in Nunito through the four-face
trial, and for the same reason: wiring the widget to the preference means two family XMLs and a
redraw on every preference change, which is work thrown away as soon as the picker goes.

### Code-level naming — my call, not Olda's

Do-day's colour roles are renamed to the task app's names: `background`→`paper`,
`surface`→`card`, `text`→`ink`, `textSecondary`→`quietInk`, `hairline`→`lines`, and six new roles
join them. Invisible on the phone. The reason is that the palette gains six roles that already
have names in the other app, and carrying two vocabularies for one design is how the two apps
drift apart again. It is a compiler-checked rename inside a file that is being rewritten anyway.

---

## What is left to the builder

- Whether the new roles live in one `AppPalette`-shaped data class or stay as Do-day's existing
  `DoDayColors` with the new fields added. Either is fine; the names are what matters.
- Which rounded checklist glyph from `material-icons-extended` reads best at 44 dp.
- The order of the work, and how it splits into commits.

## Before any of this can start

**The authority rule needs Olda's yes.** `docs/design.md` says the mockup wins where it and the
document disagree, and the mockups are what show the white paper and the white bottom bar — the
two largest changes here. Until he accepts that the mockups keep authority over layout while this
document takes it over colour, typeface and radii, the paper and the bar cannot be touched and
approach A collapses back towards C. It is a precondition, not a task.

## Open questions

- **Does the task app get a button back to Do-day?** Olda's call, and a separate piece of work in
  a separate repository.
- **How long does Manrope sit beside Nunito in the picker** before the picker is deleted? Olda's
  call, by living with it.
