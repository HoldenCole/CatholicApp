# Spanish Translation — Staging

Spanish content for the app. **The tier-1 tranche (prayers, Marian
antiphons, hour metadata) is now WIRED INTO BOTH APPS**: Settings → Sermo
Vulgáris offers English/Español, and `ContentStore.applyVernacular` overlays
the `*_es.json` files at load (English fallback wherever a field is absent).
`scripts/sync_spanish_assets.py` copies this folder's content files into
both asset directories — edit HERE, then sync; the Android suite
(`SpanishOverlayQA`) fails if the copies drift or misalign.
`ui_strings_es.json` is WIRED: `ContentStore.uiString(key, en)` resolves
UI chrome on both platforms (English literal fallback per call site), and
the iOS widget extension — which cannot see the in-app setting — reads a
chrome map the app writes to the App Group on every snapshot refresh.
The invariant throughout: only the ENGLISH half of a dual
"Latin · English" label passes through the lookup; every Latin label
(tab names, section headers' Latin halves, hour names, "Oratio",
"Psalmus Hodiernus"…) is a literal in code and identical in every
vernacular.

## Method (three tiers)

1. **Canonical received texts — never re-translated.** Fixed prayers use the
   traditional Spanish wordings every Spanish-speaking Catholic knows (Padre
   Nuestro, Ave María, Gloria, Salve, Credo, Ángelus, Acto de Contrición,
   Alma de Cristo, Acordaos, Bajo tu amparo…). Translating the English fresh
   would read wrong to native speakers.
2. **Translated from English, checked against the Latin** — explanatory prose,
   rubrics, notes, UI strings, hour introductions. The Latin is consulted
   wherever a doctrinal term could drift (e.g. "unigénitus" → "unigénito",
   never "único hijo").
3. **Approved liturgical sources (phase 2)** — Scripture readings and Mass/
   Office propers should come from a traditional Spanish hand-missal
   lineage, not machine translation. This corpus is ~15 MB of JSON and is
   NOT in this tranche; see "Phase 2" below.

## File schema

Each `*_es.json` mirrors its source file by **slug + index alignment** — no
copies of the Latin/English, only the Spanish additions:

```json
// prayers_es.json — keyed by prayers.json slug
{ "ave": { "title_es": "Ave María", "note_es": null,
           "lines_es": ["Dios te salve, María…", "…"] } }
```

`lines_es[i]` corresponds to `lines[i]` of the same slug in the source file.
`scripts/validate_spanish.py` (repo root `scripts/`) enforces: every slug
exists in the source, every source slug is covered, and line counts match —
so integration cannot silently misalign.

## Contents of this tranche

| File | Source | Status |
|---|---|---|
| `prayers_es.json` | `prayers.json` (93 prayers) | complete |
| `devotions_es.json`, `spiritualities_es.json` | `devotions.json`, `spiritualities.json` (the Cella tab) | complete; translated for 1.5 and **not yet read by a Spanish speaker**, like the four saints and three prayers added with them |
| `marian_antiphons_es.json` | `marian_antiphons.json` (4) | complete |
| `hours_es.json` | `hours.json` metadata (names, times, intros) | complete |
| `ui_strings_es.json` | curated app UI strings | complete |

## Phase 2 (in progress — large corpora)

- `missal.json` Ordinary — **COMPLETE: all 47 sections** in
  `missal_es.json` (Prayers at the Foot of the Altar through the Leonine
  Prayers, all 17 prefaces, the Canon, both Last Gospels), plus the
  proper Communicantes/Hanc igitur in `canon_variants_es.json`; the 1962
  St Joseph clause inserts into the Spanish text at render time, anchored
  on ": y también de tus bienaventurados Apóstoles" (the validator pins
  the anchor). The overlay remains partial-capable for any future
  sections.
- `ceremonies.json` (Holy Week, the pre-1955 Vigil of Pentecost, the blessing of
  candles and of ashes) — **COMPLETE: all 84 sections** in `ceremonies_es.json`. DO has these
  days in Spanish only in part, so the prayers, antiphons and rubrics were
  translated for 1.5 from the Latin and are **not yet read by a Spanish
  speaker**. The readings are from the app's Torres Amat Bible; the psalms,
  hymns, litany, and the parts shared with the Ordinary are the app's own.
- `ordo_names_en.json` (1,184 feast names) — **DONE, 100% coverage**:
  `scripts/translate_ordo_names_es.py` generates `ordo_names_es.json`
  from the normalized English table (pattern rules for the temporal
  cycle, octaves, Embers, Rogations, dates; a 250-entry saint-name table
  with San/Santa/Santo/Santiago prefix handling; whole-name overrides
  for the specials). At runtime the Spanish map merges over the English
  one, so any future uncovered key falls back to English, then Latin.
  Regenerate after ordo changes, then sync.
