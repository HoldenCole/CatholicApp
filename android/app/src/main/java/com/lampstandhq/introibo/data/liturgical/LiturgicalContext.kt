package com.lampstandhq.introibo.data.liturgical

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import com.lampstandhq.introibo.storage.settings.PenanceDiscipline
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------------------
// Enums
// ---------------------------------------------------------------------------

enum class LiturgicalSeason(val key: String) {
    ADVENT("advent"),
    CHRISTMAS("christmas"),
    LENT("lent"),
    PASSION("passion"),
    PENTECOST("pentecost"),
    EASTER("easter"),
    PER_ANNUM("perAnnum"),
    /** Septuagesima to the day before Ash Wednesday (violet; not Lent). */
    SEPTUAGESIMA("septuagesima"),
}

enum class LiturgicalColour(val key: String) {
    VIOLET("violet"),
    ROSE("rose"),
    WHITE("white"),
    RED("red"),
    GREEN("green"),
    BLACK("black");

    companion object {
        /**
         * Resolves an ordo `color` string (as stored in ordo.json) to a colour.
         * Unknown strings fall back to [GREEN] (ferial per annum), mirroring the
         * iOS `LiturgicalColour.from(ordoColor:)` so calendar cells never crash
         * on an unexpected value.
         */
        fun from(key: String): LiturgicalColour =
            entries.firstOrNull { it.key == key } ?: GREEN
    }
}

enum class MysterySet(val key: String) {
    JOYFUL("joyful"),
    SORROWFUL("sorrowful"),
    GLORIOUS("glorious");

    val latinName: String
        get() = when (this) {
            JOYFUL -> "Mystéria Gaudiósa"
            SORROWFUL -> "Mystéria Dolorósa"
            GLORIOUS -> "Mystéria Gloriósa"
        }

    val englishName: String
        get() = when (this) {
            JOYFUL -> ContentStore.uiString("rosary.set.joyful", "Joyful Mysteries")
            SORROWFUL -> ContentStore.uiString("rosary.set.sorrowful", "Sorrowful Mysteries")
            GLORIOUS -> ContentStore.uiString("rosary.set.glorious", "Glorious Mysteries")
        }
}

enum class MarianAntiphon(val key: String) {
    ALMA("alma"),
    AVE("ave"),
    REGINA("regina"),
    SALVE("salve"),
    SUPPRESSED("suppressed");

    val title: String
        get() = when (this) {
            ALMA -> "Alma Redemptóris Mater"
            AVE -> "Ave Regína Cælórum"
            REGINA -> "Regína Cæli"
            SALVE -> "Salve Regína"
            SUPPRESSED -> ""
        }

    /** Whether the antiphon is suppressed (Triduum — no Marian antiphon at Compline). */
    val isSuppressed: Boolean get() = this == SUPPRESSED
}

data class Penance(
    val title: String,
    val latin: String,
    val desc: String,
    val rubric: String,
    val strict: Boolean,
) {
    /** A holy day of precept or a solemnity, on which the law of abstinence
     *  ceases even on a Friday ("next obligation" must skip it). */
    val liftsAbstinence: Boolean get() = latin == "Festum de Præcépto" || latin == "Sollémnitas"
}

// ---------------------------------------------------------------------------
// LiturgicalContext
// ---------------------------------------------------------------------------

