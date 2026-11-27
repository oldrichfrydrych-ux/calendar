# Animated tab icons in the floating bar — design

27 November 2026. A small change to `ui/shell/FloatingBar.kt` and `ui/shell/Destination.kt`.

## Intent

Olda asked for animated icons in the bottom bar on tap, each specific to its own icon, in the
spirit of Material 3 Expressive. Today the only thing that moves when a tab is tapped is the
violet pill sliding across; the four icons sit still, and the bar is the one part of the app a
finger touches dozens of times a day.

Why it is worth doing now rather than in Phase 7, where polish lives: the bar is the app's
front door, and every phase so far has shipped its own motion. This is two days' worth of
change, not a phase.

## Goals

- Each of the four tabs answers a tap with a movement of its own, recognisably about that icon.
- Selection reads at a glance from the icon itself, not only from the pill behind it.
- All of it on the three springs in `ui/motion/Motion.kt`, with no new library and no new assets.

## Non-goals

- The + button. It is inert until Phase 3 and will get its own motion with the editor.
- Haptics. `docs/design.md` → Motion promises a light vibration on "drops, snaps and ticks";
  a tab tap is neither, and the system already gives it its own touch feedback.
- Hand-authored animated vectors (an opening tray lid, a sweeping clock hand). Judged a bad
  trade for a 22 dp glyph: four icons redrawn by hand, a new dependency, and glyphs that stop
  matching the rest of Android. Phase 7 can revisit it if the result feels thin.

## Anti-goals

- **A bar that feels slower.** The flourish must never delay the screen change or swallow the
  next tap. A second tap cancels the movement in flight and replays it from the beginning —
  which is a jump, chosen deliberately: progress 1 *is* rest, so a replay has to put progress
  back to 0, and a tap answered with the tail end of the last movement would not read as an
  answer. (The first draft of this document promised a resume "from where it is"; that is not
  achievable for a one-shot gesture, and it is the replay Olda wants when he taps twice.)
- **Four icons doing the same shrug.** If the movements are not distinguishable from each other
  there is no reason to prefer this to a plain scale pop.
- **Motion that keeps asking to be watched.** This fires on every tap, dozens of times a day:
  one short move each, nothing that loops, nothing that bounces more than once.

## Constraints

- `CLAUDE.md`: Kotlin + Compose, Czech user-facing text only in `strings.xml` (nothing new here),
  no `android.*` in pure logic, every animation on Quick / Move / Playful with no hand-picked
  durations, smoothness judged in a release build, works with Android's "Remove animations" on.
- `docs/design.md` → Motion is authoritative and has a "Switch tab" row that this rewrites.
- Compose BOM 2026.11.01 (material3 1.5.0), `material-icons-extended` 1.7.8 — so
  `Icons.Outlined.*` is already on the classpath beside `Icons.Rounded.*`.
- The bar's accessibility must not change: the whole tab is one node carrying the Czech label,
  and the icon stays decorative.

## Approaches

Three were considered, in the conversation of 27 November:

- **A — a transform per icon** on the existing vectors, through `graphicsLayer`. No new assets,
  everything inside the three springs. The icons do not change shape, so it is transform
  theatre rather than true morphing.
- **B — the fill morph** Material 3 actually specifies for a navigation item: outlined when
  unselected, filled when selected. Makes selection more legible, but is identical for all four
  icons, so on its own it is not what was asked for.
- **C — real per-icon morphs** with `AnimatedImageVector` and hand-authored AVD XML. The most
  expressive and much the most work; see Non-goals.

**Chosen: A and B together.** B puts the app on the documented Material behaviour and does the
useful work of showing which tab is live; A gives each icon its character on tap. C is left out.

Worth recording, because the two halves of the request pull slightly apart: Material 3
Expressive's own hallmarks are spring physics and shape morphing, and its documented treatment
of a *navigation icon* is the uniform fill swap of B. The per-icon flourish of A is ours, built
on the spec rather than taken from it.

## The how, as decided

**The fill morph (B).** `Destination` carries two vectors: `icon` (`Icons.Outlined.*`, at rest)
and `iconSelected` (`Icons.Rounded.*`, chosen). Both are drawn stacked in the tab, their alphas
crossfading on **Quick** with selection — a state change, which is what Quick is for. The
selected icon also pops once, 1 → 1.12 → 1, on **Playful**; the pop rides the tap's own spring,
so a tab that becomes current without being touched (a tapped reminder opening Agenda) fills
without popping. The pop is the answer to a finger, not to a selection.

**The flourish (A).** One short movement per icon, on **Playful**, from a single 0 → 1 spring
whose overshoot is the character of the thing:

| Tab | Icon | On tap |
| --- | --- | --- |
| Agenda | `Today` | a page turn: `rotationX` from −14° flattening out, `scaleY` 0.88 → 1 |
| Kalendář | `CalendarMonth` | the grid settles: `rotationZ` from −8° straightening, scale 0.9 → 1 |
| Plán | `Schedule` (a clock) | one sweep: `rotationZ` through a full −360°, overshooting like a hand |
| Inbox | `Inbox` (a tray) | lift and drop: 8 dp up, the overshoot carrying it back down past rest |

Each is a pure function of the spring's progress, in its own file beside `BarGeometry` — the
precedent in this bar for arithmetic that can be wrong without looking wrong. At progress 1
every one of them is the identity transform, which is also what the phone shows when animations
are removed.

**When it fires.** Every tap on a tab, including a tap on the tab already chosen — in Kalendář
that re-tap already means "back to today", so the icon confirming it is useful rather than
noise. Not when the tab changes from elsewhere (a tapped reminder): the flourish answers a
finger. The fill morph follows selection whatever moved it.

**Interruptible.** The flourish is animated from wherever it has got to, so a second tap during
the first one restarts rather than queues, and nothing in the tap path waits for it.

## What is left to the builder

- The exact angles, lifts and scales above are starting values, to be tuned on Olda's phone in
  a release build — as `docs/design.md` → Motion says of all the springs.
- How the per-tap trigger is held (a counter per tab, an `Animatable`, a key on
  `LaunchedEffect`) — whichever keeps a second tap restarting the movement.
- Whether the pop of B and the flourish of A are one spring or two, as long as each stays on its
  named spring.
- The `docs/design.md` → Motion "Switch tab" row has to say what the bar does now.
