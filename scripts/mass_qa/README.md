# Mass QA against Divinum Officium

Compares the Mass the app assembles with Divinum Officium's (DO) `missa.pl`,
day by day, for a liturgical year.

1. Render DO (needs a DO checkout and perl):

       scripts/mass_qa/do_missa.py --do ~/divinum-officium --out /tmp/mq/do_1962_English \
           --start 2026-11-29 --end 2027-11-27 2026-12-25@3 2027-03-25@2

   `--version 1955|pre1955` and `--lang Espanol|Francais` render the other rites
   and the vernacular columns.

2. Dump the app's Mass (the real Android builders, both the screen and the
   share/PDF walk) for the same days:

       cd android && MASS_AUDIT_OUT=/tmp/mq/app MASS_AUDIT_RITES=1962 \
           ANDROID_HOME=/opt/android-sdk gradle :app:testDebugUnitTest --tests '*MassAuditDump*'

   (`MASS_AUDIT_START` / `MASS_AUDIT_END` change the range; the test is a no-op
   without `MASS_AUDIT_OUT`.)

3. Compare:

       scripts/mass_qa/compare.py --do /tmp/mq/do_1962_English --app /tmp/mq/app/1962 [--summary]
       scripts/mass_qa/show.py /tmp/mq/do_1962_English /tmp/mq/app/1962 2027-05-01 introit,collect,chant

4. The iOS data layer assembles the same Mass (`Introibo/Data/MassPlan.swift`);
   dump it with the Linux toolchain and compare it with the Android dump:

       scripts/office_qa/ios_parity/build.sh /tmp/iosb
       (cd /tmp/iosb && MASS_JSON_DIR=/tmp/mq/ios OFFICE_JSON_START=2026-11-29 \
           OFFICE_JSON_END=2027-11-27 LD_LIBRARY_PATH=... ./harness)
       scripts/mass_qa/diff_parity.py /tmp/mq/ios/1962 /tmp/mq/app/1962

5. `fix_mass_data.py MQ_DIR [APP_DIR/1962]` re-applies the data repairs made from
   DO (formularies, rite-specific rules, the Holy Thursday Canon, the Ember
   lessons, the super populum, the Pentecost sequence, oration conclusions);
   it needs the 1962 renders in English, Espanol and Francais and the 1955
   English one (`--version 1955`), and is idempotent. `do_formulary.py` reads
   a formulary out of a rendered day.

6. `fix_older_masses.py EV_DIR` adds the Masses and chants only the 1955 and
   pre-1955 books have, and the repairs found by the comparison of 2024-2030 in
   all three books. It needs renders of the days it names (`EV_DIR/<version>_<lang>/`,
   written by `do_missa.py --out`) and is idempotent. The calendars themselves
   are built by `scripts/build_ordo_older.py`.

7. `build_commemorations.py EV_DIR` writes `mass_commemorations*.json`, the
   second prayers of every day in the three books, from renders of every day
   (`EV_DIR/<version>`; its heading has the details), with `commemoration_names.py` (the names in Latin,
   English, Spanish and French) and `commemoration_texts.py` (our own
   translations and corrections). It also gives an ending to the prayers of the
   Masses that had none, and fills the texts without a translation. Idempotent.
   `last_gospels.py` (used by it) holds the rule of the pre-1955 Missal for the
   last Gospel, with its Latin, and names the day's Gospel under `last_gospels`.

8. `ceremonies.json` (with `ceremonies_es.json` and `ceremonies_fr.json`) holds the
   ceremonies of Holy Week and of the pre-1955 Vigil of Pentecost, and the blessing of
   candles and of ashes: `sections`, in the format of `missal.json`, and `plan`, which
   says for each rite and day (2 February by its date, the others by the season) what
   stands before the Mass, after the Gospel, before the Postcommunion and after the
   Mass. It is edited by hand, like `missal.json`; nothing rebuilds it.
   The Latin is DO's (`missa.pl`, the 1955 and the pre-1955 versions), corrected
   from a Missal of 1939; the English and French are DO's, corrected; `contents` is
   the name of a part in the list at the top of the Missal. The differences from
   DO are in `docs/office-qa-register.md`, nos. 27 and 28.
   `scripts/validate_spanish.py` and `HolyWeekTest` check that it is complete.

Categories: structural (psalm42, versiculi, aufer, introit_gp, gloria, credo,
preface, communicantes, hanc, lavabo_gp, agnus_req, qui_dixisti, dismissal,
blessing, last_gospel (also its text), leonine), chant shape, Ember lessons, second prayers
(second_prayers_number, _text, _endings),
and `text_*` (word-sequence similarity < 0.80 per proper). Some differences are
deliberate (see the comments in `MassPlan`); DO also uses a few prefaces
the 1962 Missal does not have (Advent, Dedication, St John Baptist,
Blessed Sacrament): see nn. 482-498 of the 1960 rubrics.
