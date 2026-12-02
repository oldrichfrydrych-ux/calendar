# Third-party notices

This app bundles two font binaries and links a number of Apache-2.0 libraries. Their licences and
copyright notices are reproduced here, which is what the SIL Open Font License requires of anyone
redistributing the font software.

Manrope is what the app ships in. Nunito is what it wore until 2 December 2026 and is kept beside
it only while Olda lives with the pair; when he is done, it leaves the repository and this file.
Inter, IBM Plex Sans and Noto Sans were candidates in the same trial and are already gone.

---

## Fonts (bundled binaries redistributed in this repository)

### Manrope

    Copyright 2019 The Manrope Project Authors (https://github.com/googlefonts/manrope)

- **Licence:** SIL Open Font License 1.1. See [`licenses/OFL-1.1.txt`](licenses/OFL-1.1.txt).
- **Where it came from:** the Google Fonts repository, `ofl/manrope/Manrope[wght].ttf` (version
  4.505), the upstream variable font with a single `wght` axis.
- **Modified: no.** The file is byte-for-byte upstream — SHA-256
  `3ae11c49db0455a3cc33e37d380f20fdb8c7f8b41dc07625c177e3d87a9d6ae6`, checked against the
  download — renamed to `manrope.ttf` because Android resource names allow neither brackets nor
  upper case. It is the identical binary the task app ships, which is the point of it.
- **No Reserved Font Name is declared** in the binary's name table, so OFL §3 places no
  restriction on the family name.

Designed by Mikhail Sharanda, as the binary's own name table credits him.

### Nunito

    Copyright 2014 The Nunito Project Authors (https://github.com/googlefonts/nunito)

- **Licence:** SIL Open Font License 1.1. See [`licenses/OFL-1.1.txt`](licenses/OFL-1.1.txt).
- **Where it came from:** the Google Fonts repository, `ofl/nunito/Nunito[wght].ttf` (version
  3.602), the upstream variable font with a single `wght` axis.
- **Modified: no.** The file is byte-for-byte upstream, renamed to `nunito.ttf` because Android
  resource names allow neither brackets nor upper case.
- **No Reserved Font Name is declared** in the binary's name table, so OFL §3 places no restriction
  on the family name.

Designed by Vernon Adams, with later work by Cyreal, Jacques Le Bailly and the Google Fonts team.

---

## Public holiday data

Holidays are fetched at runtime from [Nager.Date](https://date.nager.at) (MIT Licence,
copyright Tino Hager). No holiday data is stored in this repository.

---

## Libraries (linked, not redistributed here)

All under the Apache License 2.0:

- Jetpack Compose and AndroidX: Copyright The Android Open Source Project
- `androidx.navigation:navigation-compose`: Copyright The Android Open Source Project
- `androidx.compose.material:material-icons-extended` is the Material Symbols icon set as Compose
  `ImageVector`s. Copyright Google LLC / The Android Open Source Project.
- `androidx.graphics:graphics-shapes`: Copyright The Android Open Source Project
- Kotlin and the Kotlin standard library: Copyright JetBrains s.r.o.

Gradle resolves these from Maven Central and Google's Maven repository at build time; no copy of any
of them is stored in this repository.

---

## Trademarks

Google, Material, Material Design and Android are trademarks of Google LLC. This project is not
affiliated with, sponsored by, or endorsed by Google.

---

## The app this one is built on

Do-day keeps the calendar engine of **Expressive Calendar** by Najeer-k11
(https://github.com/Najeer-k11/expressive-calendar, MIT Licence): the `CalendarContract` layer,
holidays, `.ics` import and export, reminder notifications and the month widget.

That app's look and theme code in turn came from **Rayane Bouafia**'s *Expressive Clock* /
Material 3 Expressive design system (MIT Licence). Both copyright notices are kept in
[`LICENSE`](LICENSE). Do-day's own screens replace that design entirely; nothing of Google's
unshipped Material 3 Expressive concept renders is included in this repository.
