# French overlay (work in progress — not offered in store builds)

French is the app's third vernacular. It reuses the Spanish overlay
mechanism unchanged: a file `X_fr.json` overlays the asset `X.json` exactly
as `X_es.json` does, with its fields named `*_fr` instead of `*_es`
(both apps read every language through the one schema). A file French
does not have yet is simply absent and the app shows English for it.

French is **released** (December 2026): the language pickers offer it in
store builds, after the Abbey of Le Barroux's permission for its Proper
(see *Provenance and permissions* below).

## What is here, and where it comes from

Everything in this first tranche is a **port of Divinum Officium's French**
(`web/www/{horas,missa}/Francais` of the divinum-officium repository),
matched to the app's data by its Latin. Nothing was machine-translated.

| File | Content | Coverage |
|---|---|---|
| `office_texts_fr.json` | Latin → French for the Office texts both apps assemble (antiphons, chapters, hymns, versicles, responsories, collects, blessings, preces) | every text of a year's Office in the three rites (the last 26 — Pange lingua, O quot undis, octave lessons, two collects — added by hand in `office_texts_fixes_fr.json`, from DO's French or translated from the Latin) |
| `office_lessons_fr.json` (written straight into the asset folders) | Matins lessons and responsories, aligned with `office_lessons.json` | 4,709 of 4,717 texts |
| `psalter_fr.json` | The psalms and canticles, verse for verse | all 202: 169 from DO, and 33 canticles DO has no French for or divides otherwise (`psalter_canticles_fixes_fr.json`), translated from the Latin in Fillion's register |
| `missal_propers_fr.json` | Mass antiphons, orations, sequences | with the readings (`missal_readings_fr.json`), every field a year's Mass shows in the three rites; the 35 DO's French has no line-for-line text for (Holy Week, a few saints' prayers) are in `missal_fixes_fr.json`, composed from DO's French or translated from the Latin (St Luke 22:1-38), and laid over the import |
| `missal_readings_fr.json` | Epistles and Gospels (title lines in the hand missals' form, by rule) | ≈ 93 % of fields |
| `missal_fr.json` | The Ordinary of the Mass: 173 of its 179 lines are DO's French (Ordo, Prefationes, Prayers); 4 complete a DO text, 2 are placeholders; the section headings and the app's own rubrics are translated by hand | complete |
| `ceremonies_fr.json` | The ceremonies of Holy Week and of the pre-1955 Vigil of Pentecost, and the blessing of candles and of ashes | complete: the prayers and chants are DO's French, with its misprints corrected; the seven prayers of the Vigil of Pentecost, which DO has only in Latin, the titles and the rubrics are translated by hand |
| `canon_variants_fr.json` | The proper Communicantes and Hanc igitur | complete, all from DO |
| `marian_antiphons_fr.json` | The four final antiphons with versicle and collect | complete |
| `ordo_names_fr.json` | Calendar titles (feast and feria names) | all 1,184: 1,013 from DO, 171 (what DO lacks or left in Latin) in `ordo_names_fixes_fr.json` |
| `office_names_fr.json` | Saints' names for the "N." of the common collects | every name DO carries |
| `office_doxologies.json` (`fr` field, in the asset folders) | The seasonal hymn doxologies | 6 of 7 |

`martyrology_fr.json` — the Martyrology read at Prime — is DO's French
Martyrology, which keys every entry by the same name as the Latin: 3,201
of the 3,209 entries and all 23 movable announcements matched; the other
eight (leap-year rubrics, three entries DO files under another day) are
in `martyrology_fixes_fr.json`, composed from DO's own wording. DO's
French adds some 300 modern notes the Martyrology does not have
("(aujourd’hui Kayseri en Turquie)"); they are removed, and the calendar
day a Roman date falls on ("(14 décembre)") is kept. DO's credits do not
say where this translation comes from, and those notes show a recent
hand: its provenance is unknown and belongs with the questions below.

A second tranche comes from the received French prayers rather than from
DO alone:

| File | Content | Source |
|---|---|---|
| `prayers_fr.json` | The prayer library: 93 prayers | 774 lines in DO's or the Ordinary's wording; 214 in the received form checked against public-domain prints on archive.org (the 1919 *Manuel des congrégations de la Très Sainte Vierge* for the approved litanies, a 1913 *Nouveau paroissien romain*, the 1865 *Lettres* of St Francis de Sales, *Histoire d'une âme* for St Thérèse's own words); 80 in the received form from memory, not yet checked against a print (Souvenez-vous, Âme du Christ, the Fatima prayer, the litany of the Precious Blood…); 213 translated by hand from the Latin where no received French exists (the litanies of Humility, the Holy Ghost, the Blessed Sacrament and the Faithful Departed, the app's own morning and night prayers, the saints' prayers from other languages) |
| `devotions_fr.json`, `spiritualities_fr.json` | The Cella tab: the Holy Face novena and chaplet, the six spiritualities | Translated for 1.5 from the English and Latin, with the received French wherever a prayer has one; **not yet read by a French speaker**, like the four saints and three prayers added with them |
| `rosary_prayers_fr.json` | The prayers of the Rosary | The received traditional forms ("vous"); Credo, Pater and Ave as DO prints them |
| `mysteries_fr.json` | The fifteen mysteries | Customary names and fruits; the app's own short meditations translated by hand, Gospel quotations in Crampon's wording |
| `stations_fr.json` | The Stations of the Cross | Customary titles; meditations translated by hand; the Stabat Mater stanzas are DO's |
| `confession_examen_fr.json`, `confession_guides_fr.json` | Examination of conscience and guides | Commandments in the old catechism formulas, the received Act of Contrition; the questions and steps translated by hand |
| `daily_psalm_fr.json` | The daily psalm verse | Fillion's psalter (`psalter_fr.json`), verbatim |
| `hours_fr.json` | Hour names, times and introductions | Customary names; introductions translated by hand |

`ui_strings_fr.json` is the interface: the same 979 keys as the Spanish
file, translated by hand from the English wording at the call sites
("vous" to the user, the liturgical vocabulary of the French content
files). Text the code still hard-codes in English, and plural or
word-order assumptions French cannot satisfy from a data file, are listed
in the commit that added it.

`reference_fr.json` and `saints_fr.json` are the
learning pages (the Schola course is `schola/schola_fr.json`, a whole
file checked by `scripts/schola/build_schola.py`), translated by hand from the English: the 42 reference
articles (Scripture quoted in the Crampon and Fillion wording the app
already carries), the 11 saints' pages (prayers reused from
`prayers_fr.json`), and the 10 Latin lessons, rewritten for a French
reader as the Spanish ones were for a Spanish one — comparisons with
French sounds and words, and every pronunciation respelled for French
spelling ("DO-mi-nous", "PA-tèr").

`hours_parts_fr.json` overlays the hour templates themselves (the Office
of the Dead, which opens from its template; the Invitatory, the Benedictus,
the Magnificat, the Nunc dimittis, the Te Deum and the Athanasian Creed,
whose verses the assembled hours take from the templates; and the search
index). `build_office_spanish.py --lang fr` writes it from the same French,
by Latin text, with the psalm verses from `psalter_fr.json` and DO's
Invitatory (`--do-root`). `psalter_fixes_fr.json` supplies the three psalm
lines DO's French files merge or lack (Ps 21:25, 77:1, 84:9).

## Matins lessons: not all of DO's French renders the Vulgate

DO's credits name Fillion for the Old Testament and Crampon for the New,
but its French Matins lessons are a patchwork. Sampling two lessons in
every book shows Fillion/Crampon in most of the Pentateuch, Isaiah,
Jeremiah, Lamentations, Tobit, Judith, Esther, the Maccabees and most of
St Paul; Crampon's 1923 Old Testament, translated from the Hebrew and
printing "Yahweh" where the Latin beside it says *Dóminus*, in Proverbs,
Ezekiel and the minor prophets (80 lessons contain "Yahweh"); and a modern
liturgical translation (the wording of the AELF lectionary, © AELF) in the
Books of Kings, Job, Sirach, Ecclesiastes, Wisdom, the Catholic Epistles,
Hebrews, the Apocalypse and others. By book, some 750 of the 1,882
Scripture lessons (about 40 %) are in the latter two groups. The Office of
the Dead's nine lessons from Job are the modern text in DO and are left in
English in its template for that reason. Replacing these with Fillion's
Vulgate translation (public domain; the whole Bible is at
jesusmarie.free.fr, as PDFs) is the remaining fix.

Working files that are **not** bundled: `office_texts_fixes_fr.json` (hand
corrections and the few texts whose wording in the app differs from DO's,
applied last by the builder), `office_lessons_missing_fr.json` and
`ordo_names_missing_fr.json` (what DO's French lacks and the fixes file does not cover — empty now; the to-do list for
hand translation).

## The Monastic Breviary (1963)

`office_monastic_fr.json` (both asset folders, built by
`scripts/office_qa/build_office_monastic.py`) is the French of the monastic
Office. Its sources, in order: hand translations in
`office_monastic_fixes_fr.json` (Latin → French; Scripture in Fillion's
register); the French the apps already give the same Latin (the psalter,
`office_texts_fr.json`, the lesson tables); for the Rule of St Benedict read
at Prime, `regula_fixes_fr.json`: the Rule in Cluny's translation of 1689
("Règle de saint Benoît, traduite par un moine bénédictin", Rusand, 1824,
public domain, from French Wikisource), cut to Divinum Officium's daily
portions. Its Bible references in parentheses and footnote marks are dropped
(they are not in the Latin); one slip of the 1689 text is corrected (Compline's
third psalm is the 133rd, which it gives as "le 123"); the cuts between
days were checked against the Latin, two of them falling inside a French
sentence (01-09/01-10, 01-26/01-27). Then DO's French column, never its
English fallback.

## Provenance and permissions

Divinum Officium's own credits (`web/www/horas/Help/credits.html`) give the
sources of its French:

- **Psalter and Old Testament:** Fillion's Bible and his *Psautier du
  Bréviaire romain* (L.-Cl. Fillion, d. 1927) — public domain.
- **New Testament:** Crampon's translation (A. Crampon, d. 1894), with
  *tu* changed to *vous* — public domain.
- **Proper of the Mass:** « Les traductions du propre en français sont
  l’œuvre et la propriété de l’Abbaye Sainte-Madeleine du Barroux. » The
  abbey contributed its translations to Divinum Officium; they remain the
  abbey's property.
- **Ordinary of the Mass:** from Sancta Missa (sanctamissa.org), with
  rubrics from introibo.fr.
- **Hymns and other liturgical texts:** from introibo.fr.
- **The rest of the Office:** the *Bréviaire romain latin-français*,
  Labergerie, 1956.

**Permission (7 December 2026).** Éditions Sainte-Madeleine, for the
abbey, gave permission to reproduce its French translations of the Proper
of the Mass in Introibo, on condition that the app say:

> Traduction française du Propre © Abbaye Sainte-Madeleine du Barroux,
> avec son aimable autorisation. Tous droits réservés.

That line, in each interface language (`settings.license.barroux`), stands
under the abbey's name in the Licenses section of Settings on both
platforms; keep it there, word for word, as long as the Proper is used.
On that basis `released` is now on for French.

The other modern layers (the Office texts of the *Bréviaire romain
latin-français*, Labergerie 1956, and the hymns and texts of introibo.fr)
are reproduced, as Divinum Officium publishes them, with their credit
(`settings.license.fr_sources`). No current rights holder could be traced:
the 1956 publisher seems to have closed, and introibo.fr shows only an
empty server listing (December 2026). Should either come forward and
object, replace that layer from a public-domain source (Dom Guéranger's
*L'Année liturgique*, d. 1875, translates the whole Proper of the Mass and
much of the Office).

Note also that *introibo.fr* is an established French traditional-liturgy
site with the same name as this app.

## Coverage

Nothing the apps show is left in English when French is chosen. Measured on
2026-12-06 by dumping the apps in English and in French
(`SpanishAuditDump` with `SPANISH_AUDIT_LANG`, `ContentAuditDump` with
`CONTENT_AUDIT_LANG`) and comparing every vernacular field: the Office and
the Mass of every day of a year in the 1962, 1955 and pre-1955 books (some
780,000 fields), the day names, the monastic Office (every text), the
prayers and litanies, the Missal's Ordinary, devotions, courses, reference
and saints. What reads the same in both is Latin by design (prayer and
Mass-part titles, the Martyrology's Roman dates, the mysteries' names,
Latin part labels) or the same word in both languages ("Conclusion").
The calendar titles, the last Mass fields, the Holy Week texts and the
eight Matins lessons once listed here were translated by hand
(`ordo_names_fixes_fr.json`, `missal_fixes_fr.json`,
`office_lessons_fixes_fr.json`).

How the Mass French is matched (`import_french.py missal`): DO's French and
Latin Mass files are paired line by line; DO's Commons (horas/*/Commune,
which its Mass reads but the dumps do not carry) are paired section by
section; DO's own rendering of each saint's collect, secret and
postcommunion (`dodump.pl … missaprayers`, the Common's prayer with the
saint's name filled in) is paired too; the Commons' "N." lines become
patterns that take the saint's name from the Mass's Latin and give it in
French (`office_names_fr.json`, `NAMES_EXTRA`); and the Paschal
"(Allelúja, allelúja.)" of the Commons is matched with or without its
brackets.

The saints' Mass prayers themselves were put right on the Latin and English
side first (`scripts/fix_mass_prayers.py`, then `fix_mass_prayers_es.py` for
the Spanish): the import had filled the Commons' "N." in the wrong case or
not at all, taken secrets and postcommunions from the wrong Mass of the
Common, and appended stray second collects; each now reads as DO renders it
for the 1962 Missal, with the few names DO itself leaves in the wrong case
corrected by hand.

The other proper parts (Introit, Lesson, Gradual, Gospel, Offertory,
Communion, Sequence) were then checked the same way against DO's
`missaparts` rendering (`scripts/fix_mass_parts.py`): some 600 had been
taken from the wrong Mass of the Common or cut short, 148 Masses lacked
their Gradual, and the seasonal forms of the Gradual (`gradualeP` in
Paschaltide, `tractus` from Septuagesima) are now carried where the feast
can fall in that season and chosen by the Mass as DO does. The French
import reads both new fields, DO's rendered parts, the Requiem's Latin
(horas Commune C9) against its French (missa Votive/Defunctorum), and,
for a part DO divides into other lines, the French of a section with the
same Latin words taken whole.

`missal_fr.json` and `canon_variants_fr.json` were aligned by hand against
DO's Ordo files (which are not line-aligned with the Latin) and are edited
in place; the other files are regenerated by the scripts below.

## Rebuilding

    DO=/path/to/divinum-officium          # a checkout, read as data only
    export DO_ROOT=$DO
    mkdir -p /tmp/dofr /tmp/doen
    for L in Francais English; do
      d=/tmp/dofr; [ $L = English ] && d=/tmp/doen
      DO_LANG2=$L            perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960"   psalt   > $d/psalt.json
      DO_LANG2=$L DO_DOW=6   perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960"   psalt   > $d/psalt_sat.json
      DO_LANG2=$L            perl scripts/office_qa/dodump.pl "Reduced - 1955"        psalt   > $d/psalt_1955.json
      DO_LANG2=$L            perl scripts/office_qa/dodump.pl "Divino Afflatu - 1954" psalt   > $d/psalt_pre1955.json
      DO_LANG2=$L            perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960"   commune > $d/commune.json
      for v in "Rubrics 1960 - 1960:1962" "Reduced - 1955:1955" "Divino Afflatu - 1954:pre1955"; do
        DO_LANG2=$L perl scripts/office_qa/dodump.pl "${v%%:*}" propers > $d/propers_${v##*:}.json
        DO_LANG2=$L perl scripts/office_qa/dodump.pl "${v%%:*}" missa   > $d/missa_${v##*:}.json
      done
    done

    # every Latin text the apps render in a year (English dump of the Office)
    #   OFFICE_JSON_DIR=/tmp/appqa OFFICE_JSON_FULL=1 gradle :app:testDebugUnitTest --tests '*OfficeJsonDump*' --rerun
    python3 scripts/office_qa/collect_latin.py /tmp/appqa /tmp/office_latin.json

    python3 scripts/build_office_spanish.py --lang fr --do-es /tmp/dofr --do-en /tmp/doen --targets /tmp/office_latin.json
    # the saints' Mass prayers as DO renders them (Latin + French)
    DO_LANG2=Francais perl scripts/office_qa/dodump.pl "Rubrics 1960 - 1960" missaprayers > /tmp/dofr/missaprayers_1962.json
    python3 scripts/import_french.py --do $DO --dumps /tmp/dofr            # psalter, missal, marian, names
    python3 scripts/office_qa/do_lessons_extract.py --do $DO --out /tmp/dolessons --langs Francais ...
    python3 scripts/office_qa/build_office_lessons.py --src /tmp/dolessons   # writes office_lessons_{es,fr}.json
    python3 scripts/office_qa/build_office_doxologies.py --do $DO
    python3 scripts/sync_french_assets.py                                  # validates, then copies into both apps

To see what is still English in French mode, dump the Office twice
(`OFFICE_JSON_LANG=fr` and without) and compare the vernacular fields.
