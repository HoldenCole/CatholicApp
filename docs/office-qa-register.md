# Divine Office QA register

Source: full-DO QA (structural sweep of every day, Advent 2025 – Dec 2026 ×
3 rites × 8 hours through the real pipeline, plus four rubrical reviews of 27
assembled-office dumps against Divinum Officium sources). Dumps regenerate via
`OfficeDumpHarness` (`build/office-qa-dumps`). Status: **fixed** = shipped;
**open** = confirmed defect awaiting its own pass; severity in brackets.

## Fixed in the initial office repair
- Feast/commune propers never rendering (variationKey rewrites, missing alias
  expansion on sanctoral layers, canticle-antiphon key collisions).
- Monastic responsorium breve at Vespers; Sunday hymn on every feria; ferial
  Benedictus/Magnificat antiphons and Mon–Sat hymns absent; Prime's collect
  leaking into the day hours (Sunday/Mass-collect inheritance added);
  commemorations absent; III-class Matins losing the saint's legend; preces
  position/scoping; Compline order; junk 09-15 doxology; early-January and
  resumed-Sunday collect gaps (also fixed the empty Missal tab there).

## Fixed in the QA-findings pass (this commit)
- [blocker] Privileged ferias (Ash Wednesday, Ember days — temporal winners
  named Feria/Sabbato/Die) treated as festal because rank ≥ 5: got Sunday
  psalms, 3-nocturn Matins, unstripped Alleluia antiphons. Now ferial
  regardless of rank (Triduum excepted — its Matins is 3-nocturn).
- [wrong-content] Preces feriales fired off the calendar day, so they appeared
  on feasts falling on penitential Wednesdays/Fridays (e.g. St Francis
  Xavier). Now gated on the office being ferial.
- [blocker] Great O antiphons missing at Vespers Magnificat Dec 17–23 (only
  the little hours had date overrides). Imported O Sapientia … O Emmanuel.
- [wrong-content] Septuagesima carried Christmastide hymns (season flag runs
  to Feb 2); pre-Lent now uses the per-annum set. Te Deum wrongly said from
  Septuagesima to Lent I on Sundays; now omitted.
- [wrong-content] Alleluia not stripped from psalm-attached antiphons in the
  Septuagesima–Lent window (only standalone antiphon parts were stripped).
- [wrong-content] Christmas II Vespers capitulum used the I-Vespers text;
  capitulum_vespera_3 now preferred at (2nd) Vespers.
- [wrong-content] Good Friday collect was raw DO markup; Maundy Thursday's
  lacked the Réspice; Holy Saturday's was absent. All three Triduum collects
  now carry Christus factus est (with the day's ending) + Pater + collect.
- [wrong-content] Commemorated temporal ferias (e.g. the Advent feria on
  III-class feasts) never rendered because the feria entry has no collect of
  its own; the commemoration now inherits the Sunday collect.
- [wrong-content] 09-19 collect had a duplicated saint-name substitution.
- [wrong-content] Prime's Lectio Brevis was empty per annum; it now borrows
  the day's None capitulum (the rubric's own rule).
- [cosmetic] Empty "Responsorium IX" label on Te Deum days removed.
- [cosmetic] Dump harness printed responsories as empty (v1Lat fields not
  shown) — caused false findings; fixed.

## Fixed in the final QA pass (psalm data · responsories · content · Mass ordinary)
Divine Office data (`scripts/fix_office_psalm_data.py`; closes items 1–3):
- Ferial Matins psalter rebuilt from DO `Psalterium/Psalmi matutinum.txt
  [DayN]`: 9 psalms per weekday with the 1960 antiphons over the RIGHT
  psalms, divisi slices (44i/44ii …) cut exactly on DO verse labels, and the
  three per-nocturn versicles imported.
