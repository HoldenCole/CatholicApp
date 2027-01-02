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

- **Cella, a tab for your own daily prayer.** One plain list of the day's
  prayers, devotions, practices and readings, by time of day or by kind.
  Choose a spirituality (Carmelite, Benedictine, Dominican, Franciscan,
  Ignatian, Salesian) and follow what it recommends; pray a novena or a
  chaplet step by step; keep notes. Customize decides what is shown.
  Its pages have the look of the other tabs (the dark band of Hodie, small
  capitals between gold rules, the red button of the Rosary), and short
  prayers and lists fill the screen. In the novena of the Holy Face the
  opening words of each point stand in the paragraph, as in the book.
- **A library:** the Holy Bible, the *Imitation of Christ* and Dom
  Guéranger's *Liturgical Year*, each in English, Spanish and French, the
  first two with the Latin beside them. The Bible is the Douay-Rheims in
  English, Torres Amat in Spanish and Fillion in French, verse for verse
  with the Clementine Vulgate, and also opens from the home page.
  The Spanish and French texts were proofread: cut words, wrong endings
  and missing accents corrected in the Bible, the *Imitation*, the
  devotions and the Latin course.
  The English *Liturgical Year* was checked against a second scan: misread
  words, stray marks and lost quotation marks corrected, and openings cut
  off at a page break put back.
- **The quote on the home page** is chosen in Settings: a psalm, the day's
  Gospel, the *Imitation*, the saints, your own words, or none.
- **The Holy Face devotions:** litany, chaplet and novena. **Four more
  saints:** John of the Cross, Dominic, Francis of Assisi and Ignatius.
- **St. Thérèse and St. Teresa in their own words.** The Act of Oblation is
  now complete (it was two sentences, with words that were not hers), the "Prayer of
  Confidence" is named as a part of it, and St. Teresa's self-offering is
  her own poem. The novena and litany of the Holy Face follow the wording of
  their source, and the Brown Scapular page tells the conditions of the
  Sabbatine privilege apart from the first promise.
  On Android the quote and prayers of a saint no longer sit on a pink block,
  nor do the opening words of the Hours, the confession guide and the examen.
- **Liber is now in the Schola tab**, at the foot of the page; "Liber" at
  the top of the page goes to it.
- **The second prayers at Mass.** The commemorations now follow the Collect,
  the Secret and the Postcommunion, in the 1962, 1955 and pre-1955 books and in
  the three languages; before 1955 also the prayers of the season. About ninety
  prayers of the Saints that stopped without their ending have it again.
- **The last Gospel before 1955.** When a Sunday, a weekday of Lent, a vigil or
  certain feasts are commemorated, their Gospel is read at the end of Mass in
  place of the Prologue of St. John, as the Missal of that time directs, in the
  three languages. 1955 and 1962 always have the Prologue.
- **The calendar** names the weeks through the year as the 1962 books do,
  after Epiphany and after Pentecost, no longer "Ordinary Time".
- **The colour of the day** follows the rubrics on every day of the three
  calendars. Most days after Epiphany and after Pentecost showed white or
  red instead of green, and a number of feasts and vigils had the wrong
  colour (the Precious Blood, the Beheading of St. John, the Vigil of the
  Assumption, Maundy Thursday and others). The 8th of January is no longer
  marked as an octave.
- **The older calendars (1955 and before 1955)** give the Mass and the Office
  the same day. The Mass had the wrong day on 341 days in 1955 and on 219
  before 1955 (2024 to 2030): saints over the weekday, lost or abolished
  octaves and vigils, saints on Sundays of November, moved feasts. The 1955
  Office keeps the Seven Sorrows on the Friday of Passion week.
- **The older books, finished off.** The Creed is said on every Sunday. The
  Seven Sorrows in Passion week has its white vestments, Gloria, Creed and
  preface. Before 1955, a Sunday that gives way to a feast is commemorated on the
  first free day of the week, and the Office commemorates on the greater feasts
  exactly what the Breviary's rubrics say.
- **Holy Week, whole, in all three books.** Palm Sunday has the blessing of palms
  and the procession; Maundy Thursday the washing of the feet, the procession to
  the altar of repose and the stripping of the altars; Good Friday the Solemn
  Prayers, the adoration of the Cross and Holy Communion (before 1955 the Mass of
  the Presanctified); the Easter Vigil the new fire, the candle, the Exsultet, the
  lessons or the twelve prophecies, the litany, the font and the baptismal
  promises. Before 1955 also the prophecies and font of the Vigil of Pentecost. A
  list at the top of the Missal goes to each part. The pre-1955 Easter Vigil has its
  prayers at the foot of the altar and its last Gospel again. In Latin with
  English, Spanish and French.
- **The blessing of candles and of ashes**, in all three books: on 2 February the
  five prayers, the giving out of the candles and the procession; on Ash Wednesday
  the blessing and the imposition of the ashes, with what is sung. They stand
  before the Mass of the day, with the same list at the top, and follow each
  book's own rules. In Latin with English, Spanish and French.
- **The Preface names the day**, in all three books: "in the Annunciation", "on
  this night" at the Easter Vigil, "this day" in Pentecost week, and so on.
- **Every Mass was checked against Divinum Officium**, in all three calendars.
  In 1962: no Advent preface (the Trinity on Sundays, the common preface on
  weekdays), the common preface at Corpus Christi, the weekday's own Mass on
  the Friday of Passion week, the Sunday's Mass on Wednesdays in the second
  week after the octave of Easter (St. Joseph's was shown) and on weekdays of
  the sixteenth week after Pentecost (an Ember Mass was shown), the Alleluia
  for saints kept in Eastertide, the Prayer over the People on two days of
  Lent, and six days between 2033 and 2050 that had another Mass.
- **Epistle and Gospel references** filled in for 386 Masses.
- **Advent** began a week late in years when Christmas falls on a Sunday
  (2033, 2039, 2044, 2050).
- **On iPhone, ticks and streaks** went by the UTC day, so an evening in
  the Americas counted as the next day.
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