data class LiturgicalContext(
    val date: LocalDate,
    val season: LiturgicalSeason,
    val colour: LiturgicalColour,
    val latinName: String,
    val englishName: String,
    val feriaLatin: String,
    val feriaEnglish: String,
    val dayOfWeek: Int,       // 0 = Sunday ... 6 = Saturday
    val isSunday: Boolean,
    val isFriday: Boolean,
    val isLent: Boolean,
    val marian: MarianAntiphon,
    val mystery: MysterySet,
    val penance: Penance,

    val properSlug: String?,
    val temporalKey: String? = null,

    // Key dates of the liturgical year
    val easter: LocalDate,
    val ashWednesday: LocalDate,
    val pentecost: LocalDate,
    val trinitySunday: LocalDate,
    val firstAdvent: LocalDate,
    /** The rite the context was built for (the Ember-day reckoning differs). */
    val rite: MissalRite = MissalRite.RITE_1962,
) {
    companion object {

        fun current(): LiturgicalContext = forDate(LocalDate.now())

        /**
         * Build the full liturgical context for [now].
         * Direct port of LiturgicalContext.for(date:) in the iOS codebase.
         */
        fun forDate(
            now: LocalDate,
            discipline: PenanceDiscipline = PenanceDiscipline.DISCIPLINE_1962,
            rite: MissalRite = MissalRite.RITE_1962,
        ): LiturgicalContext {
            val year = now.year

            // Feast anchors
            val easter = Computus.easterSunday(year)
            val ashWed = easter.addDays(-46)
            val passionStart = easter.addDays(-14)   // Passion Sunday
            val holyWed = easter.addDays(-4)
            val pentecost = easter.addDays(49)
            val trinity = easter.addDays(56)
            val firstAdvent = Computus.firstSundayOfAdvent(year)
            val christmas = LocalDate.of(year, 12, 25)
            val candlemas = LocalDate.of(year, 2, 2)
            // 1960 rubrics: Christmastide runs to 13 January (the Baptism of
            // the Lord); Septuagesima begins nine weeks before Easter.
            val christmastideEnd = LocalDate.of(year, 1, 13)
            val septuagesima = easter.addDays(-63)

            // ---- Season detection ----
            val season: LiturgicalSeason
            val colour: LiturgicalColour
            val latinName: String
            val englishName: String

            if (now.isSameOrAfter(firstAdvent) && now.isSameOrBefore(christmas.addDays(-1))) {
                season = LiturgicalSeason.ADVENT
                colour = LiturgicalColour.VIOLET
                latinName = "Tempus Advéntus"
                englishName = ContentStore.uiString("calendar.season.advent", "Advent")
            } else if (now.isSameOrAfter(christmas) || now.isSameOrBefore(christmastideEnd)) {
                season = LiturgicalSeason.CHRISTMAS
                colour = LiturgicalColour.WHITE
                latinName = "Tempus Nativitátis"
                englishName = ContentStore.uiString("calendar.season.christmastide", "Christmastide")
            } else if (now.isSameOrAfter(ashWed) && now.isSameOrBefore(easter.addDays(-1))) {
                if (now.isSameOrAfter(passionStart)) {
                    season = LiturgicalSeason.PASSION
                    colour = LiturgicalColour.VIOLET
                    latinName = "Tempus Passiónis"
                    englishName = ContentStore.uiString("calendar.season.passiontide", "Passiontide")
                } else {
                    season = LiturgicalSeason.LENT
                    colour = LiturgicalColour.VIOLET
                    latinName = "Quadragésima"
                    englishName = ContentStore.uiString("calendar.season.lent", "Lent")
                }
            } else if (now.isSameOrAfter(septuagesima) && now.isBefore(ashWed)) {
                season = LiturgicalSeason.SEPTUAGESIMA
                colour = LiturgicalColour.VIOLET
                latinName = "Tempus Septuagésimæ"
                englishName = ContentStore.uiString("calendar.season.septuagesima", "Septuagesima")
            } else if (now.isSameDay(pentecost)) {
                season = LiturgicalSeason.PENTECOST
                colour = LiturgicalColour.RED
                latinName = "Pentecóste"
                englishName = ContentStore.uiString("calendar.season.pentecost", "Pentecost")
            } else if (now.isSameOrAfter(easter) && now.isSameOrBefore(trinity.addDays(-1))) {
                season = LiturgicalSeason.EASTER
                colour = LiturgicalColour.WHITE
                latinName = "Tempus Paschále"
                englishName = ContentStore.uiString("calendar.season.eastertide", "Eastertide")
            } else if (now.isSameOrAfter(trinity)) {
                season = LiturgicalSeason.PER_ANNUM
                colour = LiturgicalColour.GREEN
                latinName = "Tempus post Pentecósten"
                englishName = ContentStore.uiString("calendar.season.time_after_pentecost", "Time after Pentecost")
            } else {
                season = LiturgicalSeason.PER_ANNUM
                colour = LiturgicalColour.GREEN
                latinName = "Tempus post Epiphaníam"
                englishName = ContentStore.uiString("calendar.season.time_after_epiphany", "Time after Epiphany")
            }

            // ---- Day-of-week ----
            // java.time DayOfWeek: MONDAY=1 ... SUNDAY=7
            // Convert to 0=Sun..6=Sat to match the iOS calendar convention.
            val dow = dayOfWeekIndex(now)
            val isSunday = dow == 0
            val isFriday = dow == 5
            val isLent = (season == LiturgicalSeason.LENT || season == LiturgicalSeason.PASSION)

            // ---- Marian antiphon ----
            // Boundary rules (Breviary of Pius V, 1569; 1962 rubrics):
            //  - Alma: from First Vespers of Advent I (= Saturday before Advent I)
            //    through Compline of Feb 1. Feb 2 (Candlemas) belongs to Ave.
            //  - Ave: from Compline of Feb 2 through Compline of Holy Wednesday.
            //  - Triduum (Maundy Thu / Good Fri / Holy Sat): no Marian antiphon
            //    is said at Compline (suppressed).
            //  - Regina Caeli: Easter Sunday through the day before Trinity Sunday.
            //  - Salve: Trinity Sunday through Friday before Advent I.
            val triduumStart = easter.addDays(-3)    // Maundy Thursday
            val triduumEnd = easter.addDays(-1)      // Holy Saturday
            val almaStart = firstAdvent.addDays(-1)  // Saturday before Advent I (First Vespers)
            val marian: MarianAntiphon = if (now.isSameOrAfter(triduumStart) && now.isSameOrBefore(triduumEnd)) {
                MarianAntiphon.SUPPRESSED   // Triduum: no Marian antiphon at Compline
            } else if (now.isSameOrAfter(almaStart) || now.isSameOrBefore(candlemas.addDays(-1))) {
                MarianAntiphon.ALMA
            } else if (now.isSameOrAfter(candlemas) && now.isSameOrBefore(holyWed)) {
                MarianAntiphon.AVE
            } else if (now.isSameOrAfter(easter) && now.isSameOrBefore(trinity.addDays(-1))) {
                MarianAntiphon.REGINA
            } else {
                MarianAntiphon.SALVE
            }

            // ---- Rosary mystery for today ----
            // Traditional schedule (no Luminous):
            //   Sun/Wed/Sat: Glorious   Mon/Thu: Joyful   Tue/Fri: Sorrowful
            // With seasonal overrides on Sunday:
            //   Advent Sunday    -> Joyful
            //   Lent/Passion Sun -> Sorrowful
            val byDow = listOf(
                MysterySet.GLORIOUS, MysterySet.JOYFUL, MysterySet.SORROWFUL,
                MysterySet.GLORIOUS, MysterySet.JOYFUL, MysterySet.SORROWFUL,
                MysterySet.GLORIOUS,
            )
            var mystery = byDow[dow]
            if (isSunday && season == LiturgicalSeason.ADVENT) mystery = MysterySet.JOYFUL
            if (isSunday && isLent) mystery = MysterySet.SORROWFUL

            // ---- Penance (discipline-aware) ----
            val penance = computePenance(
                discipline, season, dow, isSunday, isFriday, isLent,
                now, easter, pentecost, firstAdvent, rite,
            )

            val temporal = computeTemporalKey(
                now, easter, ashWed, pentecost, trinity, firstAdvent, christmas,
            )

            return LiturgicalContext(
                date = now,
                season = season,
                colour = colour,
                latinName = latinName,
                englishName = englishName,
                feriaLatin = feriaLatinNames[dow],
                feriaEnglish = feriaEnglishNames[dow],
                dayOfWeek = dow,
                isSunday = isSunday,
                isFriday = isFriday,
                isLent = isLent,
                marian = marian,
                mystery = mystery,
                penance = penance,
                properSlug = ProperCalendar.properSlug(now, rite = rite),
                temporalKey = temporal,
                easter = easter,
                ashWednesday = ashWed,
                pentecost = pentecost,
                trinitySunday = trinity,
                firstAdvent = firstAdvent,
                rite = rite,
            )
        }

        private fun computeTemporalKey(
            date: LocalDate, easter: LocalDate, ashWed: LocalDate,
            pentecost: LocalDate, trinity: LocalDate,
            firstAdvent: LocalDate, christmas: LocalDate,
        ): String? {
            val septuagesima = ashWed.minusDays(17)

            // Easter season
            if (date >= easter && date < pentecost.plusDays(7)) {
                val days = ChronoUnit.DAYS.between(easter, date).toInt()
                return "pasc${days / 7}-${days % 7}"
            }

            // Lent: Quad1-0 = 1st Sunday of Lent
            val firstSunLent = ashWed.plusDays(4) // Ash Wed is always Wednesday
            if (date >= firstSunLent && date < easter) {
                val days = ChronoUnit.DAYS.between(firstSunLent, date).toInt()
                return "quad${days / 7 + 1}-${days % 7}"
            }

            // Pre-Lent (Septuagesima through Sat before 1st Lent Sunday)
            if (date >= septuagesima && date < firstSunLent) {
                val days = ChronoUnit.DAYS.between(septuagesima, date).toInt()
                return "quadp${days / 7 + 1}-${days % 7}"
            }

            // Advent
            if (date >= firstAdvent && date < christmas) {
                val days = ChronoUnit.DAYS.between(firstAdvent, date).toInt()
                return "adv${days / 7 + 1}-${days % 7}"
            }

            // After Pentecost
            if (date >= trinity && date < firstAdvent) {
                val days = ChronoUnit.DAYS.between(trinity, date).toInt()
                return "pent%02d-%d".format(days / 7 + 1, days % 7)
            }

            // After Epiphany
            val epiphany = LocalDate.of(date.year, 1, 6)
            var epi1Sun = epiphany
            while (epi1Sun.dayOfWeek != java.time.DayOfWeek.SUNDAY) epi1Sun = epi1Sun.plusDays(1)
            if (date >= epi1Sun && date < septuagesima) {
                val days = ChronoUnit.DAYS.between(epi1Sun, date).toInt()
                return "epi${days / 7 + 1}-${days % 7}"
            }

            // Christmas to Epiphany
            if (date >= christmas || date < epi1Sun) {
                if (date >= christmas) {
                    val days = ChronoUnit.DAYS.between(christmas, date).toInt()
                    return "nat$days"
                }
            }

            return null
        }

        // ---- Discipline-aware penance ----

        internal fun computePenance(
            discipline: PenanceDiscipline,
            season: LiturgicalSeason, dow: Int,
            isSunday: Boolean, isFriday: Boolean, isLent: Boolean,
            date: LocalDate, easter: LocalDate, pentecost: LocalDate,
            firstAdvent: LocalDate, rite: MissalRite = MissalRite.RITE_1962,
        ): Penance {
            val isSaturday = dow == 6
            val isWednesday = dow == 3
            if (isSunday) return Penance(ContentStore.uiString("penance.sunday.title", "Day of the Lord"), "Dies Domínica",
                ContentStore.uiString("penance.sunday.desc", "No obligation of fasting or abstinence. Rest in the Lord and attend Holy Mass."),
                "℟. Domínica", false)

            // Holy days of precept (CIC 1917 c.1247 §1): abstinence and fast
            // cease outside Lent (c.1252 §4). Under the "1962" setting's later
            // rule (CIC 1983 c.1251) abstinence ceases on any solemnity, Lent
            // included; a Lenten one keeps the Lenten fast card below.
            val feast = feastLiftingAbstinence(date, easter, discipline)
            if (feast != null && !isLent) {
                return if (feast == AbstinenceFeast.PRECEPT)
                    Penance(ContentStore.uiString("penance.precept.title", "Holy Day of Obligation"), "Festum de Præcépto",
                        ContentStore.uiString("penance.precept.desc", "Attend Holy Mass. The law of abstinence does not bind today, even on a Friday."),
                        "℟. Festum de Præcépto", false)
                else
                    Penance(ContentStore.uiString("penance.solemnity.title", "Solemnity"), "Sollémnitas",
                        ContentStore.uiString("penance.solemnity.desc", "The law of abstinence does not bind on a solemnity, even on a Friday."),
                        "℟. Sollémnitas", false)
            }

            if (discipline != PenanceDiscipline.DISCIPLINE_1962 &&
                isEmberDate(date, easter, pentecost, firstAdvent, dow, rite)) {
                val desc = if (discipline == PenanceDiscipline.STRICT)
                    ContentStore.uiString("penance.ember.desc_strict", "Fast (one full meal, no upper age limit) and complete abstinence from flesh-meat.")
                else ContentStore.uiString("penance.ember.desc_1917", "Fast (one full meal and two collations, ages 21–59) and abstinence from flesh-meat.")
                return Penance(ContentStore.uiString("penance.ember.title", "Ember Day: Fast & Abstinence"), "Quattuor Témporum", desc,
                    "℟. Quattuor Témporum", true)
            }
            if (discipline != PenanceDiscipline.DISCIPLINE_1962 &&
                isVigilFast(date, pentecost)) {
                val desc = if (discipline == PenanceDiscipline.STRICT)
                    ContentStore.uiString("penance.vigil.desc_strict", "Fast (one full meal, no upper age limit) and abstinence.")
                else ContentStore.uiString("penance.vigil.desc_1917", "Fast (one full meal and two collations, ages 21–59) and abstinence.")
                return Penance(ContentStore.uiString("penance.vigil.title", "Vigil: Fast & Abstinence"), "Vigília: Ieiúnium", desc,
                    "℟. Vigília", true)
            }
            if (isLent) {
                val fastDesc = if (discipline == PenanceDiscipline.STRICT)
                    ContentStore.uiString("penance.lent.fast_strict", "Fast: one full meal (no upper age limit). Two small collations permitted.")
                else ContentStore.uiString("penance.lent.fast_1917", "Fast: one full meal and two small collations (ages 21–59).")
                // Ash Wednesday: fast and abstinence in every discipline.
                if (date == easter.minusDays(46)) return Penance(
                    ContentStore.uiString("penance.ash_wednesday.title", "Ash Wednesday: Fast & Abstinence"),
                    "Feria Quarta Cínerum",
                    ContentStore.uiString("penance.lent_friday.desc", "{0} Complete abstinence from flesh-meat.").replace("{0}", fastDesc),
                    "℟. Feria Quarta Cínerum", true)
                if (isFriday && !(discipline == PenanceDiscipline.DISCIPLINE_1962 && feast != null))
                    return Penance(ContentStore.uiString("penance.lent_friday.title", "Lenten Friday: Fast & Abstinence"),
                    "Feria Sexta in Quadragésima",
                    ContentStore.uiString("penance.lent_friday.desc", "{0} Complete abstinence from flesh-meat.").replace("{0}", fastDesc),
                    "℟. Quadragésima · Feria Sexta", true)
                if (isSaturday && discipline != PenanceDiscipline.DISCIPLINE_1962)
                    return Penance(ContentStore.uiString("penance.lent_saturday.title", "Lenten Saturday: Fast & Abstinence"),
                        "Sábbato in Quadragésima",
                        ContentStore.uiString("penance.lent_saturday.desc", "{0} Abstinence from flesh-meat (Saturday Lenten abstinence, 1917 Code).").replace("{0}", fastDesc),
                        "℟. Quadragésima · Sábbato", true)
                return Penance(ContentStore.uiString("penance.lent_fast.title", "Lenten Fast"), "Ieiúnium Quadragesimále",
                    ContentStore.uiString("penance.lent_fast.desc", "{0}").replace("{0}", fastDesc),
                    "℟. ${feriaLatinNames[dow]} in Quadragésima", true)
            }
            if (season == LiturgicalSeason.ADVENT) {
                if (discipline == PenanceDiscipline.STRICT && (isWednesday || isFriday))
                    return Penance(ContentStore.uiString("penance.advent_fast.title", "Advent Fast & Abstinence"), "Ieiúnium et Abstinéntia in Advéntu",
                        ContentStore.uiString("penance.advent_fast.desc", "Fast (one full meal, no upper age limit) and abstinence from flesh-meat (pre-1953 Advent discipline)."),
                        "℟. ${feriaLatinNames[dow]} in Advéntu", true)
                // 1917 and 1962: Advent binds only on its Fridays (CIC 1917
                // c.1252 §1 has no Advent Saturday abstinence).
                if (isFriday) return Penance(ContentStore.uiString("penance.friday.title", "Friday Abstinence"), "Feria Sexta",
                    ContentStore.uiString("penance.friday.desc", "Abstain from the flesh of warm-blooded animals, in memory of the Passion of Our Lord."),
                    "℟. Feria Sexta", false)
                return Penance(ContentStore.uiString("penance.advent_season.title", "Advent: Penitential Season"), "Tempus Advéntus",
                    ContentStore.uiString("penance.advent_season.desc", "A penitential season. Offer voluntary fasts and almsgiving as you prepare for the coming of the Lord."),
                    "℟. ${feriaLatinNames[dow]} in Advéntu", false)
            }
            if (isFriday) return Penance(ContentStore.uiString("penance.friday.title", "Friday Abstinence"), "Feria Sexta",
                ContentStore.uiString("penance.friday.desc", "Abstain from the flesh of warm-blooded animals, in memory of the Passion of Our Lord."),
                "℟. Feria Sexta", false)
            return Penance(ContentStore.uiString("penance.none.title", "No obligatory penance"), "Nulla pæniténtia obligatória",
                ContentStore.uiString("penance.none.desc", "A free day. Voluntary mortifications are always meritorious; choose a small sacrifice as your daily offering."),
                "℟. ${feriaLatinNames[dow]}", false)
        }

        enum class AbstinenceFeast { PRECEPT, SOLEMNITY }

        /**
         * The universal holy days of precept of CIC 1917 c.1247 §1 that can
         * fall on a weekday (Christmas, the Circumcision, the Epiphany, St
         * Joseph, the Ascension, Corpus Christi, Sts Peter and Paul, the
         * Assumption, All Saints, the Immaculate Conception), and, under the
         * "1962" setting's CIC 1983 rule, the other solemnities that can fall
         * on a Friday (the Annunciation, St John the Baptist, the Sacred Heart).
         * iOS mirror: LiturgicalContext.feastLiftingAbstinence.
         */
        fun feastLiftingAbstinence(date: LocalDate, easter: LocalDate, discipline: PenanceDiscipline): AbstinenceFeast? {
            val md = date.monthValue * 100 + date.dayOfMonth
            if (md in setOf(1225, 101, 106, 319, 629, 815, 1101, 1208) ||
                date == easter.plusDays(39) || date == easter.plusDays(60)) return AbstinenceFeast.PRECEPT
            if (discipline == PenanceDiscipline.DISCIPLINE_1962 &&
                (md == 325 || md == 624 || date == easter.plusDays(68))) return AbstinenceFeast.SOLEMNITY
            return null
        }

        /**
         * The September Ember Wednesday: the Wednesday after the third Sunday
         * of September. The 1960 code counts the Sundays of the month from the
         * first that falls in it (Sept 1-7); the older books from the Sunday
         * nearest Sept 1 (Aug 29 - Sept 4), which keeps the Ember days in the
         * week after the Exaltation of the Cross. Mirrors Divinum Officium.
         */
        fun septemberEmberWednesday(year: Int, rite: MissalRite): LocalDate {
            val start = if (rite == MissalRite.RITE_1962) LocalDate.of(year, 9, 1) else LocalDate.of(year, 8, 29)
            return start.with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).plusDays(17)
        }

        /** Wed/Fri/Sat of the September Ember week under [rite]. */
        fun isSeptemberEmber(date: LocalDate, rite: MissalRite): Boolean {
            val diff = ChronoUnit.DAYS.between(septemberEmberWednesday(date.year, rite), date)
            return diff == 0L || diff == 2L || diff == 3L
        }

        private fun isEmberDate(date: LocalDate, easter: LocalDate, pentecost: LocalDate,
                                firstAdvent: LocalDate, dow: Int, rite: MissalRite): Boolean {
            if (dow != 3 && dow != 5 && dow != 6) return false
            // Sunday-start weeks throughout — parity with iOS Calendar.liturgical
            // (weekOfYear). The previous ISO Monday-start comparison put the
            // Advent Ember days a week early and broke September when the 14th
            // fell on a Sunday.
            val woy = weekOfYear(date)
            // Advent Ember: 3rd week of Advent
            if (woy == weekOfYear(firstAdvent) + 2) return true
            // Lent Ember: the week after the first Sunday of Lent, i.e. the week
            // of Ash Wednesday + 7 (Easter - 39). Not Ash Wednesday's own week,
            // which belongs to Quinquagesima.
            if (woy == weekOfYear(easter.minusDays(39))) return true
            // Pentecost Ember: same Sunday-start week as Pentecost Sunday
            if (woy == weekOfYear(pentecost)) return true
            // September Ember: after the third Sunday of September, reckoned per rite.
            return isSeptemberEmber(date, rite)
        }

        private fun isVigilFast(date: LocalDate, pentecost: LocalDate): Boolean {
            val m = date.monthValue; val d = date.dayOfMonth
            if (m == 12 && d == 24) return true
            if (m == 8 && d == 14) return true
            if (m == 10 && d == 31) return true
            if (date == pentecost.minusDays(1)) return true
            return false
        }

        // ---- Static lookup tables ----

        private val feriaLatinNames = listOf(
            "Domínica", "Feria Secúnda", "Feria Tértia", "Feria Quarta",
            "Feria Quinta", "Feria Sexta", "Sábbato",
        )
        private val feriaEnglishNames: List<String>
            get() = (0..6).map { LiturgicalNames.weekday(it) }

        /**
         * Convert [java.time.DayOfWeek] to 0=Sun..6=Sat (matching iOS convention).
         */
        fun dayOfWeekIndex(date: LocalDate): Int {
            // DayOfWeek.MONDAY.value == 1, SUNDAY.value == 7
            return date.dayOfWeek.value % 7  // SUNDAY(7) -> 0, MONDAY(1) -> 1, ... SATURDAY(6) -> 6
        }
    }
}