- Proper/commune psalm assignments now honored: 847 pre-normalized slot
  parts across 77 temporal/sanctoral/commune entries (`matutinum.psalmN`,
  `vesperae.psalmN`, `laudes.psalmN`/canticle) parsed from the `;;N` refs of
  `[Ant Matutinum]`/`[Ant Vespera]`/`[Ant Laudes]`, with nocturn antiphons
  carried on prefixed `matutinum.ant_N` keys so canticle antiphons survive;
  Easter/Pentecost one-nocturn offices suppress the unused slots. Both
  assemblers gained the pre-normalized remap guard.
- 95 commune Matins responsories imported (C1, C8, C9 …) with full
  `@file:Section:s/x/y/` sed-reference resolution.

Prayers/devotions/reference content (`scripts/fix_content_qa.py`), all
verified against editio-typica sources: Veni Creator stanza order; Act of
Faith English realigned; Morning Offering completed (dolóres, union with
all Masses clause); Litany of the Sacred Heart ADDED; Stations IV/VIII Latin
titles; Marian-antiphon season boundaries (Candlemas cutover) and Per
eúndem/Génetrix orthography; ~12 reference corrections + a new Septuagesima
calendar entry; saints quotes re-attributed (Lauda Sion); course/confession
guide Latin fixes; assorted accent typos (propitiátio, Bartholomǽe …).

Order of Mass (code both platforms + `scripts/fix_missal_ordinary.py`):
- Dismissal now precedes the Placeat (Ite → Placeat → Blessing → Last
  Gospel); Placeat said at every Mass with only the blessing omitted at
  Requiems (placeat/benedictio split into separate sections).
- Communion of the faithful completed: priest's communion sequence ordered
  (Panem cæléstem → Dómine non sum dignus → communion → Confiteor of the
  people), Ecce Agnus Dei + the people's threefold Dómine non sum dignus
  added.
- The five proper Communicantes ended mid-sentence at "…Jesu Christi:" while
  the renderer swaps the whole canon line — the saint list and conclusion
  were silently deleted on Christmas/Epiphany/Easter/Ascension/Pentecost.
  Continuation appended; Christmas/Epiphany gain "Genetrícis ejúsdem Dei"
  ("Mother of the same God"); Genitrícis → Genetrícis throughout.
- 1962 Canon now inserts the St Joseph clause (decree 13 Nov 1962) at render
  time — plain and variant paths, view and share walks.
- Canon-variant gating unified across rites (the 1960 Codex retained the
  Easter/Pentecost octaves): variants run the whole octave, vigils included;
  Christmas variant through Jan 1, not the Jan 2–5 ferias.
- Doubled-Alleluia dismissal restricted to the Easter Octave (was also
  firing through Pentecost week); 1962 says Ite missa est even without
  Gloria; Requiem checks now precede season checks in showGloria.
- Sacred Heart / Christ the King prefaces recognized as proper prefaces;
  Sacred Heart "páteret salútis refúgium" and Easter "in hac potíssimum
  die" restored; Easter preface English aligned to the Latin (true Lamb,
  Thee/Thy).

## Open — data-layer (largest impact first)
1. **FIXED** in the final QA pass — ferial Matins psalter re-imported with
   divisi support (see above).
2. **FIXED** in the final QA pass — proper/commune psalm slots imported for
   Matins/Vespers/Lauds, incl. 3-psalm proper nocturns (see above). All
   Souls' fully proper psalter remains with item 4.
3. **FIXED** in the final QA pass — commune responsories imported with
   sed-reference resolution (see above).
4. **FIXED** (December 2026) — All Souls is now DO's own page in every book
   (see "Fixed — All Souls" below).
5. [wrong-content] **Second Vespers uses First-Vespers material** where the
   commune distinguishes them (C1/C8 `[Ant Vespera 3]`, `[Versum 3]`,
   `[Hymnus Vespera 3]` e.g. Ave maris stella at Assumption II Vespers).
