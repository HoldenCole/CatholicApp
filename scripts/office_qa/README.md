# Office QA — the Divine Office against Divinum Officium

The app assembles every hour from Divinum Officium's own data and rules
(`OfficeRubrics.kt` / `OfficeRubrics.swift`, mirroring DO's Perl routine
by routine), and this directory holds the tooling that keeps it exactly
in step with DO for a whole liturgical year, in all three rites.

## Data pipeline (DO checkout → app assets)

`dodump.pl` runs inside a divinum-officium checkout (`DO_ROOT`) and dumps
DO's resolved data as JSON, one mode at a time:

    perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" rules   > dorules_1962.json
    perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" psalt   > dopsalt_1962.json   # DO_DOW=6 for the Saturday forms
    perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" ants    > doants_1962.json
    perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" commune > docommune_1962.json
    perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" propers > dopropers_1962.json
    perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" ordo 2024-01-01 2030-12-31 > doordo_1962.json
    perl scripts/office_qa/dodump.pl "Reduced - 1955" mass 2024-01-01 2030-12-31 > mass_1955.json   # the Mass's day, for scripts/build_ordo_older.py

(the versions: `Rubrics 1960 - 1960`, `Reduced - 1955`, `Divino Afflatu - 1954`).
`build_office_psalterium.py` turns the dumps into the bundled assets,
written byte-identically to `Introibo/Resources/` and
`android/app/src/main/assets/`:

    office_rules.json          rank line, commune and Rule of every office file, per rite
    office_psalterium.json     the Psalterium (psalm lists, antiphons, capitula, hymns,
                               versicles, responsories, prayers, preces, suffrages, the Litany)
    office_ants.json           DO antiphon lists of the legacy propers
    office_commune.json        the Commons
    office_propers_<rite>.json every Sancti/Tempora file as DO resolves it for the rite
                               (with @MM-DD / @dowN / @pasch variants where DO's conditionals differ)
    office_ordo_<rite>.json    DO's precedence per date: the winner, its rank, the Vespers
                               concurrence, the commemoration lists, hymn shifts, ...

Then `seven_sorrows_1955.py` and `commemorations_older.py --write` put right the
days where the older books' own rubrics differ from Divinum Officium's list.

## Differential QA

`do_extract.py` renders DO's HTML for every hour of a date range and
reduces it to sections (`doqa/<rite>/<date>/<hour>.json`); the Kotlin
`OfficeJsonDump` test dumps the app's assembled hours the same way; and
`compare.py` checks them feature by feature (psalms, antiphons, hymn,
capitulum, versicles, short responsory, collects, lessons, the Marian
antiphon, the preces):

    cd android && OFFICE_JSON_DIR=/tmp/appqa OFFICE_JSON_START=2025-11-30 OFFICE_JSON_END=2026-11-28 \
      gradle :app:testDebugUnitTest --tests '*OfficeJsonDump*' --rerun
    python3 scripts/office_qa/compare.py --app /tmp/appqa --do /tmp/doqa --rites 1962,1955,pre1955 --report report.txt

Zero flags in every rite is the bar.

`compare_text.py` compares the WHOLE text instead — every line a user reads,
the app's parts flattened the way the hour views render them (the antiphon
before and after its psalms, ℣./℟. pairs, hymn stanzas) against DO's lines,
aligned with difflib and classified, so systematic omissions (a Glória Patri,
an Orémus, the invitatory inside the Venite) stand out over the year:

    python3 scripts/office_qa/compare_text.py --app /tmp/esdump --do /tmp/doqa --rites 1962 --step 4
    python3 scripts/office_qa/compare_text.py --app /tmp/esdump --do /tmp/doqa --show 1962:2025-11-30:prima

