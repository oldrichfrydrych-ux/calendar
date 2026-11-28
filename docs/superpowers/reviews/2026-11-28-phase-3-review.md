# Phase 3 (Create + edit) — end-of-phase review

28 November 2026, a day late and after Settings shipped. Range: `e43f017..d87c904` — fourteen
commits, `62d961c` (design) through `d87c904`, plus `d1006b7`, the Inbox fix found by hand.

Reviewed against `docs/superpowers/specs/2026-11-27-phase-3-create-edit-design.md` and its plan,
`CLAUDE.md`, and `docs/design.md` → "Carried out of Phase 3" (what that section lists as
deliberately undone is not counted as a finding here).

**How it was checked.** `gradlew.bat testDebugUnitTest`: 256 tests, green.
`gradlew.bat connectedDebugAndroidTest --rerun` on the phone: **170 tests, 0 failures, 0
skipped** — the ten provider tests ran rather than skipping, because the debug build was
installed with `adb install -r -g` first. Then eight throwaway probes against the real provider,
in a calendar made and removed by the probe, for the cases no test covers. Every "verified"
below means a probe printed the answer; "reasoned" means I read the code and did not run it.

---

## 1. Important — an occurrence he edited, then deleted, comes back

`data/CalendarRepository.kt:510` (`delete(eventId)`), with `data/CalendarRepository.kt:181-195`
deciding what the screens see.

**What breaks.** He moves one Tuesday of Gym to 20:00 ("this occurrence"). Later he deletes that
Tuesday. Gym is back at 18:00 — and because the delete is held for five seconds behind Undo, it
vanishes and then pops back on screen when the window closes, which reads as "Do-day lost it".

**Verified.** Probe: `recurring=false`, exception id 13059 against series 13058; after the delete
that day held `[Gym@18:00]`.

**Why.** An edited occurrence is its own `Events` row with no `RRULE`, so `instances()` reports
`recurring = false` and its own id. The detail screen therefore asks nothing and deletes the row
whole as `EditScope.ALL`. Removing that row removes the "instead of", and the rule generates the
original occurrence again.

**Smallest fix, verified.** In `delete(eventId)`, when the row has `ORIGINAL_ID`, update it with
`STATUS = STATUS_CANCELED` instead of deleting it. One extra query, nothing above the repository
changes. Probe: the day was then empty.

## 2. Important — "this and following" leaves a duplicate where he had edited one occurrence

`data/CalendarRepository.kt:309` (`saveFollowing`) and `:366` (`endSeriesBefore`).

**What breaks.** He moves the fourth Tuesday to 20:00, then moves Gym to 17:00 "from the third
Tuesday on". The fourth Tuesday now holds **two** events. The delete path is worse: "delete this
and following" from the third leaves the edited fourth Tuesday behind — an event he deleted is
still in his calendar.

**Verified.** Probe 1: the fourth Tuesday held `[Gym driv@17:00, Gym pozdeji@18:00]`.
Probe 3: after deleting from the third onward, `[Gym@2026-12-01, Gym@2026-12-08,
Gym pozdeji@2026-12-22]` — three where two were wanted.

**Why.** Truncating the series with `UNTIL` says nothing about its exception rows. They are
independent `Events` rows and the provider goes on expanding them.

**Smallest fix, verified.** Before truncating, in both methods, drop the series' exceptions at or
after the cut:
`resolver.delete(Events.CONTENT_URI, "ORIGINAL_ID = ? AND ORIGINAL_INSTANCE_TIME >= ?", …)`.
Probe 7: one event per day afterwards.

## 3. Important — two deletes within five seconds, and the first one silently survives

`ui/editor/HeldDelete.kt:52` (`run`), `ui/shell/DoDayApp.kt:161` (`startDelete`),
`ui/calendar/CalendarStore.kt:71` (`hide`).

**What breaks.** He deletes event A, then event B inside the Undo window. A's own wait finishes,
finds `held != mine`, and returns **without writing**: A is never deleted. `CalendarStore.hidden`
is a single slot, so hiding B also un-hides A, which reappears while B's Undo bar is still up.

**Verified by reading, and pinned the wrong way round.**
`HeldDeleteTest.aSecondDeleteReplacesTheFirst` asserts `written == emptyList()` after the
replacement, so the abandonment is written down as intended behaviour. The identity check it
protects — not writing B twice — is right; dropping A is not.

**Smallest fix.** Have `hold` return the request it replaces, and have `startDelete` write that
one at once (its window is over the moment a second delete starts). One Undo bar then always
refers to the one pending delete, which is what the bar already assumes. The fuller fix — a queue
of pending deletes and a set of hidden instances — costs two classes and buys only a second Undo
bar he never asked for.

## 4. Minor — a counted series split after a cancelled occurrence runs one time too many