- Mass propers — **tranche-based import from DO's own Espanol tree**
  (`scripts/import_spanish_propers.py` reading a local
  divinum-officium clone; MIT-licensed like the English data we already
  ship). Tranches 1–7: **COMPLETE — 612 formularies / 3,987 fields.
  Every proper field of every day in both cycles carries Spanish**: the
  entire temporal cycle (every Sunday, feria, vigil, Ember day, and the
  whole Triduum: the Chrism Mass, Maundy Thursday, Good Friday with the
  Improperia and its rubric-note fields, and the Easter Vigil, plus the
  1955 "t"/"r" variants), the entire sanctoral cycle (all 488 keys —
  every feast, octave day, vigil, and variant with propers of its own;
  the rest inherit at render time), and the C* commune template
  formularies. No day and no antiphon/oration field falls back to
  English any more. Four mechanisms compose: (1) DO's Espanol day files
  (antiphons and orations), (2) our tier-2 supplements
  (`propers_supplements_es.json`, 57 formularies / 334 fields translated
  from the Latin — all of Eastertide, the Triduum, and single missing
  orations), (3) a commune line table (`propers_commune_es.json`, 754
  Latin-line → Spanish-line pairs) the importer composes per-field, so
  every shared antiphon, gradual verse, and oration (Os justi, Státuit,
  Salve sancta parens, the Requiem texts, the Gaudeamus introits…) is
  translated once and fans out, and (4) name-parameterized templates
  (`propers_templates_es.json`, 53 templates + a declined-Latin →
  Spanish name map) for the commune orations each feast instantiates
  with its saint's name — an unmapped name refuses to compose, no
  guessing. Identical Latin always gets identical Spanish (a same-Latin
  propagation pass, run to a fixpoint plus a final backfill of
  gate-exempt fields, fills the 1955 variants and resumed Sundays from
  their base formularies; matching is NFC-normalized because the source
  data mixes accent encodings, and the alleluia-marker and conclusion
  handling absorbs the source's spelling variants).
  The tranche-5 sweep also fixed a doubled "Amén. Amén." on every
  DO-derived conclusion (the Espanol formulas already end in Amén).
  Scripture ([Lectio]/[Evangelium]) is deliberately excluded from THIS
  importer — it ships separately (next bullet) from a different source.
- Mass Scripture readings — **COMPLETE: 590 days / 1,176 fields in
  `missal_readings_es.json`** (`scripts/import_spanish_readings.py`).
  DO's Spanish readings were REJECTED on provenance grounds (a modern
  copyrighted lectionary register); the text used instead is the
  **public-domain Petisco/Torres Amat Bible (1798/1825), translated from
  the Vulgate** — the classic Spanish hand-missal lineage. The importer
  reads a theWord `.ont` module of the Torres Amat text (kept OUTSIDE
  the repo; getbible's KJV JSON supplies only the versification index to
  address the verse lines) and composes each reading the way a hand
  missal prints it: translated heading ("Lección de la Epístola del
  Apóstol San Pablo a los Romanos"), liturgical incipit ("Hermanos:",
  "En aquel tiempo:"…), then the verse text of the entry's ref, with
  seam smoothing (leading connectives and redundant time-phrases
  dropped after the incipit) and the module's spacing artifacts
  normalized. Refs are recovered for ref-less entries by matching their
  Latin to a ref-bearing twin, plus a hand-checked fix table; Vulgate/KJV
  versification shifts are mapped where the missal touches them. The
  deuterocanonical pericopes (Wisdom, Sirach, Tobit, Judith, Maccabees,
  Daniel 13–14…, absent from the 66-book module) are our own tier-2
  translations from the Vulgate in `readings_deutero_es.json` — 28
  pericopes keyed by ref, covering every deutero reading in the missal.
  Every lectio/evangelium field carries Spanish except 4 by design: the
  Easter Vigil's Exsultet-plus-prophecies blocks (quad6-6/quad6-6r),
  the pre-1955 Palm Sunday entry embedding the Munda cor (quad6-0r),
  and the Vigil of the Assumption's cross-reference stub (08-14) — all
  structured texts, not plain pericopes.
  The DO Espanol PSALTER has the same provenance question as its
  readings; audit before importing the Office texts.
