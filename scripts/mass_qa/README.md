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

Categories: structural (psalm42, versiculi, aufer, introit_gp, gloria, credo,
preface, communicantes, hanc, lavabo_gp, agnus_req, qui_dixisti, dismissal,
blessing, last_gospel, leonine), chant shape, Ember lessons, commemorations,
and `text_*` (word-sequence similarity < 0.80 per proper). Some differences are
deliberate (see the comments in `MassRubrics`); DO also uses a few prefaces
the 1962 Missal does not have (Advent, Dedication, St John Baptist,
Blessed Sacrament).
