# Sound profile — proposal

**Date:** 3 December 2026
**Status:** **Built on 3 December: the haptic half and the drag click** (`plans/2026-12-03-haptics.md`,
Tasks 1 to 4). Every Haptic in the table below now fires, through `ui/motion/Feel.kt`, and
`tik.ogg` plays beside the drag tick. The six other sounds and the two reminder vibrations are
still waiting on Olda, below. His answers on 3 December:

- **The drag tick gets the quiet click as well as the vibration.** "Ano, přidej cvaknutí."
- **No switch in Nastavení.** *(Claude's call, 3 December, since he answered only the tick.)*
  One quiet touch sound does not earn a row of its own: it is played with
  `USAGE_ASSISTANCE_SONIFICATION`, so the phone's own "Zvuky při dotyku" setting and its volume
  already govern it, and on silent or in Do Not Disturb only the haptic is left. If the other six
  sounds are built later, a switch can arrive with them, when there is something to switch.

**Not being built yet:** the six sounds other than the tick, and the reminder vibrations. Both
reminder entries need *new notification channels* — Android cannot change a channel's sound once
it exists — and a new channel loses whatever Olda set for the old one in the phone's settings.
That is his decision to make, not one to slip in beside a haptic.
**Listen:** https://claude.ai/artifact/6xaJwJ5mBneo6B5r3NmBU2 — the page "Zvukový profil Do-day"
plays every sound. The same sounds are in `sounds/` as OGG.

## The idea

One instrument, one key, and silence by default. Under the finger the phone mostly gives a light
vibration, as it already does for ticks and snaps (`design.md` → Motion). Sound comes only when
the day actually changes: an event is coming, something was planned, saved or deleted.

- **Instrument:** a soft "glass kalimba". A sine fundamental with two inharmonic partials
  (×2.76 and ×5.4) that die fast, a 4 ms attack, an exponential tail, and a short airy room.
- **Key:** A major pentatonic (E, F♯, A, B, C♯). Everything stays consonant together.
- **Signature, "do – day":** a rising fourth, E5 → A5, with a quiet C♯6 shimmer. It is the
  reminder sound, so a Do-day alert can be recognised from a pocket.

## The sounds

| File | Name | When | Length | Level (peak) | Haptic |
|------|------|------|--------|--------------|--------|
| `pripominka.ogg` | Připomínka | a reminder before an event | 1.6 s | −3 dBFS | notification vibration: two pulses, 40 + 60 ms |
| `zacina_ted.ogg` | Začíná teď | an event starting now (A5 + E6 twice, brighter) | 1.4 s | −3 dBFS | two pulses, 60 + 60 ms |
| `naplanovano.ogg` | Naplánováno | an accepted suggestion, an Inbox item dropped in Plán, a goal slot taken | 0.5 s | −14 dBFS | `Confirm` |
| `ulozeno.ogg` | Uloženo | an event saved from the editor, or moved or stretched on the grid | 0.35 s | −15 dBFS | `Confirm` |
| `smazano.ogg` | Smazáno | the delete he tapped, when the event leaves his day (falling, muffled) | 0.5 s | −16 dBFS | `Reject` |
| `zpet.ogg` | Zpět | Undo tapped in the snackbar (a short glide up) | 0.4 s | −15 dBFS | `ToggleOff` |
| `tik.ogg` | Tik | each 15-minute step while dragging. **Built: the vibration and the click.** A *lift* gets the vibration alone, since a lift is not a step | 0.05 s | −24 dBFS | `SegmentTick` |

No sound for switching tabs, scrolling, opening sheets or anything else that changes nothing.

## Rules

- **Haptics lead, sound adds.** Every sound above has a haptic partner. Without the sound, the
  haptic alone still tells the story.
- **Respect the phone.** On silent, on vibrate and in Do Not Disturb, only the haptic plays. In-app
  sounds use `AudioAttributes.USAGE_ASSISTANCE_SONIFICATION`, so the same volume as touch sounds
  governs them.
- **Never wait for an animation.** A sound starts with the touch or the landing, on the same frame
  as the spring in `ui/motion/Motion.kt`. With "Remove animations" on, the sound still plays: it
  belongs to the action, not to the motion.
- **Sibling later.** The task app can take the same instrument in a warmer, falling variant, so
  the two apps are siblings by ear too. That is its repository's own change.

## Technical notes

- Play in-app sounds with `SoundPool`, which is part of Android: no new library, no new permission.
  Files go in `res/raw` (about 60 KB for all seven).
- **Android cannot change the sound of a notification channel once it exists.** A custom reminder
  sound means a new channel (for example `event_reminders_v2`, replacing `CHANNEL_ID =
  "event_reminders"` in `notify/ReminderNotifications.kt`) and deleting the old one. Whatever Olda
  set for the old channel in the phone's settings does not carry over. Say so in the task's note
  to him.
- "Začíná teď" plays for a reminder set to the event's own start (`reminder_at_time`, "V čase
  události"). Every earlier reminder plays "Připomínka". From Android 8 a sound belongs to a
  channel, not to a single notification, so the two kinds need two channels (for example
  `event_reminders_v2` and `event_starting_v2`).
- `sounds/synth.py` writes all seven as 48 kHz WAV (`python3 synth.py <folder>`). The OGGs here
  were encoded from them with `ffmpeg -c:a libvorbis -q:a 5`. Change the script, not the files.

## Answered, 3 December

- [x] **A switch in Nastavení?** No switch. Do-day follows the phone: the click is played with
  `USAGE_ASSISTANCE_SONIFICATION`, so silent, vibrate, Do Not Disturb and the system volume
  already govern it -- and because that usage does *not* reach the "Zvuky při dotyku" switch
  (only `playSoundEffect` consults `SOUND_EFFECTS_ENABLED`), the app reads and watches that
  setting itself. So his one switch really is the only one.
- [x] **The drag tick:** the quiet click as well as the vibration. "Ano, přidej cvaknutí."