// ---------------------------------------------------------------------------
// Extensions -- seasonal notes, first-Friday/Saturday, Ember days
// ---------------------------------------------------------------------------

/** Seasonal countdown or contextual note for the Today screen. */
val LiturgicalContext.seasonalNote: String?
    get() {
        // Lent/Passion countdown to Easter
        if (season == LiturgicalSeason.LENT || season == LiturgicalSeason.PASSION) {
            val days = ChronoUnit.DAYS.between(date, easter).toInt()
            if (days == 0) return null
            return ContentStore.uiString("today.countdown.easter", "{0} {1} until Easter Sunday")
                .replace("{0}", "$days").replace("{1}", dayWord(days))
        }

        // Advent countdown to Christmas
        if (season == LiturgicalSeason.ADVENT) {
            val christmas = LocalDate.of(date.year, 12, 25)
            val days = ChronoUnit.DAYS.between(date, christmas).toInt()
            if (days == 0) return ContentStore.uiString("today.countdown.christmas_day", "Christmas Day")
            return ContentStore.uiString("today.countdown.christmas", "{0} {1} until Christmas")
                .replace("{0}", "$days").replace("{1}", dayWord(days))
        }

        // Easter octave
        if (season == LiturgicalSeason.EASTER) {
            val daysSinceEaster = ChronoUnit.DAYS.between(easter, date).toInt()
            if (daysSinceEaster in 0..7) {
                return ContentStore.uiString("today.countdown.octave", "Octave of Easter, Day {0}").replace("{0}", "${daysSinceEaster + 1}")
            }
            val daysToPentecost = ChronoUnit.DAYS.between(date, pentecost).toInt()
            if (daysToPentecost in 1..10) {
                return ContentStore.uiString("today.countdown.pentecost", "{0} {1} until Pentecost")
                    .replace("{0}", "$daysToPentecost").replace("{1}", dayWord(daysToPentecost))
            }
        }

        return null
    }