The fixed frame of the hours (`OfficeFrame.kt` / `OfficeFrame.swift`: the
Pater/Ave/Credo of the older books, the opening's Sicut erat and Allelúja,
Glória Patri after the psalms, the invitatory woven into the Venite, Deo
grátias after the capitulum, the short responsory said whole, Orémus and the
conclusion around the collects, DO's absolution and blessings, the ends of
the hours) was written from its report. `build_office_conclusions.py` reads
the collect → conclusion pairs DO printed over the year into
`office_conclusions.json` (both asset copies), which the frame looks up
(the propers carry the collects without DO's `$Per Dominum` markers). `compare.py --golden DIR` also
writes the DO side as `<rite>.json.gz`, which
`android/app/src/test/resources/office_golden/` carries: the
`OfficeDivinumOfficiumGoldenTest` unit test re-derives the app's side for
every hour of the year and fails on any difference, so the comparison
runs with the ordinary test suite.

`compare.py` also checks each antiphon's last three words (a Paschal
alleluia sits at the end, where the five-word key cannot see it) and every
hour's short responsory whole: its lines from ℟.br. to the third ℟. (the
℣. without an alleluia in Paschaltide, the Glória Patri or none in
Passiontide) and the ℣./℟. after it (Prime's Exsúrge, Compline's Custódi
nos). The golden carries both (`ae`, `sr`) and the Kotlin test checks them.
`do_extract.py` keeps the lines DO prints inside a cell before the
section's title (the "Jube, domne" and blessing before each Matins lesson)
as a section of their own; extractions made before December 2026 lack them.
`compare_text.py` draws a heading with its title (the commemorated office),
rubrics, chapter and reading references and intoned antiphons as the views
do, and reads the responsory fields under the dump's names (v1, r1, v2, r2).

After the frame and the vernacular overlay, `OfficeFinish.kt` /
`OfficeFinish.swift` make the last corrections that need the reader's
language: DO's "_" lines, empty antiphon parts, "$ant" in the Epiphany's
Psalm 94, Vexilla Regis' seasonal line, the kneeling rubrics of Ave maris
stella, Veni Creátor and the Te Deum, "Jube, Dómine" under the 1960
rubrics, Compline's Custódi nos in Paschaltide and the Easter octave, and the
Paschal alleluia of every antiphon. `OfficeLines` pairs a hymn's stanzas
and a responsory's lines for the views by their ℟./℣. marks.

