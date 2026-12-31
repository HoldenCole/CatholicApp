# Version history

The **app version** is the number Introibo shows in Settings → About and
the one this record keeps. It is set in one place per platform:

- Android: `APP_VERSION` in `ui/today/SettingsScreen.kt`
- iOS: `SettingsView.appVersion` in `Screens/Today/SettingsView.swift`

The store numbers follow their own trains and do not have to match:

- Google Play: `versionName` and `versionCode` in `android/app/build.gradle.kts`.
  The `versionCode` must go up for every upload.
- App Store / TestFlight: `version` in `fastlane/Fastfile`, written into
  `MARKETING_VERSION` at build time.

| App version | Date | Google Play | App Store |
|---|---|---|---|
| 1.5 | in progress | 1.5.0 (versionCode 17, or higher at upload) | 1.5.10 |
| 1.4 | not released: its changes are in 1.5 | — | TestFlight only |
| 1.3 | December 2026 | 1.3.0 (versionCode 16, or higher at upload) | 1.5.9 (1.5.8 had already been approved) |
| 1.2.5 | before December 2026 | — | — |

## 1.5 — in progress

1.4 was built and tested but never released on its own. Everything in it
is part of 1.5.

- **Schola, rebuilt.** The Learn Latin tab is a new course: 16 lessons in
  four chapters (pronunciation, the common prayers, the Mass, reading on
  your own), each with short teaching pages, the text line by line, four
  kinds of exercise and a closing check that seals the lesson. Sealed
  lessons' words come back in Repetitio, a spaced review, and
  Vocabularium lists every word met. In English, Spanish and French.
  Nothing from Schola appears outside its tab; no streaks.
- **Smoother scrolling on iPhone** (ProMotion screens especially): the
  Today screen no longer re-renders the whole app while scrolling.
- **The Prayers at the Foot of the Altar, whole:** the versicles after the
  *Indulgéntiam* and the *Aufer a nobis* were missing; in Passiontide and
  at Requiems only Psalm 42 is now left out.
- **The Office of the Dead and All Souls** follow Divinum Officium's own
  texts in every Office form and language.
- **The Mass and the Office, checked day by day** against Divinum Officium,
  with the errors found put right.
- **Penance:** the "1962 discipline" is the law in force in 1962.
- **The English Martyrology** is complete, each entry on its own day.

## 1.3 — December 2026

A big update. These are the changes since the last store version bump
(7 October 2026):

- **The 1963 Monastic Breviary.** A new Office form in Settings. All eight
  hours of St Benedict's Office are provided for every day from late
  November 2026 to the end of 2030, in Latin with English, Spanish or
  French.
- **French.** A third vernacular, beside English and Spanish. It covers
  the interface, the Missal, the Divine Office, the prayer library, the
  Rosary, the Stations, confession, the Martyrology, the reference
  articles, the saints' pages and the Latin lessons. The French
  translations of the Proper of the Mass are used by permission of the
  Abbaye Sainte-Madeleine du Barroux (see `french-translation/README.md`).
- **Prayers.**
  - Seven new litanies, and a Litanies occasion.
  - Night Prayers and the prayers after the Rosary.
  - The prayers said at Mass, added to the prayer library.
- **Divine Office.**
  - Matins reads the lessons Divinum Officium prints, in every book.
  - The Scripture of August to November.
  - The hymns of the older books take the doxology of the feast or
    season.
- **Latin lessons.** The declension and conjugation tables, in all three
  languages.
- **Accuracy.**
  - Every lesson and Mass reading checked against its Latin.
  - The saints' Mass prayers corrected.
  - Statements in the reference and saints' pages that could not be
    verified, corrected or removed.
- **Settings.**
  - A Credits section at the very bottom, with Divinum Officium (MIT
    License) and the Abbey of Le Barroux's credit in its own words.
  - The version shown is now 1.3.
- **Android.** The system bars follow the app's theme.