6. [wrong-content] **Seasonal ferial ordinarium never imported**: Advent/Lent
   capitula, versicles, invitatories for ferias (Venite et ascendamus, Vox
   clamantis, Rorate caeli, Regem venturum, per-weekday invitatory table),
   Dec 17–23 proper Lauds psalm antiphons.
7. [wrong-content] **Hymn text versions**: several seasonal hymns are the
   pre-Urban-VIII (HymnusM) texts — Advent Conditor/Vox clara (should be
   Creator alme / En clara vox), Lent Iam Christe (O sol salutis),
   Passiontide Lustris sex (Lustra sex), Christmastide Christe Redemptor
   (Jesu Redemptor). One Advent Matins hymn line matches no DO variant
   (contaminated text). Re-import seasonal hymns from base `[Hymnus …]`
   sections; also ferial Matins hymns per weekday (Nox atra etc. — Sunday's
   Nocte surgentes currently used all week).
8. [wrong-content] **Lauds II scheme** (penitential): pre-Lent/Lent Sundays
   and penitential ferias must use Lauds II (Ps 50 first, different
   canticle); the app always uses Lauds I.
9. [wrong-content] 11-18-class temporal lesson lookup: November scripture
   fell back to Genesis; contracted lesson picked Lectio5 over Lectio94 when
   layering through the inherit path; Prime festal psalm filtering leaves a
   stray Ps 118 fragment on I-class feasts (12-08).

## Open — rubric/engine layer
10. [blocker] **First Vespers.** I-class feasts (and Sundays) begin at I
    Vespers the prior evening: Jan 5 evening must be Epiphany I Vespers,
    Saturday evening the Sunday's. Needs "tomorrow outranks today at
    Vespers" logic in hourForDate.