/** "day" / "days" in the vernacular for the countdown notes. */
private fun dayWord(n: Int): String =
    if (ContentStore.isSingularCount(n)) ContentStore.uiString("calendar.day", "day") else ContentStore.uiString("calendar.days", "days")

val LiturgicalContext.isFirstFriday: Boolean
    get() {
        if (date.dayOfWeek != DayOfWeek.FRIDAY) return false
        return date.dayOfMonth <= 7
    }

val LiturgicalContext.isFirstSaturday: Boolean
    get() {
        if (date.dayOfWeek != DayOfWeek.SATURDAY) return false
        return date.dayOfMonth <= 7
    }

val LiturgicalContext.isEmberDay: Boolean
    get() {
        // Ember days fall on Wed/Fri/Sat of the Ember weeks
        val dow = dayOfWeek
        if (dow != 3 && dow != 5 && dow != 6) return false

        // We compare by computing week-of-year using ISO fields, matching the
        // iOS Calendar.weekOfYear behavior closely enough for these checks.
        val dateWeek = weekOfYear(date)

        // Advent ember: 3rd week of Advent
        if (season == LiturgicalSeason.ADVENT) {
            val advent1Week = weekOfYear(firstAdvent)
            if (dateWeek == advent1Week + 2) return true
        }

        // Lent ember: the week after the first Sunday of Lent (Ash Wednesday + 7)
        if (season == LiturgicalSeason.LENT) {
            val emberWeek = weekOfYear(ashWednesday.plusDays(7))
            if (dateWeek == emberWeek) return true
        }

        // Pentecost ember: same Sunday-start week as Pentecost (iOS parity)
        if (dateWeek == weekOfYear(pentecost)) return true

        // September ember: after the third Sunday of September, reckoned per rite.
        return LiturgicalContext.isSeptemberEmber(date, rite)
    }