The golden holds two liturgical years (Advent 2025 to Advent 2027, from the
Divinum Officium checkout of 23 November 2026): `compare.py --golden` was
run once per year and the two `<rite>.json.gz` merged by date. A new year
catches what the last one could not, since each feast falls on a different
weekday: the 2026-27 year found the Conversion of St Paul off a Sunday (a
pseudo-commune chained two deep, 01-25r ex 01-25 ex 06-30 ex C1), the Chair
of St Peter on a Lenten feria (the carried commemoration of St Paul is not
counted under the 1960 rule), and DO's newer 1955 Christmastide versicles.
The test's `KNOWN` set lists the few hours it leaves out, each with its
reason (DO's own page broken, or a follow-up in the older books).

## Matins lessons

The lessons of Matins and their responsories are not re-derived by rule:
the apps read what Divinum Officium itself prints for the day.
`do_lessons_extract.py` renders DO's Matins for every date of 2024-2030 in
the three books, Latin beside English and beside Spanish, and keeps each
"Lectio N" section (the 1960 books' Latin is taken with the j of DO's own
files, as the apps spell every book; the script patches the checkout's
`spell_var` once to allow it). `build_office_lessons.py` splits each
section into the lesson and its responsory and writes, byte-identically to
both apps:

    office_lessons.json     {"texts": [{lat, eng, ref?}], "days": {rite: {date: [[lesson, responsory], ...]}}}
    office_lessons_es.json  the Spanish of every text, index for index

    python3 scripts/office_qa/do_lessons_extract.py --do $DO_ROOT --out /tmp/dolessons --start 2024-01-01 --end 2030-12-31
    python3 scripts/office_qa/build_office_lessons.py --src /tmp/dolessons

`ContentStore.hourForDate` (both platforms, `applyDoLessons`) sets every
lesson and responsory slot from the day's row after the older layering,
drops a responsory DO does not print (the Te Deum follows), and adds one DO
prints where the hour has no slot (Tenebrae). So the Scripture occurrens
(the month-week books of August-November, the Nativity and Epiphany weeks),
the Commons' homilies, the 1960 contractions, transferred Sunday lessons
and the ninth lesson of a commemorated office are all DO's own choice. A
lesson DO prints as a bare rubric or not at all (a gap in its own files, a
handful of days in the 1955 books) keeps the app's layered text; dates
outside the table fall back to the layering (`lessons1960`, `monthdayKey`,
the Common variants), which is why that code remains.

The four lessons DO's Spanish column lacks are translated by hand in
`spanish-translation/office_lessons_fixes_es.json` (Latin -> Spanish); the
builder lists any others in `office_lessons_missing_es.json` beside it.

`MatinsDoLessonsTest` checks every day of the table in every book: the hour
has exactly DO's lessons, each with DO's text, and a responsory exactly
where DO prints one. `compare_lessons.py` compares the first words of every
lesson and responsory with a DO year dump (`do_extract.py`):

    python3 scripts/office_qa/compare_lessons.py --app /tmp/appqa --do /tmp/doqa --rites 1962,1955,pre1955

Before the table it counted a wrong lesson or responsory on 77 days of the
year in the 1960 books, 216 in the 1955 books and 261 in the pre-1955
books (the template's filler homily on saints' days "vide Commune", the
Common's responsories where the Scripture's are said, Genesis 1 from
mid-August to Advent); it now reports only its own first-word artifacts.

## The Monastic Breviary (1963)

Settings → Divine Office offers the Breviarium Monasticum of 1963 beside the
Roman Breviary. It is not re-derived by rule: like the Matins lessons above,
the apps show what Divinum Officium itself prints ("Monastic - 1963"), hour
by hour, for every date from late November 2026 through 2030 (the end of the
Roman tables); outside those dates the Roman Office stands.

    python3 scripts/office_qa/do_monastic_extract.py --do $DO_ROOT --out /tmp/m63 --start 2026-11-25 --end 2030-12-31
    python3 scripts/office_qa/build_office_monastic.py --src /tmp/m63 [--todo DIR] [--report FILE]

The extractor renders each hour three times (Latin beside English, Spanish
and French; DO_KEEP_J as for the lessons) and keeps every line a reader
sees. The builder cuts each hour into the parts the Office views already draw
(heading, antiphon, psalm, canticle, hymn, versicle, reading, responsory,
short responsory, collect, Pater noster, and "text" and "rubric", drawn by
both platforms), with Latin labels, and writes, de-duplicated,
byte-identically to both apps:

    office_monastic.json     {"texts": [[lat, en]], "parts": [...], "hours": [[part]], "days": {date: [hour × 8]}}
    office_monastic_es.json  the Spanish of every text, index for index
    office_monastic_fr.json  the French, likewise

The vernacular of a text is, in order: a hand translation
(`<language>-translation/office_monastic_fixes_<code>.json`, English in
`scripts/office_monastic_fixes_en.json`, Latin → text); for Spanish and
French, the translation the apps already give the same Latin (the psalter of
Torres Amat and Fillion, the Roman Office's texts, the lesson tables), so the
two Offices word a psalm or hymn alike; for the Rule of St Benedict read at
Prime in French, Cluny's translation of 1689 (`french-translation/regula_fixes_fr.json`,
cut to DO's daily portions); then DO's own column, never DO's fallbacks (a
line left in Latin, or English in the Spanish or French column). `--todo`
lists what is still untranslated, with its context. `MonasticOffice`
(Kotlin, Swift) turns the table into the day's `Hour`; `MonasticOfficeTest`
checks every hour of sample days in every language.

DO prints the "Jube, domne" and blessing before each Matins lesson in the
same cell as the lesson, ahead of its title; the extractor keeps such lines
as a section of their own (they were dropped before December 2026), and
reads a red rubric line with a black word inside ("Pater Noster dicitur
secreto usque ad *Et ne nos*…", "secunda *Domine, exaudi* omittitur") as a
rubric; the builder cuts a Pater noster from the text that follows it in the
same run (Compline's Confíteor, the older books' Ave María). The table was
re-rendered and rebuilt with these in December 2026.

## The Office of the Dead

The Officium Defunctorum opened below the Office dial is Divinum Officium's
votive office (Commune C9) in the book of the reader's Office form: the
Monastic Breviary's when that is chosen in Settings, else the Roman book of
the Missal rite (1960, 1955, Divino Afflatu). Vespers, Matins and Lauds are
shown on one page, in that order, each line as DO prints it, rubrics
included; DO's "Incipit {omittitur}" / "Hymnus {omittitur}" markers (what the
book leaves out) are not drawn.

    python3 scripts/office_qa/do_dead_extract.py --do $DO_ROOT --out /tmp/dead
    python3 scripts/office_qa/build_office_dead.py --src /tmp/dead [--todo DIR] [--report FILE]
    python3 scripts/office_qa/compare_dead.py --src /tmp/dead     # line by line against DO: 0 differing

The extractor renders the three hours of each book Latin beside English,
Spanish and French on a Monday per annum (2027-01-18), and Matins also on the
Tuesday and Wednesday: where Matins has a single nocturn (1955) DO says the
1st on Sunday, Monday and Thursday, the 2nd on Tuesday and Friday, the 3rd on
Wednesday and Saturday. The other books print the same office every day (DO's
Saturday Divino Afflatu Matins takes its lessons from the day's Scripture, an
artefact the Monday render avoids). The builder reuses the Monastic cutting
and writes, byte-identically to both apps:

    office_dead.json     {"texts", "parts", "hours", "books": {"1962"|"1955"|"pre1955"|"monastic": [vesperae, matutinum, laudes]},
                          "nocturns": {"1955": [Matins with the 1st, 2nd, 3rd nocturn]}}
    office_dead_es.json  the Spanish of every text, index for index
    office_dead_fr.json  the French, likewise

The vernacular of a text is a hand fix (`office_dead_fixes_<code>.json`, none
needed so far), else DO's own column, else the apps' translation of the same
Latin (one French "℟. Amen."). The versicles DO prints straight after the
older books' Psalm 129/145 among the preces are cut as versicles, not psalm
verses. `DeadOffice` (Kotlin, Swift) turns a book into the `Hour`
(`ContentStore.officeOfTheDead`, `hourForToday`/`hourForDate` for the
"office-of-the-dead" slug); the hours.json entry keeps only the name, glyph
and introduction. Search and the link graph index the 1962 book; an anchored
link opens the reader's book at the same part (`DeadOffice.anchor`).
`DeadOfficeTest` pins each book's structure: the Lauds psalms (50, 64, 62,
Ezechias, 150), no "Dómine, lábia" or "Deus, in adjutórium", the invitatory
woven into the Venite as DO prints it, Psalms 129/145 after the canticles in
Divino Afflatu only, the 1955 nocturn of each weekday, DO's own antiphon
repeats (whole after an intoned incipit), and whole Spanish and French
columns. `OFFICE_JSON_DEAD=1` adds the office to both apps' dumps for the
parity diff. All Souls is not this votive office; it has its own pages
(below).