- **The Divine Office (in progress — tranche O1: the Psalter).** The
  provenance audit CONFIRMED the suspicion: DO's Espanol psalter is a
  mix — some psalms are the public-domain Torres Amat hand-lined into
  liturgical verses, but many others (Ps 22, Ps 50, Ps 109, the modern
  Benedictus…) were pasted VERBATIM from the modern copyrighted Spanish
  liturgical psalter, translated from the Hebrew. Those can never ship.
  `scripts/import_spanish_psalter.py` therefore accepts a DO psalm only
  when its lines demonstrably ARE Torres Amat (mean per-line word
  overlap ≥ 0.85 against the TA verse), and composes everything else
  directly from the Torres Amat module: an anchored monotone alignment
  maps each Latin line's Vulgate ref to its KJV-versified module verse
  (title sentences trimmed by cognate evidence, Vulgate verse splits
  absorbed), verse text is split across lines at punctuation nearest
  the Latin's proportions, and the flex (†) and mediant (*) marks are
  mirrored from the Latin. Output: `psalter_es.json` — **COMPLETE,
  202/202 entries, 3,269 lines** — plus `psalter_weekly_es.json`
  (2,258/2,258 verses fanned out by identical-Latin-line matching).
  `psalter_supplements_es.json` carries the hand-translated remainder:
  the deuterocanonical canticles (both Daniel 3 canticles, Tobit,
  Judith, Sirach, Wisdom — tier 2 from the Vulgate), the Athanasian
  Creed, and the three Gospel canticles (Benedictus, Magnificat, Nunc
  dimittis) in their received Spanish wordings rather than
  back-composed prose.
  **Tranche O2 — the ordinary of the hours: COMPLETE
  (`hours_parts_es.json`, 271 parts / 1,246 fields — every English
  field of every hour template).** `scripts/import_spanish_hours.py`
  builds a Latin↔Spanish pair table from DO's whole horas tree (1,308
  paired files; 21k line pairs incl. the *-split responsory segments;
  163 traditional verse hymn translations) and fans the psalter bank
  into the psalm/canticle verses (piece-window keys absorb the hours'
  different verse groupings). `hours_supplements_es.json` covers what
  DO hides behind macros or lacks: the received Te Deum, the Matins
  blessings and sample lessons (Genesis from Torres Amat, the patristic
  and homily snippets tier-2), the Deus-in-adjutorium responses, the
  Prime/Compline formulas, and the Office-of-the-Dead invitatory and
  collect. CAUTION for the readings tranche: DO Espanol Tempora
  scripture is ALSO mixed — Adv1-0's Isaiah is verbatim Torres Amat but
  Quadp1-0's Genesis is a modern copyrighted register, so lessons must
  be audited per-pericope or composed from the TA module.
  **Tranche O3 — the commons of the saints: COMPLETE
  (`commune_office_es.json`, 1,340 parts / 2,425 fields — every English
  field of every C* commune template plus the BVM Saturday Office).**
  The same importer emits it from the pair table: antiphons,
  capitula, orations, versicles, and hymns match DO Espanol's
  traditional-register lines; Matins psalms fan in from the Torres
  Amat psalter bank; brief responsories are composed segment-by-segment
  on the R.br./R./V./R./Gloria/R. pattern with the received Gloria
  Patri. Six hand supplements (`commune:*` keys in
  `hours_supplements_es.json`) cover the Euge-serve-bone responsories,
  the C12 Felix namque responsory, the BVM Saturday oration, and the
  Regina caeli (received text).
  **Tranche O4 — the temporal propers, non-lesson fields: COMPLETE
  (`temporal_propers_es.json`, 2,919 parts / 5,048 fields — every
  antiphon, responsory, collect, versicle, and hymn of the temporal
  cycle; the Matins lessons are tranche O5).** App keys map 1:1 to DO
  Tempora filenames and field keys to section names, so the importer
  pairs each day's file section-for-section, following `@File:Section`
  references through both trees in lock-step, verifying the resolved
  Latin against the app's own text (first-line prefix identity — DO has
  re-split some lines since the app's import) and line counts against
  the app's Latin. Fallbacks: the global pair tables, line-by-line
  responsory composition from surviving lines, the psalter bank, and
  `TEMPORAL_FIX_PAIRS` — 61 hand translations for old-recension
  responsories/antiphons the current DO Espanol no longer carries
  (the August Wisdom-book responsories, Tenebrae orations with the
  received Padre nuestro, the Trinity Duo Séraphim, etc.), Torres Amat
  wording where the Latin follows the Vulgate.
  **Tranche O5a — the temporal Matins lessons, canonical scripture +
  patristic: 1,765 of 1,984 lesson fields.** The per-pericope audit
  confirmed the DO Espanol Tempora scripture lessons are largely a
  modern non-TA translation (TA-shingle score < 0.2 for 1,049 of 1,204
  scripture lessons), so canonical pericopes are COMPOSED from the
  Torres Amat module: the day's `!Ref` resolved through @-references,
  verse-numbered Latin lines zipped against the parsed ref, and — the
  audit's big find — the module's own versification drift corrected by
  a per-chapter line-shift chosen by cognate+length consensus across
  the whole corpus (the module's Isaiah sits one line early through
  chapter 44; most epistles similarly), with a local DP re-alignment
  for chapters that merge verses mid-stream and a lowercase-
  continuation rule where the Vulgate merges what the module splits.
  Patristic/homily lessons keep DO Espanol's traditional-register
  translation (tier 2, like the orations). The consensus table is
  exported (`ta_chapter_shifts.json`) and the MISSAL readings importer
  now consumes it — fixing 106 shipped readings that were silently one
  verse off in the drifted books (early Isaiah, Titus, 2 Tim, Hebrews,
  James, 1 Peter, 1 John, Revelation …).
  **Tranche O5b — the deuterocanonical lessons: COMPLETE
  (`lessons_deutero_office_es.json`, 202 unique pericopes / 211 lesson
  fields — 1 Mac, 2 Mac, Sirach, Wisdom, Judith, Tobit, Dan 3).** The
  66-book module lacks the deuterocanon, so these are our own tier-2
  translations from the Vulgate Latin the app carries, verse-for-verse
  with the same numbering, in the Torres Amat register (like
  `readings_deutero_es.json`). Five patristic lessons the DO Espanol
  tree lacks (the Trinity Augustine homily, Gregory's Expositio in
  libros Regum ×3, an Augustine passage on the high priest) are hand
  supplements. temporal_propers_es.json now covers all 7,032 fields —
  the temporal Office is 100% Spanish.
  **Tranche O6 — the seasonal hymns: COMPLETE
  (`hymns_seasonal_es.json`, 75 fields — every hymn of all 8 seasons
  plus the Compline canticle antiphons).** Traditional verse
  translations from DO Espanol's hymn table, the app's
  `<br>`-within-stanza structure mirrored. The app carries the
  pre-Urban-VIII texts for a few hymns ("Vox clara" where DO defaults
  to "En clara vox") — those are reached by their season-named sections
  in Major Special; four antiphons are hand supplements.
  **Tranche O7 — the sanctoral Office propers: COMPLETE
  (`sanctoral_propers_es.json`, 475 feasts / 4,392 parts / 8,987
  fields).** The full-app audit after O6 surfaced this corpus; it
  shares the temporal machinery — keys map to the Sancti files, the
  same section pairing, TA lesson composition with the chapter-shift
  consensus, and a new ORATION BANK: the Office collect of a feast is
  the Mass collect, so the missal's Spanish covers the common saints'
  orations (keyed by folded body with conclusions stripped and ae/oe
  normalized). Deuterocanonical additions (Sir 24/39/44/51, Tob 12)
  extend `lessons_deutero_office_es.json`; ~50 antiphon sets, octave
  commemorations, brief responsories, four late hymns (the 1950
  Assumption Vespers hymn, the three Cabrini hymns), and a dozen
  hagiographies the DO Espanol tree lacks are hand supplements in the
  traditional register.
  **Fidelity QA (2026-08): `scripts/qa_spanish_fidelity.py`** pairs all
  31,000+ Spanish fields with their Latin sources on every run (leakage,
  cross-assignment, alleluia/structure parity, verse banks); it must exit
  clean before shipping. Its NOPAIR census also surfaced the app's
  pre-existing Latin-only corpus: 268 fields (163 unique texts — variant
  hymns, the Duo Séraphim responsory, several pre-1955 octave lesson
  sets) that have neither English nor Spanish. **Tranches O9a (English)
  and O9b (Spanish) — COMPLETE.** O9a filled the English side in the
  core files from the DO English tree (DO register, thee/thou; classic
  public-domain hymn translations for the pre-Urban VIII hymn texts).
  O9b filled the Spanish side in the overlays: DO Espanol traditional-
  register texts where the tree has them, Torres Amat for the scripture
  lessons (1 Sam octave sets, Prov 8 antiphons), and hand translations
  in the traditional register for the variant hymns and patristic
  lessons the Espanol tree lacks — the old-text `hymnusm_*` hymns
  (Quodcúmque vinclis, Aurea luce, Christe Redemptor Conserva, Jesu
  Salvátor sǽculi, the pre-Urban Vexilla Regis and Salvete flores
  doxologies, etc.) each carry their own translation, distinct from the
  revised-text hymns beside them. Rubric pointer tails (gospel-incipit
  `lectio8/9` ellipses, cross-reference headings) stay Latin in both
  languages by design. The QA tool exits fully clean over the result.
  **Tranche O10 — source-side gap closure: COMPLETE.** A source-side
  audit (iterating the English-bearing core files instead of the
  overlays) found three gap classes the overlay-driven QA could not see:
  (1) 18 missal fields — the five sequences (Víctimæ pascháli, Veni
  Sancte Spíritus, Lauda Sion, Stabat Mater from the received
  `stations_es` verses plus the six stanzas the Via Crucis omits, Dies
  iræ), the Holy Saturday Exsultet + prophecies (Torres Amat for the
  scripture, with the pre-1955 12-prophecy variant kept abbreviated to
  mirror its English), the Munda-cor + short-form Passion (extracted
  from the full TA Passion), and the 08-14 vigil's BVM commune chant
  block; (2) 11 Office fields — the Peter/Paul commemoration blocks, the
  All Souls orations, and the 12 unresolved importer `@`-macros
  (Visitation responsories adapted from 09-08, C11/C4a/C6a/08-15t/
  pasc0-0 copies), which are now resolved into real Latin/English/
  Spanish text in the core files of both platforms; (3) the ferial
  cursus of the weekly psalter — 223 part-level texts (antiphons,
  capitula, versicles, brief responsories, weekday hymns) that the
  verse-only `psalter_weekly_es` overlay never reached: now carried by
  **`psalter_weekly_parts_es.json`** (DO Espanol Psalterium received
  texts; the eight Gospel-canticle antiphons and the Saturday Vespers
  hymn are hand supplements) and applied part-level on both platforms.
  The QA tool gained a hard **MISSING** check that iterates the source
  side for the Office, missal, and weekly-psalter corpora, so this gap
  class stays closed; the validator enforces full part coverage of the
  new file.
  **Tranche O8 — the Rosary: COMPLETE (`mysteries_es.json`, all 15
  mysteries with titles, meditations, and fruits; `rosary_prayers_es.json`,
  the 7 constituent prayers in their received Spanish texts, matching
  `prayers_es.json` where the prayers overlap).** With O8 the full-app
  audit (every `eng`-bearing field in every bundled JSON) reports zero
  uncovered files — **the app is 100% Spanish**.
