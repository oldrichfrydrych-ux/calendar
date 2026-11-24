# Do-day

Do-day is a personal Android calendar: the day you have ahead, the free time left in it, and a way
to put the things you keep meaning to do into that free time. It reads and writes the calendars
already on the phone through Android's `CalendarContract`, so Google, Samsung and local calendars
keep syncing through the accounts the phone already has — no new account and no cloud of its own.
Agenda is home; Kalendář switches between Day, Week and Month; Plán drags items from the Inbox into
free slots. It is the companion of the task app, which owns the tasks and the Inbox.

The design and the roadmap live in [`docs/design.md`](docs/design.md).

## Build and run

Requires Android Studio with AGP 9 support, JDK 17+ and a device running **Android 10 (API 29)** or
later.

```bash
./gradlew installDebug
```

The debug build installs as `cz.olda.doday.debug`, so it sits beside a release build. Release
signing is read from a git-ignored `keystore.properties` in the project root (`storeFile`,
`storePassword`, `keyAlias`, `keyPassword`); without it the release build is signed with the debug
key. `./gradlew assembleRelease` builds it with R8 and resource shrinking on.

## Permissions

| Permission | Why |
|---|---|
| `READ_CALENDAR` / `WRITE_CALENDAR` | To show, create and edit events in the device calendars |
| `POST_NOTIFICATIONS` | To show reminder notifications (asked for only when they're on) |
| `USE_EXACT_ALARM` | So a 10-minute snooze rings after 10 minutes, not 17 |
| `INTERNET` | Only to download public holiday lists from `date.nager.at` |

There are no analytics, no ads and no trackers.

## Credits

Built on **Expressive Calendar** by Najeer-k11 (MIT), https://github.com/Najeer-k11/expressive-calendar

Its calendar engine — the `CalendarContract` layer, holidays, `.ics` import and export, reminder
notifications and the month widget — is kept here; the screens are Do-day's own.

- **[Rayane Bouafia](LICENSE)**, for the design system Expressive Calendar itself was built on
- **[Nager.Date](https://date.nager.at)** by Tino Hager, for the free public holiday API
- **Nunito** by Vernon Adams, Cyreal and Jacques Le Bailly (SIL OFL 1.1)
- **The Android Open Source Project** and **JetBrains**, for Jetpack Compose, AndroidX and Kotlin

See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for full attributions.

## License

Released under the [MIT License](LICENSE). Bundled fonts are under the SIL Open Font License 1.1;
see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) and [`licenses/`](licenses/).