## All Souls

The Commemoration of All the Faithful Departed is the Office of the Dead with
its own Matins lessons (Job; St Augustine, *De cura pro mortuis*; 1
Corinthians 15) and Libera me, its own little hours and Compline, and DO's own
rules for its days. For those hours the apps show DO's page, like the
Monastic Breviary, instead of assembling them:

    python3 scripts/office_qa/do_allsouls_extract.py --do $DO_ROOT --out /tmp/allsouls [--years 2025-2035]
    python3 scripts/office_qa/build_office_allsouls.py --src /tmp/allsouls [--report FILE]
    python3 scripts/office_qa/compare_allsouls.py --src /tmp/allsouls      # line by line against DO: 0 differing

The extractor renders every hour of 1, 2 and 3 November of each year in the
four books, Latin beside English, Spanish and French (DO's red
"Conclusio specialis" read as a rubric). The builder takes, per book and
year, every hour of the day whose Matins is of the Dead (the 2nd, or the 3rd
when the 2nd is a Sunday: 2025, 2031) and any hour of the day before that DO
prints as of the Dead (its "Conclusio specialis"); that is only Divino
Afflatu's Compline of the Dead (Psalms 122, 141, 142) on the evening of the
1st. DO's evening of the 1st is otherwise All Saints' Vespers and Compline
alone in every book, so those stay assembled. The 2nd's Vespers and Compline
are DO's too: those of the Dead in 1960 and in the Monastic Breviary (those
of the Sunday when the 3rd is one, as in 2030), those of the following day in
1955 and Divino Afflatu. The vernacular is DO's column exactly as DO prints it, its own
fallbacks included (a line left in Latin, or in English in the French
column), and "" where DO prints nothing beside a Latin line, so the page is
DO's page in every language; lessons that open with a title before their
reference keep that order.

    office_allsouls.json     {"texts", "parts", "hours", "days": {book: {"yyyy-mm-dd": {hour: index}}}}
    office_allsouls_es.json  the Spanish of every text, index for index
    office_allsouls_fr.json  the French, likewise