11. [wrong-content] **Triduum structure** beyond the collects: Tenebrae must
    drop absolutions/blessings/Tu autem (Limit Benedictiones), openings and
    conclusions (Omit Incipit/Conclusio), Lauds capitulum/hymn/Deus-in-
    adjutorium; proper Lauds psalms (see #2); no commemorations in the
    Triduum (1955/pre-1955 currently append St Francis of Paola).
12. [wrong-content] **Easter/Pentecost octave scheme**: "Haec dies" replaces
    capitulum+hymn+versicle at all hours through the octave (currently only
    partially at Easter Lauds); psalms sine antiphona at the little hours;
    octave Lauds/Compline antiphon rules; double alleluia on Benedicamus;
    Epiphany Matins omits invitatory+hymn (Omit rule); Pentecost Lauds
    antiphons; Ember-Wednesday-in-octave Lauds furniture.
13. [wrong-content] **Versicle selection details**: ferial one-nocturn
    versicle should be the third nocturn's; commune Nocturn-I versicle from
    `[Versum 1]`; Lauds versicle off-by-one on commune feasts.
14. [wrong-content] **Commemoration form**: add the versicle when the
    commemorated office supplies none of its own but the commune does; III-
    class feasts should commemorate with ferial psalter antiphons per
    Rubr. 197b (currently commune psalm-antiphons over ferial psalms).
15. [wrong-content] **Suffrage of the Saints** (pre-1955 per-annum) not
    modeled at Lauds/Vespers.

## Extended QA (Missal + calendars + rite switching) — fixed
A dedicated Missal sweep (every day × 3 rites through properForDate, now in
CI) plus DO-verified reviews of the Mass propers and all three ordo tables.
**The 1962 ordo winners verified CLEAN**: a full-2026 comparison against
DO's own runtime found zero winner/rank errors — including transfers and
the 1960 Ember-week relocation. (The earlier register claim that 1962
September Ember Saturday precedence was inverted was itself wrong: the 1960
code moved the Embers to the week after the third Sunday; the app is
right.) Fixed in this pass:
- 52 Mass orations with doubled saint names; the 06-30 raw @-references
  (second orations of St. Peter); 35 Latin-only fields given English.
- Holy Name Sunday served the Circumcision Mass and office (its ordo key
  pointed at the pre-1960 octave stub): rekeyed to the floating "01-00",
  Mass bound to the complete formulary, office newly imported from DO
  (43 parts). Jan 2-5 ferias pinned to Puer natus (DO's own vide rule).
- Trinity Sunday had the OLD Dominica-I introit; now Benedicta sit.
- Christmas composite entry lacked the Viderunt omnes gradual.
- Missing sequences imported: Victimae paschali (Easter + octave), Stabat
  Mater (Seven Sorrows, Passion Friday), Dies irae (All Souls ×3).
- Four orations sourced from @Commune/C2a were expanded from the wrong
  commune (C2a-1) — re-resolved.
- 231 fields carried literal DO macros ($Per Dominum-family, &Gloria,
  v.-markers) — expanded; Easter gradual's spurious leading alleluia cut.
- 1962 commemoration keys: BVM-Saturdays now commemorate the day's saint
  (246 entries); Jan 5 commemorates S. Telesphorus (01-05cc), not the
  abolished vigil; transferred feasts commemorate the displaced saint
  (137); spurious per-annum-feria commemorations nulled (3,245 — ferias
  per annum are never commemorated under the 1960 rubrics).
- Vigil of Pentecost color white → red, all rites.
- Rite switching audited: every call site passes the user's rite; no
  surface relies on the defaulted parameter.

## Fixed in the December 2026 audit (texts that never reached the reader)
Audit of a whole year (Advent 2026 – Advent 2027, 3 rites, en/es/fr) against
Divinum Officium, after the Mass's Prayers at the Foot of the Altar were found
missing. Both platforms; `OfficeAuditFixesTest` pins each on a day that showed it.
- [wrong-content] French hymns (8,319 hymn-hours a year) and 31 Spanish texts
  separated stanzas with DO's "_" line: the views showed the whole French hymn,
  "_" lines and all, beside the first Latin stanza. Fixed at the source
  (`build_office_spanish.py` / `build_office_monastic.py` `clean_marks`,
  `--clean-only`); the views also split on "_". Unbroken translations that
  match the Latin line for line are cut as the Latin is (Ave maris stella in French).
- [wrong-content] English in the Spanish/French Office: "℣. Glory be to the
  Father…" in Matins responsories (2,100 es / 1,399 fr hour-instances) and the
  collects' English conclusion ("Through Jesus Christ…", every Compline in
  Spanish). The frame now takes the overlay's vernacular (`OfficeFrame.vernacular`).
- [wrong-content] The commemorated office's name (heading `title`, 1,009
  Lauds/Vespers a year) was never drawn: both heading views draw it now, and
  headings wrap (the Holy Saturday Compline rubric was clipped).
- [wrong-content] Monastic Breviary: the antiphon was said twice after its psalm
  (~760 hours a year) — the repeat check now ignores DO's ‡/† and looks past a rubric.
- [wrong-content] Paschaltide: the ℣. inside every short responsory took a
  spurious alleluia (DO leaves it bare); Compline's Custódi nos lacked its
  alleluias and was said in the Easter octave; the invitatory, the psalm and
  canticle antiphons of saints' and Our Lady's offices and Compline's Salva nos
  lacked the Paschal alleluia (DO postprocess_ant).
- [wrong-content] Passiontide: the Venite and the short responsories kept the
  Glória Patri (DO: "Gloria omittitur").
