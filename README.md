# Introibo

**A prayer companion for traditional Catholics attending the Latin Mass.**

*Introibo ad altare Dei. Ad Deum qui laetificat juventutem meam.*

No accounts. No tracking. No ads. Works completely offline. All data stored locally on device.

---

## Overview

Introibo puts the complete 1962 Missale Romanum in your pocket with daily Propers automatically interleaved with the Ordinary in correct liturgical order, so you can follow along at Mass from the Prayers at the Foot of the Altar through the Last Gospel. Beyond the Missal, it is a full daily companion with the Divine Office, an interactive bead-by-bead Rosary, Stations of the Cross, 67 traditional prayers with a customizable personal prayer rule, patron saint tracking with daily practice checklists, a Latin school, and a reference library with searchable propers, TLM history timeline, and liturgical glossary, all in side-by-side Latin and English.

Built for Catholics who attend the Traditional Latin Mass at FSSP, ICKSP, SSPX, and diocesan TLM parishes. Available for **iOS** (SwiftUI) and **Android** (Kotlin / Jetpack Compose) from a shared, byte-identical set of bundled JSON content.

---

## Features

### Missal

- **574 daily Propers** — complete Mass formularies (Introit, Collect, Epistle, Gradual, Gospel, Offertory, Secret, Communion, Postcommunion) drawn from 985 temporal and sanctoral proper entries, imported from the [DivinumOfficium](https://github.com/DivinumOfficium/divinum-officium) open-source database
- **Calendar engine** resolving the correct proper for any date from an authoritative pre-computed ordo covering every day from 2024 through 2050 (verified day-by-day for feasts, transfers, octaves, and privileged ferias), backed by Temporale (Easter-relative moveable feasts) and Sanctorale (fixed-date feast table)
- **Interleaved Mass view** weaving Ordinary and Propers together automatically in correct liturgical order: Preces, Introit, Kyrie, Gloria, Collect, Epistle, Gradual, Gospel, Credo, Offertory, Secret, Sanctus, Canon, Communion, Postcommunion, Last Gospel
- Proper sections visually distinguished with a red left border
- Toolbar displays today's feast name
- Complete Ordinary of the 1962 Missale Romanum (46 sections, including 15 proper Prefaces, requiem/Paschal variants, and the Leonine Prayers)
- Side-by-side Latin and English via BilingualLine component
- Support for 1962, 1955, and pre-1955 Missal rubrics

### Today Screen

- **Propers of the Day card** showing today's proper title with Epistle and Gospel scripture references, tap to read the full readings without scrolling through the Missal
- Dark walnut header with liturgical colour pip and seasonal context
- Daily psalm verse from the Vulgate with Douay-Rheims translation (30 curated verses, rotating by day of year)
- Penance card with three layers: obligatory fasting and abstinence, saint-specific penance, and 8 selectable optional voluntary penances
- Seasonal countdowns for Advent, Lent, and Easter
- First Friday, First Saturday, and Ember Day flags
- Devotion links: Divine Office, Stations of the Cross, Examination of Conscience, Morning Offering
- Rosary card with today's mystery set and last-prayed date
- Prayer rule progress card with daily completion tracking
- Saint card opening directly to followed saint's detail view with daily streak
- Schola card showing lesson mastery progress

### Prayers

- **90 traditional prayers** in Latin and English with decorative drop cap on the first line, including Night Prayers and the prayers after the Rosary, the texts said at Mass (Nicene Creed, prayers at the foot of the altar, Offertory, Last Gospel, Leonine Prayers, Asperges) and ten litanies (Saints, Loreto, Sacred Heart, Holy Name, Precious Blood, St. Joseph, Blessed Sacrament, Holy Ghost, Humility, Faithful Departed)
- **Personal Prayer Rule**: customizable morning, midday, and evening prayer schedule with daily checklist and progress ring
- **13 occasion categories**: Morning, Before Mass, During Mass, After Mass, Meals, Marian, Eucharistic, Before Confession, For the Departed, In Temptation, For Protection, Evening, Litanies
- **Sort toggle**: Custom order or alphabetical (A-Z)
- **Time-aware featured prayer**: Morning Offering (before noon), Salve Regina (noon to 6pm), Suscipe (after 6pm)
- All prayers respect the language mode setting (Latin only, English only, or both side-by-side)
- Prayers include: Sign of the Cross, Our Father, Hail Mary, Glory Be, Fatima Prayer, Salve Regina, Regina Caeli, Apostles' Creed, Confiteor, Gloria in Excelsis, Sanctus, Agnus Dei, Domine Non Sum Dignus, Morning Offering, Memorare, Act of Contrition, Anima Christi, Prayer Before a Crucifix, Tantum Ergo, St. Michael Prayer, Adoro Te Devote, Suscipe, Grace Before/After Meals, Miserere, Requiem Aeternam, Veni Creator Spiritus, Veni Sancte Spiritus, the Divine Praises, the Litany of Loreto, O Sacrum Convivium, and more

### Rosary

- **Interactive bead-by-bead flow** through 79 prayer steps
- Three traditional mystery sets: Joyful, Sorrowful, Glorious (plus Seasonal rotation)
- **Mystery title, English name, and fruit displayed persistently** throughout each decade in a highlighted band
- Daily mystery rotation following traditional custom with seasonal overrides (Joyful in Advent, Sorrowful in Lent)
- Opening prayers (Sign of Cross, Creed, Our Father, 3 Hail Marys for Faith Hope Charity, Glory Be) through 5 decades (Mystery announcement, meditation, Our Father, 10 Hail Marys, Glory Be, Fatima Prayer) to closing (Salve Regina, Sign of Cross)
- Decade progress dots and bead-in-decade dots
- Completion tracking with rosary-prayed date
- No Luminous Mysteries, faithful to pre-2002 tradition

### Stations of the Cross

- **Winding pilgrimage path** landing page with alternating left and right station cards
- **Color-coded mood markers**: red (death scenes), gold (Marian encounters), gray (tomb)
- Rounded card backgrounds with curved dashed connectors between stations
- Dark walnut header with cross and XIV Stationes
- 14 individual stations with: large Roman numeral, title (English and Latin), meditation text, Adoramus Te versicle and response with English translations, Pater Ave Gloria prompt, and Stabat Mater stanza
- Begin the Way button and direct station access
- Full navigation with back and next between stations

### Divine Office

- **All 8 canonical hours** of the 1962 Roman Breviary: Matutinum, Laudes, Prima, Tertia, Sexta, Nona, Vesperae, Completorium
- **Office of the Dead** (Officium Defunctorum): Vespers, Matins and Lauds as Divinum Officium prints them for the Breviary chosen in Settings, below the clock dial
- **Saturday Office of the Blessed Virgin Mary** with its proper seasonal forms
- **Canonical clock dial** with hours positioned at their traditional times; current hour glows
- English translations now cover the great majority of the Office (antiphons, lessons, responsories, hymns, collects), with side-by-side Latin and English for all part types: versicles and responses, psalms with individual verses, capitula, canticles, and Marian antiphons (Alma Redemptoris, Ave Regina, Regina Caeli, Salve Regina by season)
- Weekly psalter distributing the correct psalms and Old Testament canticles per day, with seasonal hymns and proper doxologies
- Intro block with red left accent stripe
- Dark walnut header with hour name, English translation, and traditional time

### Confession

- **Examination of Conscience** walking through the Ten Commandments with traditional self-examination questions for each commandment
- **Two guided confession paths** (Liber I and Liber II) with step-by-step numbered instructions, Latin phrases, titles, and body text
- Landing screen with direct access to examen or guided paths
- Deep-link from Today screen devotion section

### Latin School

- **10 progressive lessons** from vowels and pronunciation through reading the Vulgate
- **Progress ring header** with mastery count and lesson dot indicators
- **Daily Latin word** (Verbum Hodie) rotating from the flashcard pool
- **97 interactive flip-card flashcards** showing Latin front, tap to reveal English translation and phonetic pronunciation
- **Multiple-choice quizzes** (5 questions each) testing both Latin-to-English and English-to-Latin, with randomized choices, score tracking, and try-again option
- Visual lesson rows with Roman numeral circles, card counts, and mastery badges
- Mastery tracking per lesson with checkmark seal indicator
- Overall mastery count displayed on Learn tab and Today screen

### Cella: Your Daily Prayer

- **One plain list for each day**: your prayers, devotions, practices and readings, arranged by time of day or by kind, with a circle to tick
- **Customize** chooses what is shown: devotions, practices, the daily readings (the Mass's Epistle and Gospel), the saint and the psalm of the day, the Liturgical Year, the *Imitation of Christ*, the homily from Matins, and notes
- **Spiritualities** to follow, each with its devotions, practices and feasts: Carmelite, Benedictine, Dominican, Franciscan, Ignatian, Salesian
- **Novenas and chaplets step by step**: the Holy Face novena, chaplet and litany, and the prayers of the library
- **Library**, in English, Spanish and French: the Holy Bible, 73 books beside the Clementine Vulgate (Douay-Rheims, Torres Amat, Fillion); the *Imitation of Christ* beside the Latin; and Dom Guéranger's *Liturgical Year*. `scripts/library/check_library.py` checks that nothing is missing in any language
- **On the home page**: a row that opens the Bible where you left it, and a daily quote chosen in Settings (a psalm, the day's Gospel, the *Imitation*, the saints, your own words, or none)

### Reference Library

- **Liber**, at the foot of the Schola tab (the link at the top goes to it), with four sections: References, Propers, History, and Glossary
- **42 reference articles across 7 categories** covering Catholic doctrine, sacraments, devotional practice, and tradition
- **Propers search**: full-text search across the Mass proper formularies by saint name, date, or scripture reference
- **TLM History timeline**: 20 key events from the Last Supper (33 AD) through present day
- **Liturgical Glossary**: 25 essential terms with Latin, English, and definitions
- Detail view with dark walnut header, drop cap summary, History Practice Notes sections, and scripture block with Latin and English

### Saints

- **11 patron saints** with detailed daily practice schedules and saint-specific prayers in Latin and English
- **Interactive daily checklist** with tappable checkboxes for each practice, progress ring showing completion
- Follow or unfollow a saint with daily streak tracking (resets if a day is skipped)
- Quote block, charism description, and three practice periods: Morning, Throughout Day, Evening
- Completing all daily practices bumps the streak counter
- Streak counter with gold dots in header
- Saint-specific penance displayed on Today screen when following
- Saint card on Today screen opens directly to followed saint's detail view

### App Experience

- **Splash screen** on each launch with dark walnut background, animated gold monstrance icon, app title, and Ad altare Dei subtitle
- **Three-page swipeable onboarding** for first-time users: Welcome (monstrance icon and 4 value props), Tradition First (5 commitments), Everything You Need (8 feature rows)
- **Three display themes**: Parchment (warm vellum background), Clean White (modern white with walnut tab bar), Dark (deep walnut for low light), applied instantly across all screens
- **Adjustable text size** via continuous slider (0.8x to 1.4x range, default 1.15x) with live preview
- **Language mode**: Latin only, English only, or side-by-side bilingual, affecting Missal, Prayers, and Divine Office
- **Feedback option** in Settings for reporting issues or suggesting features
- Five-tab navigation: Hodie (Today), Missa (Missal), Oratio (Prayers), Schola (Learn, with the reference library), Cella (your daily prayer)

---

## Technical Details

### Architecture

Two native apps share one set of bundled JSON content (kept byte-identical
between platforms):

- **iOS** — SwiftUI with `@Observable`, `@AppStorage`, `@State`, `@Environment`
  patterns; **iOS 17.0+** deployment target; **XcodeGen** (`project.yml`) for
  Xcode project generation; bundle ID `app.introibo.Introibo`
- **Android** — Kotlin with **Jetpack Compose** (Material 3, Navigation
  Compose), kotlinx.serialization, DataStore for preferences, WorkManager for
  notifications; **minSdk 26 / targetSdk 35**; application ID
  `com.lampstandhq.introibo`

### Data Layer

- **ContentStore** singleton (`@Observable`) loading 28 bundled JSON files on
  first access, including: prayers, reference, saints, courses, missal,
  mysteries, rosary_prayers, stations, hours, marian_antiphons,
  confession_examen, confession_guides, the Mass propers
  (`missal_tempora` / `missal_sanctoral`), the Office propers
  (`temporal_propers` / `sanctoral_propers`), the commune and inheritance
  tables (`commune_office`, `saint_commune`, `saint_office_inherit`), the
  pre-computed calendar (`ordo`, `ordo_names_en`), the weekly psalter
  (`psalter`, `psalter_weekly`), seasonal hymns, and canon variants
- **LiturgicalContext** engine computing full liturgical date info for any date: season, colour, feria, Marian antiphon, Rosary mystery, penance obligations, proper slug
- **Computus** algorithm (Anonymous Gregorian) for Easter date calculation
- **ProperCalendar** resolving any date to a proper slug via the pre-computed ordo, backed by Temporale (Easter-relative offsets) and Sanctorale (fixed-date feast table)
- **UserProgress** facade over UserDefaults (iOS) / DataStore (Android) for saints streaks, rosary history, lesson mastery, all local with no sync
- Parity between platforms is guarded by a golden-fixture test on the Android side and shared JSON golden files (`*_golden.json`)

### Design System

- **Palette**: 9 raw colour tokens (parchment, ink, sepia, muted, sanctuaryRed, goldLeaf, walnut, walnutHi, ivory) with 5 semantic theme-aware computed properties (pageBackground, primaryText, secondaryText, tertiaryText, frameLine)
- **Typography**: 10 font scales using system serif stack (Playfair Display, EB Garamond, Cormorant Garamond when bundled), body fonts scaled by user preference via `FontSizeScale`
- **BilingualLine**: reusable component rendering Latin and English text based on language mode, with automatic HTML tag stripping (br to newline, regex for all other tags)
- **SmallLabelStyle**: ubiquitous modifier for uppercase italic tracked labels

### CI/CD

- **GitHub Actions** workflow on `macos-15` runner
- Builds on push to `main` and `claude/**` branches
- Simulator build for compilation verification on all pushes
- **Fastlane** `beta` lane for TestFlight deployment on main and claude/* branch pushes
- App Store Connect API key authentication via `-authenticationKeyPath` flags
- Automatic code signing with team ID from secrets

### Content Sources

- Mass Propers imported from [DivinumOfficium](https://github.com/DivinumOfficium/divinum-officium) via `scripts/import_propers.py` (and the commune helpers `import_commune.py` / `import_mass_commune.py` / `build_communes.py`)
- Divine Office texts imported and assembled via `scripts/import_do.py` and the `gen_ordo_*.py` pipeline, then QA'd against DivinumOfficium with `scripts/qa_ordo_vs_divinumofficium.py` and `scripts/qa_office_month.py`
- The 2024–2050 calendar is generated by the `gen_ordo_*` / `fix_ordo_1962_calendar.py` scripts and English-titled via `translate_ordo_names.py`
- All other liturgical content authored from the 1962 Missale Romanum, Roman Breviary, and traditional prayer books
- All texts are public domain (pre-copyright liturgical sources)

---

## Building

### iOS

Prerequisites: macOS with **Xcode 15+** (Xcode 26 recommended) and **XcodeGen**
(`brew install xcodegen`).

```sh
xcodegen generate
open Introibo.xcodeproj
```

Build target: iOS 17.0+. No code signing required for local simulator builds.

### Android

Prerequisites: **JDK 17** and the Android SDK (API 35). From the `android/`
directory:

```sh
cd android
./gradlew assembleDebug      # build the debug APK
./gradlew test               # run the JVM golden-fixture parity tests
```

### CI Deployment

Push to `main` or `claude/*` triggers the GitHub Actions workflow which:
1. Selects the latest available Xcode
2. Generates the Xcode project via XcodeGen
3. Builds for simulator (compilation check)
4. Archives and uploads to TestFlight via Fastlane

Required GitHub Secrets: `ASC_KEY_ID`, `ASC_ISSUER_ID`, `ASC_KEY_P8`, `APPLE_TEAM_ID`

---

## Project Layout

```
Introibo/
  IntroiboApp.swift              App entry point, onboarding gate, splash screen
  ContentView.swift              5-tab TabView with theme-aware tab bar
  Data/                          Models and ContentStore
    ContentStore.swift            Singleton loading 28 JSON bundles
    MassProper.swift              Proper formulary model
    MissalSection.swift           Ordinary section model
    Prayer.swift                  Prayer model and String.strippingEm
    DailyPrayer.swift             Time and season-aware prayer rotation
    DailyPsalm.swift              30 rotating psalm verses
    OptionalPenance.swift         8 voluntary penances
    Schola.swift, Hour.swift, Saint.swift, Station.swift, etc.
  Design/                        Design system
    Palette.swift                 Colour tokens and semantic theme colours
    Typography.swift              Font scales and SmallLabelStyle
    BilingualText.swift           Latin and English renderer
    PageFrame.swift               Gold hairline and paper grain
  Liturgical/                    Calendar engine
    LiturgicalContext.swift       Season, colour, feria, penance, mystery
    Computus.swift                Easter date algorithm
    ProperCalendar.swift          Date to proper slug resolver
  Resources/                     Bundled JSON content (28 loaded + golden fixtures)
    missal_tempora.json           Temporal Mass propers (498 entries)
    missal_sanctoral.json         Sanctoral Mass propers (487 entries)
    temporal_propers.json         Temporal Office propers
    sanctoral_propers.json        Sanctoral Office propers
    ordo.json                     Pre-computed 1962 calendar, 2024–2050
    ordo_names_en.json            English feast names for the ordo
    missal.json                   46 Ordinary sections (incl. 15 prefaces)
    prayers.json                  67 traditional prayers
    hours.json                    8 canonical hours + Office of the Dead (its name and introduction)
    office_dead.json (+ _es, _fr) the Office of the Dead in each book, from Divinum Officium
    psalter.json, psalter_weekly.json, hymns_seasonal.json, canon_variants.json
    commune_office.json, saint_commune.json, saint_office_inherit.json
    mysteries.json, rosary_prayers.json, stations.json, saints.json,
    schola.json, reference.json, marian_antiphons.json,
    confession_examen.json, confession_guides.json
    *_golden.json                 Parity golden fixtures (link/search)
  Screens/                       All UI views
    SplashView.swift              Launch screen
    OnboardingView.swift          3-page first-run flow
    Today/                        TodayView, SettingsView, OptionalPenanceSheet
    Missal/                       MissalView (interleaved), ProperView
    Prayers/                      PrayersView, PrayerDetailView
    Rosary/                       RosaryView, RosaryFlowView
    Stations/                     StationsView (winding path and prayer)
    Office/                       OfficeView (clock dial), HourView
    Confession/                   ConfessionView, ExamenView, GuideReaderView
    Learn/                        ScholaView (hub), ScholaLessonView, ScholaExerciseView, ScholaUI
    Reference/                    ReferenceView, ReferenceDetailView
    Saints/                       SaintsView, SaintDetailView
  Storage/                       Settings and UserProgress
    Settings.swift                MissalRite, PenanceDiscipline, AppTheme,
                                  LanguageMode, FontSizeScale, SettingsKey
    UserProgress.swift            Saints streaks, rosary history, lesson mastery
  Assets.xcassets/               App icons (18 sizes)

android/                         Android app (Kotlin / Jetpack Compose)
  app/src/main/                   Sources, bundled JSON assets, launcher icons
  app/src/test/                   JVM golden-fixture parity tests
  app/build.gradle.kts            Module build config (versionName, deps)

prototype/                       HTML/JS reference prototype the apps port from
docs/
  index.html                     Marketing landing page

introibo App Store style/        Store screenshots: raw captures, the generator, the output
                                  for both stores (see its README to remake the set)

scripts/                         Content import, calendar generation, QA, tooling
  import_propers.py               DivinumOfficium → Mass propers
  import_do.py                    DivinumOfficium → Divine Office
  gen_ordo_*.py / fix_ordo_*.py   1962 calendar (ordo) generation
  qa_ordo_vs_divinumofficium.py   Calendar QA against DivinumOfficium

project.yml                      XcodeGen specification
fastlane/Fastfile                TestFlight deployment lane
.github/workflows/ios-build.yml  CI pipeline
```

---

*Ad majorem Dei gloriam.*