- Stations of the Cross — **COMPLETE: `stations_es.json`**, all 14
  stations: traditional Via Crucis titles, the meditations translated
  (tier 2), and the received Spanish Stabat Mater verses (tier 1,
  keeping each verse's line structure); the Latin titles and verses are
  untouched. The validator enforces full coverage and matching `<br>`
  counts.
- Saints' devotional programs — **COMPLETE: `saints_es.json`**, all 11
  saints: names, titles, quotes, all 93 practices, penances, and the
  saints' prayers (English side; the Latin texts are untouched).
  St Teresa's Letrilla ("Nada te turbe") and self-offering ("Vuestra
  soy, para Vos nací") and St Josemaría's Camino quote return to their
  ORIGINAL Spanish — received texts, not translations. Index-aligned by
  section/practice/prayer; the validator enforces exact count matches so
  a misalignment can never silently leave English behind.
- Reference encyclopedia — **COMPLETE: `reference_es.json`**, all 42
  entries (seasons, sacraments, prayer forms, devotions, penance,
  sacramentals, and the Latin-language articles): title, summary,
  history, practice, and notes translated, plus the scripture quote's
  English half (matching the Latin snippet's extent). The Latin names,
  category labels, refs, and Latin quotes stay. Optional fields are
  translated exactly when the source has them; embedded
  `<link target=…>` tags must survive with identical targets (validator
  enforced — the link scanner depends on them). The import also fixed
  cal-septuagesima's stray `"cat": "calendar"` (→ "Calendarium") in the
  English source, which had broken its grouping, deep-link type, and
  search category.
- Schola Latina (1.5) — the course is a whole file per language,
  `schola/schola_es.json` (copied to the assets by
  `scripts/schola/build_schola.py`, which also checks that its structure,
  ids, Latin and answers match `schola.json`). Localized for a Spanish
  ear, with pronunciation respelled in Spanish orthography ("DÓ-mi-nus").
  It replaced the 1.3 `courses_es.json`.
  Aligned by section/item index with exact-count validation. (The
  `table` sections' rows are not decoded or displayed by either app
  today, so they have no Spanish side; if a table renderer is added,
  translate the rows then.)

  **Tranche O11a — received-text accuracy audit: COMPLETE.** A semantic
  fidelity audit over the received corpus (length-ratio outliers, Gloria
  parity, proper-name presence, marker anomalies, worst-cognate review,
  and a Torres-Amat-similarity classifier) found and fixed: ~49 embedded
  import artifacts (`[Responsory8] (rubrica cisterciensis)` headers,
  appended `[Commemoratio]` blocks not present in the Latin); 61 literal
  `&Gloria` macros in the LATIN/ENGLISH core fields (displayed raw — now
  expanded on both platforms) and 84 missing Spanish Gloria Patri lines
  in third-of-nocturn responsories; the nine Tenebrae Lamentations
  lessons rebased on Torres Amat (the received text carried the modern
  "Yahvé" register); the Isaiah-53 family (Palm-Sunday-week responsory,
  Sacred-Heart antiphon, capitula) restored to TA phrasing ("llagado por
  nuestras iniquidades / con sus llagas hemos sido sanados"); two
  `ustedes` lessons moved to the vosotros register; six untranslated
  Latin fields translated (05-23, 08-18bmv, 09-26n ×3, 12-12n); nine
  wrong-text fields replaced (a Nativity-of-Mary antiphon on the walls
  of Jerusalem, the Advent None antiphon ×7, the 01-12t Magi gospel in
  a Holy-Family Office, the Cabrini collect, the 12-25 Sext brief
  responsory, shifted patristic lesson portions at 01-02/pent02-0o/
  pent04-0o/08-22cc/11-18o/06-22t/epi1-0a/05-03t); the 07-21 missal
  epistle corrected to the 1 Cor 7 pericope its Latin carries (English
  side too); brief-responsory star markers normalized; the hours' Pater
  opening blocks completed with the Ave and Credo; and assorted missing
  clauses (Acts intros, "José, hijo de David", St Andrew's name).
  **Tranche O11b — the capitula rebase: COMPLETE.** All ~220 unique
  capitulum / lectio_prima texts (flat `capitulum_*` keys AND the
  hour-dotted `tertia.capitulum` shapes — 411 fields in total) were
  classified against Torres Amat with a similarity scorer; every text
  carrying the modern Liturgia-de-las-Horas register was rebased —
  protocanonical passages addressed verse-exactly through the KJV
  versification index over the TA module (with the Vulgate/KJV shifts
  resolved by eyeball per book), and the deuterocanonical capitula
  (Sirach, Wisdom, Tobit, Judith) re-translated tier-2 from the Latin
  in the TA register, matching the readings_deutero precedent.
  Identical Latin now carries identical Spanish across every commune
  variant.

  **Tranche O12 — the perfection pass: COMPLETE.** (1) The `quad6-2`
  (Tuesday in Holy Week) St Mark Passion stub was filled on the
  Latin/English side from the DO missa sources, closing the last known
  received-text gap. (2) All 155 psalm-quoting Office antiphons were
  hand-checked against the Spanish Psalter; ~30 fixed (wrong text on
  adv2-5, Ps 132/138/100 antiphon rebasing, typos Síón/permaecerá/
  suplica, register drift). (3) A heading scan (evangelist + homily
  author) caught and fixed quadp3-6 (Marcum ≠ "según San Mateo"), the
  08-14 lectio pair (gospel-only text missing its heading and homily),
  and 08-19bmv (a Damascene sermon standing in for the Latin's St
  Bernard — retranslated). (4) All 64 proper-name-bearing biography
  lessons were hand-verified against their Latin; 24 sites fixed,
  including two complete pericope mismatches retranslated (06-28t
  Matins lesson 7: the ES carried Matt 10 + Irenaeus where the Latin
  has the Matt 25 talents + Gregory homily; missal 02-05 Gospel: the
  ES carried the ten-virgins pericope where the Latin is Matt 19:3-12
  — rebased on Torres Amat), a misattributed investiture (01-23), a
  garbled Bosco paragraph (01-31), wrong pope (02-23r León XII), wrong
  diet (04-27 Petricovia), wrong year (08-21: 1641), wrong month
  (11-04: noviembre), wrong age (07-20: 56), a genealogy that skipped
  Isaac (05-01c + pasc2-3), missing canonization sentences (06-17r,
  07-21r), a truncated Augustine lesson completed (05-01c), the
  "de Jerusalén" dropped from the 10x-2 responsories, and typos
  (Jeerónimo, Jerasalén, "dos filtros"→filos, aparecio). (5) A final
  macro sweep over the LATIN core found and expanded a residual
  `&Glória` (08-01r introit) and stripped a `[Capitulum Laudes]`
  DO cross-reference rubric from 01-12o lectio9. (6) The audit
  heuristics were promoted into `scripts/qa_spanish_fidelity.py` as
  re-runnable checks: HEAD (evangelist/author heading fidelity) and
  GLORIA (word-boundary doxology parity) are hard; STAR (flex-marker
  count) is advisory.

  **Tranche P1 — Prime's second part and the Martyrology: COMPLETE.**
  Prime had ended at *Benedicámus Dómino*; the whole Chapter Office was
  missing from the data. `hours.json` now carries it in full (the
  Martyrology slot, Pretiósa, Sancta María et omnes Sancti, the triple
  Deus in adjutórium, Kýrie + Pater, Réspice, the Dirígere collect,
  Jube Dómine + Dies et actus, the short lesson in its rubrical place,
  Tu autem, Adjutórium nostrum, the blessing) with English and Spanish
  (`hours_parts_es.json`, re-indexed), and two first-part defects were
  fixed on the way (the versicle after the brief responsory is Exsúrge
  Christe, not the responsory repeated; the dead `special` slot is
  gone). A new corpus, `martyrology.json` (1.3 MB), holds the
  Martyrologium Romanum 1960 for all 366 days (3,209 entries) plus the
  23 movable-feast announcements; `martyrology_es.json` is its Spanish
  overlay. Provenance: Latin is DO's Martyrologium1960 verbatim. The
  vernaculars were built by entry-level alignment against DO's
  received translations (proper-noun stem matching with
  transliteration) — English reused 2,609 entries of the old Roman
  Martyrology translation (bracketed year glosses stripped) and 600 were
  newly translated in that register; Spanish reused 2,522 entries of
  the traditional Martirologio where DO's Espanol carried a genuine
  paragraph (its bare title lines and its 2004-edition paraphrases were
  rejected) and 687 were newly translated. The assembler reads the
  entry for the MORROW at Prime (as in choir), prefixes the movable
  announcement keyed by tomorrow's temporal code, computes the Luna
  from the Martyrology's own epact tables (a port of DO's specprima.pl,
  validated against it for 2024–2028) and appends *Et álibi*. A Settings
  toggle omits the Martyrology reading for private recitation; the rest
  of the Chapter Office is always said. The validator, sync script and
  fidelity QA all cover the new files (3,232 pairs, all hard checks
  clean).

  **Tranche U1 — UI chrome completeness: COMPLETE.** An inventory scan
  of both codebases (`scripts/qa_ui_strings.py`, kept as an advisory
  tool) found 172 distinct English UI literals outside the vernacular
  layer — onboarding, search, confession/examen, stations, rosary,
  office and prayer-rule dialogs, settings/about, widget settings,
  tutorial, quiz and flash-card hints, plus every "Done/Cancel/Save/
  Back" button. All 233 sites now go through `uiString` (or
  `WidgetConfigStore.chrome` in the iOS widget extension) with one
  shared key on both platforms and Spanish in `ui_strings_es.json`
  (263 keys). Notification titles and bodies (prayer-rule, devotion
  and per-hour reminders), the optional-penance names and
  descriptions, and the saints-widget labels on both platforms are
  routed the same way. `validate_spanish.py` now scans both codebases
  and fails if any referenced key lacks Spanish, so the chrome cannot
  silently regress.

  **Tranche U2 — the remaining English surfaces: COMPLETE.** The U1
  scan only caught literals at `Text(...)` call sites; a broader
  raw-literal scan found English still reaching the screen from the
  model layer and from data-in-code. All of it is now vernacular on
  both platforms with shared keys (`ui_strings_es.json`, 669 keys):
  the settings enum labels (rite, penance discipline, language mode,
  theme, text-size range); the liturgical-context season names, the
  weekday and month names, the penance titles and descriptions, the
  seasonal countdowns and the long date ("el 8 de septiembre"), all
  resolved inside `LiturgicalContext` / `LiturgicalCalendar` /
  `LiturgicalYear` so every caller inherits them; every locale-pinned
  date formatter (Today's upcoming list and next obligation, the
  calendar's month title, year overview ranges and moveable-feast
  menu, the day/saints widgets) now goes through a shared
  `VernacularDates` helper; the Mass-part names on the Missal, Proper
  and calendar sheets, the text/HTML exporters and the office's
  fallback collect label (`MassPartName`); the Liber's four sections,
  the whole TLM history timeline and the 25-term glossary (keyed by
  index; the quick links are keyed by slug so the Spanish titles still
  resolve); the Oratio occasion tiles (keyed by the `occasions` tag);
  the Rosary and Stations flow chrome ("Fruto:", "Misterios de hoy",
  next/finish, completion); learn/quiz, saint-detail, search-filter,
  notification-channel and settings/about leftovers; the tutorial
  pages and every per-feature tutorial step; and the accessibility
  labels. New overlays: `daily_psalm_es.json` (the Today screen's 44
  rotating verses in Torres Amat, trimmed to the clause the Latin
  quotes — the Android list was shorter and unaccented and is now
  byte-identical to iOS), `confession_examen_es.json` (the Ten
  Commandments in the Astete/Ripalda catechism formulas plus the 46
  questions) and `confession_guides_es.json` (both guided paths; the
  basic path's act of contrition is the received "Señor mío
  Jesucristo"). Validator, sync and fidelity QA cover all three.
  Onboarding now opens with the vernacular choice (English / Español,
  each option described in its own language) as its very first page;
  the overlay is applied at once, so the rest of onboarding — rite,
  penance and language-mode cards, the notification toggles, the saint
  mottos, the tradition and feature rows — reads in the chosen
  language, all keyed in `ui_strings_es.json`.

  While pairing the daily verses against `psalter_es.json` the
  importer's split-psalm packing turned out to have mis-mapped the
  Vulgate/KJV boundaries of Ps 114/115 (both had received the first
  verses of KJV 116) and Ps 146/147 (both the first verses of KJV
  147), and dropped Ps 138:14 and half of Ps 76:14–15 at verse
  boundaries. Those 42 lines were rebuilt from the Torres Amat text
  (the 1823 edition on archive.org, orthography modernised to match
  the rest of the psalter) and propagated by identical Latin into the
  weekly psalter and the 320 copies inside the commune/temporal/
  sanctoral Office propers.

  That follow-up is done: `scripts/realign_spanish_psalter.py` now
  recomposes the whole psalter from the Torres Amat module (theWord
  `.ont`, one verse per line in KJV order, indexed with the KJV chapter
  structure) and cuts it at the breviary's verse boundaries. For each
  psalm or canticle the module text is split into clauses and the
  partition into as many segments as the Latin has lines is chosen by
  dynamic programming over per-clause affinities: word overlap with
  Divinum Officium's own Spanish psalter (a modern translation that IS
  cut at the breviary's verses, used only as an alignment guide, never
  as text), Latin–Spanish cognate stems and consonant skeletons, and a
  prior on the lines' relative lengths; cuts after a comma are
  dispreferred, psalm titles the breviary omits and the neighbouring
  psalm's verses (the module's verse boundaries drift by a line here
  and there) are skipped, and the mediant/flex are placed at the clause
  boundary that best mirrors the guide's halves. Lines matching their
  own Latin verse better than a neighbour went from 93.5% to 97.5%
  across 2,528 psalm lines, and the fragments ("76:6 Y") and dropped
  half-verses are gone. The same lines are then propagated by Latin
  (line, half-line, line pairs, and a fuzzy per-psalm match for the
  hours' older invitatory wording) into `hours_parts_es`,
  `psalter_weekly_es` and the commune/temporal/sanctoral psalm verses.
  The deuterocanonical canticles (Daniel 3, Tobit, Judith, Sirach,
  Wisdom) are outside the module and keep their supplement text,
  re-cut against the guide. The tool takes the psalter as it stood
  before any recomposition (`--old`) as a yardstick and keeps a psalm's
  earlier text where the module composes it worse (the module has a few
  gaps of its own, e.g. Ps 52:1); `psalter_fixes_es.json` (key → line
  index → line) hand-fixes the lines the module lacks, applied last.

  The Office of the Dead's Job lessons and the missal's Heb 10:32 and
  2 Tim 4:1 incipits, which had come from a Hebrew-based modern Bible or
  were missing, are now the Torres Amat text from the same module.

  Collects and antiphons that carry a saint's name (the propers' [Name]
  filled into "N.": "per beátum Hygínum Mártyrem tuum") are rendered in
  Spanish from the template before the name goes in — the overlay holds
  the text with "N." — with the name in its Spanish form from
  `office_names_es.json` (every [Name] value of the three rites' propers,
  Latin form → Spanish: Hygínum → Higinio). Both apps do this inside the
  rubrics engine's name substitution; in English the lookups are unset
  and nothing changes. `office_texts_fixes_es.json` also carries the
  hand-written Spanish for the few texts no source supplies (the A
  cunctis suffrage collect and rubric, the Paschal versicles and short
  responsories, the invitatory halves, the Dedication collect).

With this, EVERY content surface of the app outside the Divine Office
corpus carries Spanish. What remains is the Office (multi-MB; see
below).

## Integration (done for tier 1)

- `VernacularLanguage` (en/es) setting on both platforms, orthogonal to
  `LanguageMode` (Latin/Vernacular/Both); the language-mode labels name the
  chosen vernacular ("Latin & Español").
- `ContentStore.applyVernacular` reloads the pristine sources and overlays
  the `_es` files (English fallback per-field), rebuilds the office
  assembler (Compline's Marian antiphon), and drops the search-index and
  link-graph caches so they rebuild on the new text.
- Android applies the saved setting in `IntroiboApp.onCreate` (widgets
  included); a change in Settings re-keys the compose tree. iOS applies it
  in `ContentStore.init` and on the Settings toggle (`@Observable` handles
  the rest).
- CI: `SpanishOverlayQA` mirrors `scripts/validate_spanish.py` (slug +
  line-count alignment, staging↔assets byte identity) and pins the
  overlay/restore behavior.

`office_texts_fixes_es.json` also carries the Spanish of the hours' fixed
frame that no source supplies — the absolutions and blessings of Matins,
the blessing and Divínum auxílium of Compline, Adjutórium nostrum — and the
builder derives, from every antiphon with an asterisk, the whole form said
after the psalm and the second half alone (the invitatory inside the Venite).
It also holds the hand Spanish (traditional register) of every Office text
no source supplies — the Athanasian Creed, the Litany of the Saints, the
Vexilla Regis, the Paschal short responsories of the Commons, a few
antiphons, invitatories, capitula and collects — so that the Spanish-mode
Office shows no English over the year in any rite (checked by dumping
every hour in Spanish mode and scanning for English). A rubric line the
Latin itself opens with "!" keeps its Spanish in the builder.

## The saints' Mass prayers after the Latin correction

`scripts/fix_mass_prayers.py` put right the Latin and English of about 300
collects, secrets and postcommunions of the saints (names filled in the
wrong case or not at all, prayers taken from the wrong Mass of the Common,
stray second collects). `scripts/fix_mass_prayers_es.py` then rebuilt the
Spanish of exactly those prayers in `missal_propers_es.json` (and trimmed
the popes' Office collects in `sanctoral_propers_es.json`) from the Spanish
the Missal already gives the same Latin elsewhere, the same Common prayer
with another saint's name, or, for some 40 Common prayers no Mass had in
Spanish before, hand translations kept in the script (`HAND`), in the
Missal's own wording. It runs on the Latin before and after:

    python3 scripts/fix_mass_prayers_es.py --before <old missal_sanctoral.json> --do <DO checkout>

## The other Mass parts after the Latin correction

`scripts/fix_mass_parts.py` put right some 600 Introits, Lessons, Graduals,
Gospels, Offertories and Communions of the saints (taken from the wrong
Mass of the Common, cut short, or holding rubric debris), added the
Gradual 148 Masses lacked, and the seasonal Gradual forms (`gradualeP`,
`tractus`) where the feast can fall in that season.
`scripts/fix_mass_parts_es.py` rebuilt their Spanish:

- readings (`missal_readings_es.json`): the Torres Amat Spanish of another
  Mass with the same Latin reading or the same reference. The 35 readings
  whose pericope no other Mass had in full are Torres Amat too: Col 3:12-17
  (the Holy Family's), Luke 14:26-33 and 10:29-37 and Isa 58:6-10 cut from
  the longer readings of 14 June, the 12th Sunday after Pentecost and the
  Friday and Saturday after Ash Wednesday, and Matt 19:27-29, Jas 1:13-16
  and 1 Tim 5:3-10 read off the 1823-25 edition's scans on archive.org
  (`sagrada-biblia-torres-amat-completa`, checked against the page images),
  Ecclus 45:1-6 and 39:6-14 from its digital text of Ecclesiasticus
  (`p.-torres-amat-libro-del-eclesiastico`). As the Missal does, the
  lessons open on the Latin's words ("Amado de Dios…", "El justo…"),
  Isaiah's questions are put as the Latin's commands, and Matthew 19:29
  keeps the Latin's "o madre", which the 1823 printing leaves out;
- chants (`missal_propers_es.json`): line by line from the Missal's own
  Spanish of the same Latin (before or after the correction), the Office's
  Spanish of the same antiphon, or DO's Spanish of the same part where its
  lines match (rejected if it falls back to English or drops an alleluia),
  and nine hand translations kept in the script (`FIELD_HAND`).

The Latin spelling "Allelúja" left in 14 Spanish fields was set right.