- [wrong-content] Vexilla Regis had the Exaltation's "In hac triúmphi glória"
  in Passiontide and on May 3 (now "Hoc Passiónis témpore" / "Paschále quæ fers
  gáudium", DO's English and French lines too).
- [wrong-content] Prime's short responsory missed the office's own ℣. ([Versum
  Prima]: Holy Family, Precious Blood, Seven Sorrows, Christ the King) and,
  in the older books, the commemoration's doxology (Nat).
- [wrong-content] Epiphany Matins printed "$ant" five times inside Psalm 94.
- [wrong-content] 1960 rubrics: "Jube, Dómine" at Matins and Compline (DO), as
  already at Prime; Compline's "Iube, dómne" misspelt in every book.
- [wrong-content] Lone "_" lines inside collects (St Peter's Chair, St Paul).
- [wrong-content] Our Lady's Saturday office used the weekday's absolution
  and blessings instead of Commune C10's (DO).
- [cosmetic] Empty "Antiphon" headings in the Triduum and Easter octave;
  DO's "!" lines drawn as rubrics (not one-line headings); "!" stanzas inside
  hymns (Vexilla, Pange lingua) drawn as rubrics; the Te Deum's reverences and
  kneeling and the kneeling before Ave maris stella / Veni Creátor; the older
  books' "Extra Chorum … Jube, Dómine" rubric, once per hour.
- [cosmetic] Responsory and hymn columns paired by their ℟./℣. marks
  (`OfficeLines`): a translation that breaks a line in two no longer shifts
  the rest (Epiphany, Quinquagesima, Maundy Thursday; ~400 French responsories).
- Tooling: compare.py checks antiphon endings and the short responsory whole
  with its versicle (golden `ae`/`sr`, Kotlin golden test); do_extract keeps the
  lines before a section title; compare_text draws titles, rubrics, references
  and intoned antiphons and reads the dump's responsory fields.

## Fixed — All Souls (December 2026)
- [blocker] **All Souls** (item 4) was assembled with a feast's frame:
  Glória Patri for Réquiem ætérnam at every hour, Dómine, lábia / Deus, in
  adjutórium / Allelúja and an unwoven invitatory at Matins, the absolution,
  blessings and Tu autem, no Pater noster / A porta ínferi / Requiéscant before
  Dómine, exáudi at Lauds and Vespers, a stray doxology part, no martyrology
  notice at Prime, no short lesson at the older books' Compline. Every hour of
  the day (the 2nd, or the 3rd when the 2nd is a Sunday) is now DO's page in
  Latin, English, Spanish and French for 1960, 1955, Divino Afflatu and the
  Monastic Breviary, with DO's own Matins lessons (St Augustine, 1 Corinthians
  15) and Libera me, doubled antiphons in 1955, DO's evening office per book,
  and Divino Afflatu's Compline of the Dead on the evening before
  (`do_allsouls_extract.py` → `build_office_allsouls.py` → `AllSoulsOffice`,
  2025–2035). `compare_allsouls.py`: 1,452 hour-languages, 0 differing.
- [wrong-content] Monastic Breviary: the English and Spanish martyrology lost
  their first line (the date) and some lessons their title, where the
  translation has a line more than the Latin; restored (align).

## Fixed — the Office of the Dead (December 2026)
- [wrong-content] **Office of the Dead** (item 22) was a hand-built template
  opened unassembled for every book (Tridentine Lauds psalms, "Dómine, lábia"
  and the silent Pater/Ave/Credo, the invitatory not woven, Ps 129/145 and the
  Kýrie in the 1955/1960 books). It is now Divinum Officium's votive office
  (C9) in the book of the reader's Office form — 1960, 1955, Divino Afflatu,
  or the Monastic Breviary — Vespers, Matins and Lauds, every line as DO prints
  it in Latin, English, Spanish and French (`do_dead_extract.py` →
  `build_office_dead.py` → `DeadOffice`), the 1955 single nocturn by weekday.
  Built hours match DO's renders line for line in every book and language;
  `DeadOfficeTest` pins the structure. The old template, its Spanish and
  French part overlays and the assembler's special cases for it are gone.
- [cosmetic] The views no longer repeat an antiphon DO itself prints whole
  after an intoned incipit (1955 Office of the Dead).
- [wrong-content] Monastic Breviary Matins: the "Jube, domne" and blessing
  before each lesson were dropped by the extractor (DO prints them ahead of
  the lesson's title in the same cell), and rubrics with a black word inside
  ("Pater Noster dicitur secreto usque ad Et ne nos…") were drawn as text;
  Compline's French lacked the Indulgéntiam. Table re-rendered and rebuilt
  (1,498 dates); `MonasticOfficeTest` pins the blessings.

## Open — from the December 2026 audit
23. [minor] Spanish has no seasonal line for Vexilla Regis' "O Crux, ave"
    (the app's Spanish keeps "en esta gloria de tu triunfo"); several Spanish
    hymn translations have fewer stanzas than the Latin (Jesu Redemptor
    omnium, Placare Christe, Verbum supernum), whose last Latin stanzas stand alone.
24. **FIXED** — the Saturday-in-Advent Lauds antiphon reads "super nos Deus
    noster" as DO does (office_psalterium Day6 Laudes3).
25. [minor] Pre-1955 Holy Saturday Compline: DO already adds the Paschal
    alleluia (Véspere autem sábbati … allelúja); the app's office is not yet
    Paschal there.

## Open — calendar/ordo layer
16. **FIXED (January 2027)** — ordo_1955: the Mass calendar now takes its days
    from Divinum Officium, as the Office already did
    (`scripts/build_ordo_older.py`, which lists the few days settled by the
    rubrics against it). 341 days of 2024-2030 had another Mass: simples
    won over the weekday, abolished octaves and vigils were still kept, the
    Holy Name was missing, saints sat on Sundays of November, and the week of
    the season was one ahead from 13 January to 16 February 2030.
    The 1955 Office keeps the Seven Sorrows on the Friday of Passion week again
    (`scripts/office_qa/seven_sorrows_1955.py`): only the 1960 code made it a
    commemoration.
17. **FIXED (January 2027)** — ordo_pre1955: the same, 219 days: the octaves of
    the saints, doubles against the greater ferias, moved feasts.
    `SameDayTest` checks in all three calendars that the Mass and the Office
    keep the same day. Three vigils in Advent (St Andrew 2027, St Thomas 2027
    and 2029, before 1955) differ on purpose: the Office is of the feria, the
    Mass of the vigil.
18. **SETTLED (January 2027)** — the two examples no longer hold: 8 December
    before 1955 has the Office of 1863 (Pius IX), and 18 November 1955 its own
    lessons of the Dedication. The older books now agree with Divinum Officium
    hour by hour for two whole years, but for the hours listed with their reasons
    in `OfficeDivinumOfficiumGoldenTest`.

## Open — Missal layer
19. **FIXED (January 2027)** — the second prayers at Mass: the commemorations
    (and before 1955 the prayers of the season) now follow the Collect, Secret
    and Postcommunion in the three books and languages, also in the shared
    text and PDF. `mass_commemorations*.json`, built by
    `scripts/mass_qa/build_commemorations.py`; `MassPlan.prayers` puts them
    together on both platforms; `MassCommemorationsTest` holds the limits and
    known days. 1962: Rubricae generales nn. 106-114, 433-453; 1955: *Cum
    nostra hac aetate*, title III; before: *Additiones et variationes* and
    O'Connell, *The Celebration of Mass* (1940), pp. 130-133, 178-183.
    Where it departs from Divinum Officium (the list is `correct()` in the
    builder): the Greater Litanies also in Easter week and on a Sunday; the
    vigil of the Ascension on a feast; the prayer for the Propagation of the
    Faith always last; before 1955 the Sunday before the octave at the Holy
    Family; no second prayers on Palm Sunday and All Souls; wrong or misspelt
    prayers (St Mark Pope, St Agapitus, St Sabina and others).
    My reading, not settled by a text: no Rogation commemoration in 1955 (the
    decree is silent, Divinum Officium has none); before 1955, on Rogation
    Wednesday, the vigil before the Rogations. The app does not say that in
    1962 a sung Mass keeps only the privileged commemorations.
20. [wrong-content] Tract/alleluia merged into the gradual field with no
    label (Septuagesima's De profundis, Lenten tracts); schema supports
    tractus but data never populates it. ~90 commune "N." saint-name
    placeholders unsubstituted. Nine oration refs carry commemoration
    headings. Christmas m1/m2/m3 Masses all modeled but no UI picker
    (composite 12-25 = third Mass always). Pre-1955 Good Friday
    (Presanctified): **done, no. 27.** Triduum pseudo-formulary slot labels misleading
    ("Introit" over a tract).
21. [minor] Final-QA deferrals (reviewed, consciously not shipped):
    Munda cor meum + the Gospel dialogue absent from the printed Ordinary;
    Kyrie lacks priest/server alternation marks; preface season defaults
    are coarse (the Christmastide flag runs to Candlemas, so late-January
    ferias keep the Nativity preface); **settled:** Advent has no preface of
    its own in 1962 (Rubricae generales 1960, nn. 482-498): the Trinity on its
    Sundays, the common one on weekdays, and Corpus Christi the common one; preces omitted slightly too broadly on the Missal side;
    j/i orthography mixed across texts (Iesus/Jesus); the St Catherine
    confession-guide step count differs from its phase list.

26. [gap] Left from the check of every Mass of 2024-2030 in the three books and
    of 1962 to 2050 (January 2027):
    - **done:** before 1955, the last Gospel is that of the Sunday, greater
      feria, vigil or feast commemorated (259 days of the seven years), after
      the Missal's *Additiones et Variationes* IX (`scripts/mass_qa/last_gospels.py`).
      On 71 days it differs from Divinum Officium on purpose, chiefly because DO
      reads at the end Gospels that are only fitting to a Saint, not strictly
      proper, and passes over some vigils and the Friday of Passion Week.
      Repaired with it: the Rogations commemorated on St Mark transferred (2025,
      2030); the vigil of the Immaculate Conception on a Sunday (2025, now on the
      Saturday); English Gospel headings without the Evangelist's name; misprints
      and mixed i/j in the Latin of the Masses;
    - **done:** the commemorations of the Office on the greater feasts, after the
      Breviary's *Additiones et Variationes* VII
      (`scripts/office_qa/commemorations_older.py`; every feast of the first and
      second class of 2024-2030 was checked against it). Before 1955: no saint at
      Lauds of the Sacred Heart, no simple feast with Trinity Sunday or St
      Joseph's Solemnity; the next day's feast at II Vespers of the Ascension and
      the Assumption, which Divinum Officium passes over (the app also dropped it
      on Easter and Pentecost Tuesday and Corpus Christi); the Sunday with the
      Assumption in 2026 and 2027, also in 1955; St John Cantius on 20 October
      1955;
    - **done:** before 1955, the Sundays that give way to a feast and return on
      the first free weekday: their prayers are the first commemoration (18 days
      of the seven years, `RESUMED` in `build_commemorations.py`), and the Sunday
      within the octave of the Epiphany has its Mass on the Monday;
    - **done:** the Creed on every Sunday, whatever feast is kept; the Seven
      Sorrows in Passion week (1955 and before) white, with Gloria, Creed and Our
      Lady's preface; St Peter in Chains with the preface of the Apostles;
      Rogation Tuesday (2028) with the Mass of the Rogations;
    - **done, in the three books:** the words of a preface that change with the
      day ("Et te in Annuntiatióne", "in hac potíssimum nocte", "hodiérna die")
      and "noctem sacratíssimam" in the Canon of the Easter Vigil
      (`MassPlan.prefaceWords`, `preface_words` in `canon_variants*.json`);
    - looked into and right as they are: no Creed on the Friday after the octave of
      the Ascension; Our Lady's preface for St Damasus; no Lauda Sion on the Sunday
      within the octave of Corpus Christi;
    - `OlderBooksTest` holds these points;
    - the screen with the propers alone shows only the day's own prayers;
    - the calendars of 1955 and before 1955, and every table of the Office, end in
      2030; the calendar of the 1962 Mass goes to 2050.
27. [done] **The ceremonies of Holy Week, in the three books** (`ceremonies.json`,
    `MassPlan.ceremonies`, `HolyWeekTest`): Palm Sunday's blessing, procession and
    hymn; Maundy Thursday's washing of the feet, procession to the altar of repose
    and stripping of the altars; on Good Friday the Solemn Prayers, the adoration of
    the Cross with the whole Reproaches and hymn, and the Communion (before 1955 the
    Mass of the Presanctified); at the Easter Vigil the fire, the candle, the Exsultet,
    the lessons (twelve prophecies before 1955) with their chants and prayers, the
    litany, the font, the promises, and the Lauds or Vespers in the Mass; before 1955
    also the prophecies, font and litany of the Vigil of Pentecost.
    - 1955 and 1962 have the same rite. They differ in the prayer for the Jews on
      Good Friday: 1955 (and before, without the genuflection) "pro pérfidis Judǽis
      … judáicam perfídiam"; the 1962 Missal "pro Judǽis … qui Judǽos étiam", as
      changed in 1959. Divinum Officium's 1960 text of it is the prayer of 2008.
    - Palm Sunday: the Mass shows what changes when it follows the procession (from
      1955 no prayers at the foot of the altar and no last Gospel; before, St John's
      last Gospel in place of Matt 21).
    - The Easter Vigil before 1955 had lost the prayers at the foot of the altar and
      the last Gospel of its Mass; both are there. No Leonine prayers on Maundy
      Thursday before 1955 either.
    - Errors of Divinum Officium not followed, checked in the Missal of 1939: two
      Good Friday prayers without "Omnípotens sempitérne"; St Andrew and St Lawrence
      missing from the Vigil's litany; "ad honórem sua" for "sui" in the blessing of
      the water. Its Vexílla Regis of Good Friday has the verse of Paschaltide; that
      of Passiontide is said (the Missal gives only the first words of the hymn).
    - The prayer for the Emperor and his clause in the Exsultet stand in their place,
      with a note that they are left out.
    - The Chrism Mass is not in the app.
28. [done] **The blessing of candles (2 February) and of ashes (Ash Wednesday), in
    the three books** (`ceremonies.json`, `MassPlan.ceremonyDay`, `HolyWeekTest`).
    Before both, the Missal began these days at the foot of the altar.
    - 2 February goes by the date. 1955 and before have one rite: violet cope, long
      endings, *Exsúrge, Dómine* after the candles are given out, and "Flectámus
      génua" after Septuagesima except on a Sunday. By the rubrics of 1960: white
      cope, short endings, neither of the two, and the candles are held at the
      Gospel and during the whole Canon.
    - Ash Wednesday differs only in the ending of the fourth prayer (long before
      1960, short after).
    - In 1962 the prayers at the foot of the altar are left out after either
      blessing (rubrics of 1960, n. 424): the Mass says so, and keeps them for when
      no blessing goes before.
    - Not as Divinum Officium prints it, after the Missal of 1939: "ut sísterent eum
      Dómino" in the third chant of the procession (DO has no "Dómino"), and the
      plural of the Ash Wednesday antiphon in English and French ("Exáudi nos",
      "réspice nos": DO has "Hear me", "Exaucez-moi"). Two French prayers had words
      missing or doubled, and lacked the crosses of the blessing.
    - The English of the Ash Wednesday prayers is worded anew, in the "Thou" form of
      the rest of the Missal (DO's has "You"). The Spanish is translated from the
      Latin.

## Deliberately out of scope (design decisions, unchanged)
- Antiphon doubling display (pre-1960 incipit-only before canticles).
- Winter/summer Sunday Lauds hymn alternation.
- Votive offices other than the Office of the Dead.