`AllSoulsOffice` (Kotlin, Swift) serves those hours: `hourForDate` (every
screen and the dumps) takes DO's page first for the Roman books,
`monasticHourForDate` for the Monastic one (also outside the Monastic table,
2026 and 2031); every other day and hour is assembled as before. The bundle
covers 2025–2035. `compare_allsouls.py` expands each hour as
`MonasticOffice.render` draws it (the reader's language, else English, else
Latin) and compares it with DO's column; `AllSoulsOfficeTest` pins the days
and the shape (Réquiem for the Glória Patri, no opening versicles, the
invitatory woven, no absolution or blessings, the preces before Dómine,
exáudi, the martyrology notice, the evening's office per book). The golden
test and `MatinsDoLessonsTest` skip those hours, which are no assembly.

`build_office_monastic.align` keeps the lines a translation adds before its
first aligned line (the martyrology's date line, a lesson's title) and gives
lines that follow a rubric to the next line (the Credo after "Credo dicitur
secreto…"); the Monastic table was rebuilt with it and gained those lines
(none lost).

## Hymn doxologies

In the older books (not under the 1960 rubrics) the hymns DO marks with
"*" before their last stanza take the doxology of the feast or season:
Christmastide and feasts of Our Lady ("Jesu, tibi sit glória, Qui natus es
de Vírgine"), the Epiphany, Paschaltide, the Ascension, Pentecost, Corpus
Christi, the Sacred Heart. `build_office_doxologies.py --do $DO_ROOT`
writes `office_doxologies.json` (the marked hymns by their first two
lines, and Psalterium/Doxologies.txt in Latin, English and Spanish);
`OfficeRubrics.doxology` ports DO's choice (hymni.pl) and
`ContentStore.applyDoxology` swaps the stanza after the Spanish overlay,
on both platforms. Over the year the last stanza of every hymn now agrees
with DO but for five hymns where DO's own output is at fault or carries a
commemoration the apps do not see.

## Spanish

DO separates a hymn's stanzas with a "_" line; the builders write it as a
blank line (`clean_marks`), the line the views split stanzas on.
`build_office_spanish.py [--lang fr] --clean-only` applies that to the
outputs already built, without DO's dumps, and copies them to both apps.
The frame's own texts (the Glória Patri of a responsory, a collect's
conclusion, ℟. Amen, ℟. Deo grátias) take the overlay's vernacular
(`OfficeFrame.vernacular`), since the parts they end may already carry it.

`scripts/build_office_spanish.py` gathers the Spanish the app already
carries for the same Latin texts into `spanish-translation/office_texts_es.json`
(normalised Latin → Spanish); both apps apply it to every text of an
assembled hour. Texts without an entry keep their English.

Its second source is Divinum Officium's own Spanish column: `dodump.pl`
takes `DO_LANG2=Espanol` and dumps the Psalterium, the Commons and the
propers with Spanish beside the Latin (`--do-es DIR`); the builder pairs
them section by section and line by line, matching the same Latin across
editions with a fuzzy key (no marks, accents, punctuation or asterisks).
Entries are also stored under the key the apps compute at render time
(DO's `v.`/`r.` markers dropped, `V.`/`R.` as ℣./℟., a ℣./℟. pair split
in two), and the Latin the rubrics engine carries in code (the preces,
the Pater noster) is looked up too. `spanish-translation/office_texts_fixes_es.json`
holds hand corrections to texts only DO's column supplies (exact key →
Spanish), applied last.

## French

French is ported from Divinum Officium's French column by the same
builder: `build_office_spanish.py --lang fr --do-es DIR --do-en DIR2
--targets LIST` writes `french-translation/office_texts_fr.json`. French
has no overlays of its own to gather from, so DO's column is its only
source; `--do-en` (the same dumps with the English column) keeps DO's
English fallback out, and `--targets` is the list of every Latin text the
apps render over a year (`collect_latin.py` on `OfficeJsonDump`'s output),
so a text is found even where the app words or lines it differently from
DO's files. `dodump.pl ... missa` dumps the Mass propers with the second
language for `scripts/import_french.py`, which also builds the psalter, the
Marian antiphons and the calendar and saints' names;
`build_office_lessons.py` and `build_office_doxologies.py` carry a French
column beside the Spanish. The whole procedure, the coverage and the
provenance of DO's French are in `french-translation/README.md`.

`OfficeJsonDump` takes `OFFICE_JSON_LANG=fr`; comparing its vernacular
fields with an English and a Spanish dump of the same days shows what French
still leaves in English (a field Spanish translates and French does not).
For French the builder also writes `hours_parts_fr.json`, the overlay of
the hour templates (`--do-root DO_ROOT` adds DO's Invitatory as a verse
source). `ContentAuditDump` (Android unit test, `CONTENT_AUDIT_DIR`,
`CONTENT_AUDIT_LANG`) does the same for everything outside the Office.

`SpanishAuditDump` (Android unit test, runs only with `SPANISH_AUDIT_DIR`
set; `SPANISH_AUDIT_RITES`, `SPANISH_AUDIT_START`/`_END` optional) applies
the Spanish overlay and dumps every hour, the Mass proper and the ordo
name for every day and rite as JSON, so a scan for English left in the
Spanish office can run over the assembled result rather than the files.