`data/CalendarRepository.kt:400` (`occurrencesBefore`).

**What breaks.** `COUNT=6` weekly; he deletes the second occurrence; then "this and following"
from the fourth. The tail is given `COUNT=4` where three were left, so the event runs seven times
in all.

**Verified.** Probe 2: `[Gym@12-01, Gym@12-15, Gym jinak@12-22, Gym jinak@12-29,
Gym jinak@01-05, Gym jinak@01-12]` — six visible where five were promised.

**Why.** It counts *instances*, and a cancelled occurrence has no instance, so the head looks
shorter than the rule says it is.

**Smallest fix.** Add the series' cancelled exceptions before the cut back into the count, or
compute the head's length from the rule's frequency rather than from the instance list.

**Why it is only Minor.** A `COUNT` rule cannot be made in Do-day — the design keeps counts in
Google Calendar — so this needs a counted series made there *and* an occurrence deleted before
the cut. The plan's Review Focus 4 claims this is pinned; `aCountedSeriesKeepsItsCount` covers
only the clean case.

## 5. Minor — any Czech word beginning with a weekday stem is eaten as a weekday

`ui/quickadd/QuickAdd.kt:157` — the weekday finder ends in `\w*`.

**Measured**, with a throwaway test at a fixed clock:

| typed | read as | title left |
| --- | --- | --- |
| `audit za čtvrtletí` | Thursday | `audit za` |
| `schůzka ve středisku` | Wednesday | `schůzka` |
| `oprava patra` | Friday | `oprava` |
| `patnáct minut na sebe` | Friday | `minut na sebe` |
| `nedělat nic` | Sunday | `nic` |

His own three lines are all read correctly, and the wrong reading is visible — the chip under the
line says so and tapping it gives the word back, which is the design's own answer to a wrong
guess. So this is a correction he has to make, not a wrong event he cannot see. Same family as
the icon keywords already carried out of Phase 2 ("let " matching "balet").

**Smallest fix.** Replace `\w*` with the real forms:
`pondeli|pondelek|pondelku|utery|streda|stredu|ctvrtek|ctvrtka|patek|patku|sobota|sobotu|nedele|nedeli`
followed by `\b`.

## 6. Minor — a calendar changed on a "this occurrence" edit is silently dropped

`data/CalendarRepository.kt:464` (`occurrenceValues`) writes no `CALENDAR_ID`, by design: an
exception inherits its calendar. But the sheet offers the calendar picker on an edit, so picking
a different calendar and choosing "this occurrence" closes the sheet as a save and leaves the
occurrence where it was. Reasoned, not probed.

**Smallest fix.** Leave the calendar field out when the scope may be `OCCURRENCE`, or say in the
sheet that one occurrence stays in its calendar.

## 7. Minor — the inherited log tag

`notify/ReminderNotifications.kt:307` logs reminder failures under `"ExpressiveCalendar"`.

---

## Verified correct

Things that could have been wrong and are not, each actually exercised:

- **His three quick-add lines**: `zítra v 15 porada` → porada tomorrow 15:00–16:00;
  `gym v pondělí 18-19:30` → gym next Monday 18:00–19:30; `zubař 3.12. v 9` → zubař 3 December
  09:00–10:00.
- **Re-editing an occurrence he already edited** works — the provider accepts `DTEND` on an
  exception row on this phone, which the `occurrenceValues` comment suggested it might not
  (probe 8).
- **The eight provider tests ran and passed**: an occurrence changing alone, an all-day
  occurrence landing on its own day (UTC midnight), a split leaving two series meeting at the
  right instant, a clean counted split, "following" on the first occurrence becoming a plain
  series update, and the three deletes.
- **`LocalInbox`** reads, changes and writes inside one `edit`, so two captures in quick
  succession cannot lose one; unreadable stored JSON loses the box rather than crashing, which is
  written down where it happens.
- **The reminder path**: `goAsync` around a suspending settings read, `CALENDAR_ID` in the alert
  projection, the ticks resolved exactly as the Settings sheet resolves them (re-seeding
  included), and every due alert marked fired whether it was shown or not.
- **`WRITE_CALENDAR`** is requested together with `READ_CALENDAR`.
- **A refused write** sets `failed` and leaves the sheet open rather than looking like a save.
- **No other written-but-never-read state.** The one case of that was
  `defaultReminderMinutes`, found by the Settings review and fixed.

## What the phase claims is tested and is not

- Review Focus 4 (a counted split) — only the clean case; finding 4.
- **Nothing anywhere covers an exception row meeting a later split or delete** — findings 1 and 2
  both live in that gap, and both cost him real events.
- `HeldDeleteTest.aSecondDeleteReplacesTheFirst` pins finding 3 as intended behaviour.
- The resize's own scope question is covered by `ResizeDragTest`, but no test drives a resize of
  an occurrence that is already an exception.