/**
 * Recompute the penance for this context under a specific [discipline].
 * Used by the Today screen when the user's discipline differs from the default
 * baked into [LiturgicalContext.penance] at construction time.
 */
fun LiturgicalContext.penanceFor(discipline: PenanceDiscipline): Penance =
    LiturgicalContext.computePenance(
        discipline, season, dayOfWeek, isSunday, isFriday, isLent,
        date, easter, pentecost, firstAdvent, rite,
    )

private fun weekOfYear(date: LocalDate): Int =
    date.get(java.time.temporal.WeekFields.SUNDAY_START.weekOfYear())

// ---------------------------------------------------------------------------
// LongDateFormatter
// ---------------------------------------------------------------------------

object LongDateFormatter {
    private val ordinals = listOf(
        "", "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth",
        "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
        "seventeenth", "eighteenth", "nineteenth", "twentieth", "twenty-first", "twenty-second",
        "twenty-third", "twenty-fourth", "twenty-fifth", "twenty-sixth", "twenty-seventh",
        "twenty-eighth", "twenty-ninth", "thirtieth", "thirty-first",
    )

    private val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    fun format(date: LocalDate): String {
        val day = date.dayOfMonth
        val month = date.monthValue
        if (ContentStore.currentVernacular == VernacularLanguage.FRENCH) {
            // "le premier mars", "le 28 mars"
            return "le ${if (day == 1) "premier" else "$day"} ${LiturgicalNames.month(month)}"
        }
        if (ContentStore.currentVernacular == VernacularLanguage.SPANISH) {
            // Spanish counts the day (cardinal) except the first: "el
            // primero de marzo", "el veintiocho de marzo".
            val monthES = LiturgicalNames.month(month)
            return if (day == 1) {
                ContentStore.uiString("calendar.long_date.first", "the first of {0}").replace("{0}", monthES)
            } else {
                ContentStore.uiString("calendar.long_date", "the {0} of {1}")
                    .replace("{0}", "$day").replace("{1}", monthES)
            }
        }
        return "the ${ordinals[day]} of ${months[month - 1]}"
    }
}
