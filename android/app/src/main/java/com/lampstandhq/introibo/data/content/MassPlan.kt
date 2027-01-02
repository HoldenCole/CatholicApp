package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.liturgical.LiturgicalSeason
import com.lampstandhq.introibo.data.model.AddedPrayer
import com.lampstandhq.introibo.data.model.Ceremonies.Slot
import com.lampstandhq.introibo.data.model.MassProper
import com.lampstandhq.introibo.data.model.MissalSection
import com.lampstandhq.introibo.data.model.OrdoEntry
import com.lampstandhq.introibo.data.model.ProperReading
import com.lampstandhq.introibo.data.model.ProperText
import com.lampstandhq.introibo.storage.settings.MissalRite

/** A proper part of the Mass, in the order it is said. */
enum class MassPart {
    INTROIT, COLLECT, LESSON, EPISTLE, GRADUAL, ALLELUIA, TRACT, SEQUENCE, GOSPEL,
    OFFERTORY, SECRET, COMMUNION, POSTCOMMUNION, SUPER_POPULUM,
    /** Ember Saturday: the hymn of the three young men after the fifth lesson. */
    HYMN,
}

/**
 * One element of the assembled Mass. The Missal screen and the share/PDF
 * walk both render the same list, so they can never drift apart.
 * iOS mirror: MassStep (Introibo/Data/MassPlan.swift).
 */
sealed class MassStep {
    /** An Ordinary section, already adapted to the day; [canon] marks the Canon. */
    data class Ordinary(val section: MissalSection, val canon: Boolean = false) : MassStep()
    data class Proper(val part: MassPart, val text: ProperText) : MassStep()
    data class Reading(val part: MassPart, val reading: ProperReading) : MassStep()
    /** A commemoration or other second prayer after the Collect, Secret or Postcommunion. */
    data class Added(val part: MassPart, val prayer: AddedPrayer) : MassStep()
}

/**
 * The rubrics that assemble the Mass of a day from the Ordinary
 * (missal.json, canon_variants.json) and the day's proper. Checked day by
 * day against Divinum Officium's missa.pl (scripts/mass_qa).
 *
 * iOS mirror: MassPlan (Introibo/Data/MassPlan.swift) — keep the two in step.
 */
object MassPlan {

    enum class Triduum { NONE, HOLY_THURSDAY, GOOD_FRIDAY, EASTER_VIGIL }

    /** The day being assembled. [ordo] is the rite's ordo entry for the date. */
    class Day(
        val proper: MassProper,
        val ctx: LiturgicalContext,
        val rite: MissalRite,
        val ordo: OrdoEntry?,
    ) {
        /** The temporal-cycle key of the date ("pasc7-1", "quad6-4", "adv1-3" …). */
        val temporal: String = ordo?.temporal ?: ctx.temporalKey ?: ""
        val sanctoral: Boolean get() = ordo?.winner == "sanctoral"

        val triduum: Triduum = when {
            sanctoral -> Triduum.NONE
            // Before 1955 the Mass of Holy Thursday kept its Credo, dismissal,
            // blessing and Last Gospel (DO); only its Canon is proper.
            (temporal == "quad6-4" || proper.slug.startsWith("quad6-4")) && rite != MissalRite.PRE_1955 -> Triduum.HOLY_THURSDAY
            temporal == "quad6-5" || proper.slug.startsWith("quad6-5") -> Triduum.GOOD_FRIDAY
            temporal == "quad6-6" || proper.slug.startsWith("quad6-6") -> Triduum.EASTER_VIGIL
            else -> Triduum.NONE
        }

        /** A Mass for the dead (All Souls); Good Friday's black is not a Requiem. */
        val requiem: Boolean get() = proper.color == "black" && triduum == Triduum.NONE

        /**
         * A Mass of the season in Passiontide: Psalm 42 and the Glória Patri
         * (Introit, Lavabo) are left out. A feast in Passiontide (St Joseph,
         * the Annunciation) keeps them.
         */
        val passiontideOfSeason: Boolean
            get() = ctx.season == LiturgicalSeason.PASSION && !sanctoral && triduum != Triduum.EASTER_VIGIL &&
                // the Seven Sorrows on Passion Friday (pre-1955) is a feast
                Regex("^(Dominica|Feria|Sabbato)").containsMatchIn(proper.title)
    }

    // ---- Glória, Credo -------------------------------------------------------

    /** Glória in excélsis (DO gloriflag). */
    fun gloria(d: Day): Boolean {
        when (d.triduum) {
            Triduum.HOLY_THURSDAY, Triduum.EASTER_VIGIL -> return true
            Triduum.GOOD_FRIDAY -> return false
            Triduum.NONE -> Unit
        }
        d.proper.glorOverride?.let { return it }
        if (d.requiem) return false
        if (d.proper.color == "violet") return false
        if ((d.ordo?.name ?: "").contains("Vigilia", ignoreCase = true)) return false
        // Every feast says the Glória, whatever its class.
        if (d.sanctoral) return true
        if (d.rite != MissalRite.RITE_1962) return gloriaBefore1960(d)
        val t = d.temporal
        if (t.startsWith("adv") || t.startsWith("quad")) return false
        if (t.startsWith("pasc")) return true
        if (d.ctx.season == LiturgicalSeason.CHRISTMAS) return true
        return d.ctx.isSunday
    }

    /**
     * The days of the season in the older rites: Paschaltide and
     * Christmastide, the Sundays outside the penitential seasons, and the
     * I-class days.
     */
    private fun gloriaBefore1960(d: Day): Boolean {
        val season = d.ctx.season
        if (season == LiturgicalSeason.EASTER || season == LiturgicalSeason.CHRISTMAS) return true
        if (d.ctx.isSunday) {
            return season !in setOf(
                LiturgicalSeason.ADVENT, LiturgicalSeason.SEPTUAGESIMA,
                LiturgicalSeason.LENT, LiturgicalSeason.PASSION,
            )
        }
        return d.proper.rank == 1
    }

    /**
     * An octave kept before 1955 whose feast has the Creed: the octave gives
     * the Creed to every Mass said within it but a feria's or a vigil's, and
     * its preface to those without one of their own (O'Connell, The
     * Celebration of Mass, 1940, pp. 199–204).
     */
    private class Octave(val privileged: Boolean, val preface: String?)

    private fun octaveBefore1955(d: Day): Octave? {
        if (d.rite != MissalRite.PRE_1955) return null
        val t = d.temporal
        val day = d.ctx.date.monthValue * 100 + d.ctx.date.dayOfMonth
        fun within(first: String, last: String) = t.length == first.length && t >= first && t <= last
        return when {
            day in 106..113 -> Octave(true, "epiphany")
            within("pasc5-4", "pasc6-4") -> Octave(true, "ascension")
            within("pent01-4", "pent02-4") -> Octave(true, "nativity")
            within("pent02-5", "pent03-5") -> Octave(true, "sacred-heart")
            within("pasc2-3", "pasc3-3") -> Octave(false, "joseph")
            day in 629..706 -> Octave(false, "apostles")
            day in 815..822 || day in 1208..1215 -> Octave(false, "bvm")
            day in 1101..1108 -> Octave(false, null)
            else -> null
        }
    }

    /** The Credo (DO Credo; 1960 Rubricæ generales nn. 475–476 for the 1962 rite). */
    fun credo(d: Day): Boolean {
        if (d.triduum != Triduum.NONE) return false
        if (octaveBefore1955(d) != null && !d.requiem && !isFeriaOrVigil(d)) return true
        if (d.requiem) return false
        // Every Sunday, whatever is kept on it: also a feast that has none of its own.
        if (d.ctx.isSunday) return true
        d.proper.credoOverride?.let { return it }
        val name = d.ordo?.name ?: d.proper.title
        if (name.contains("Vigilia", ignoreCase = true)) return false
        // Within the octave of Christmas.
        val date = d.ctx.date
        if ((date.monthValue == 12 && date.dayOfMonth >= 25) || (date.monthValue == 1 && date.dayOfMonth == 1)) return true
        val t = d.temporal
        if (!d.sanctoral) {
            // Within the octaves of Easter and Pentecost; other temporal
            // days only by their own rule (a I-class feria — Ash Wednesday,
            // Holy Week — has none).
            if (t.startsWith("pasc0-") || t.startsWith("pasc7-")) return true
            val ferial = name.startsWith("Feria") || name.startsWith("Sabbato")
            return d.proper.rank == 1 && !ferial
        }
        if (d.proper.rank == 1) return true
        if (isApostleOrEvangelistNatalis(d.proper, d.rite)) return true
        // Before 1960 the Doctors had the Credo; the 1960 code dropped it.
        if (d.rite != MissalRite.RITE_1962 && isDoctor(d.proper)) return true
        return false
    }

    /** A Mass of simple rite even within an octave: a feria's, a vigil's. */
    private fun isFeriaOrVigil(d: Day): Boolean {
        val name = d.ordo?.name ?: d.proper.title
        if (name.contains("Vigilia", ignoreCase = true)) return true
        return !d.sanctoral && !name.contains("infra octav", ignoreCase = true) &&
            (name.startsWith("Feria") || name.startsWith("Sabbato"))
    }

    private fun isApostleOrEvangelistNatalis(p: MassProper, rite: MissalRite): Boolean {
        val o = p.title.lowercase()
        // 1960: the Conversion and Commemoration of St Paul and the
        // Dedication of the Basilicas are not the Apostles' natalitia (no
        // Credo); the older rubrics gave them one.
        if (rite == MissalRite.RITE_1962 &&
            listOf("conversion", "commemoration", "dedicatione").any { o.contains(it) }
        ) return false
        return listOf("apostoli", "apostolorum", "evangelistæ", "evangelistae", "evangelistarum").any { o.contains(it) }
    }

    private fun isPope(p: MassProper): Boolean {
        val o = p.title.lowercase()
        return (o.contains("papæ") || o.contains("pontific")) && !o.contains("apostol")
    }

    private fun isDoctor(p: MassProper): Boolean {
        val o = p.title.lowercase()
        return listOf("doctoris", "doctorum", "doctores", "eccles. doct.").any { o.contains(it) }
    }

    // ---- Preface --------------------------------------------------------------

    fun prefaceSlug(d: Day): String {
        var explicit = d.proper.preface
        // The Common of Supreme Pontiffs' preface of the Apostles yields to
        // the season's in Advent, Lent and Paschaltide (DO: 12-11, 04-22, 04-26, 1955: 03-12).
        if (explicit == "apostles" && isPope(d.proper) && d.ctx.season in setOf(
                LiturgicalSeason.ADVENT, LiturgicalSeason.LENT, LiturgicalSeason.PASSION,
                LiturgicalSeason.EASTER, LiturgicalSeason.PENTECOST)
        ) explicit = null
        val wanted = if (!explicit.isNullOrEmpty()) "preface-$explicit" else seasonalPreface(d)
        return if (ContentStore.missal.any { it.slug == wanted }) wanted else "preface"
    }

    /**
     * The preface of a Mass that has none of its own: the octave's (before
     * 1955), the season's, on the other Sundays the Trinity's, else the
     * common one (1960 Rubricæ generales nn. 482–498). Advent has none: its
     * own preface is a later concession to some places.
     */
    fun seasonalPreface(d: Day): String {
        val t = d.temporal
        val date = d.ctx.date
        octaveBefore1955(d)?.let { octave ->
            // A Sunday yields only to the privileged octaves, and Our Lady's
            // preface is not said in a Mass of the season of Advent.
            val allowed = if (d.ctx.isSunday) octave.privileged
                else d.sanctoral || d.ctx.season != LiturgicalSeason.ADVENT
            if (allowed && octave.preface != null) return "preface-${octave.preface}"
        }
        val ofSunday = if (d.ctx.isSunday) "preface-trinity" else "preface"
        return when (d.ctx.season) {
            LiturgicalSeason.ADVENT -> ofSunday
            LiturgicalSeason.CHRISTMAS ->
                if (date.monthValue == 1 && date.dayOfMonth >= 6) "preface-epiphany" else "preface-nativity"
            LiturgicalSeason.SEPTUAGESIMA -> ofSunday
            LiturgicalSeason.LENT -> "preface-lent"
            LiturgicalSeason.PASSION -> "preface-cross"
            LiturgicalSeason.EASTER, LiturgicalSeason.PENTECOST -> when {
                t == "pasc6-6" || t.startsWith("pasc7-") -> "preface-pentecost"
                isAscensiontide(t) -> "preface-ascension"
                else -> "preface-easter"
            }
            LiturgicalSeason.PER_ANNUM -> ofSunday
        }
    }

    /** Ascension Thursday to the Friday before the Vigil of Pentecost. */
    private fun isAscensiontide(t: String): Boolean =
        t == "pasc5-4" || t == "pasc5-5" || t == "pasc5-6" ||
            (t.startsWith("pasc6-") && t != "pasc6-6")

    /**
     * The words of a preface that change with the day, as two keys of the
     * "preface_words" in canon_variants.json: those that stand in missal.json
     * and those of the day. The rubrics before the Prefaces in the Missal: "Et
     * te in Annuntiatióne, vel Visitatióne … secundum denominationem Festi";
     * at Easter "in hac potíssimum nocte", "die" to the Saturday, then "in hoc
     * potíssimum"; "hodiérna die" from the Vigil of Pentecost to the Saturday.
     */
    fun prefaceWords(d: Day, slug: String): Pair<String, String>? {
        val t = d.temporal
        return when (slug) {
            "preface-bvm" -> occasionOfOurLady(d)?.let { "bvm" to "bvm-$it" }
            "preface-joseph" -> if (d.proper.slug.startsWith("05-01")) "joseph" to "joseph-solemnity" else null
            "preface-easter" -> when {
                t == "quad6-6" -> "easter" to "easter-night"
                t.startsWith("pasc0-") -> null
                else -> "easter" to "easter-season"
            }
            "preface-pentecost" -> if (t == "pasc6-6" || t.startsWith("pasc7-")) "pentecost" to "pentecost-day" else null
            else -> null
        }
    }

    /** Null for the other feasts of Our Lady: "Et te in Festivitáte". */
    private fun occasionOfOurLady(d: Day): String? {
        val p = d.proper.slug
        val day = d.ctx.date.monthValue * 100 + d.ctx.date.dayOfMonth
        return when {
            p.startsWith("C10") -> "veneration"  // her Saturday
            p.startsWith("03-25") -> "annunciation"
            p.startsWith("07-02") -> "visitation"
            p.startsWith("08-15") -> "assumption"
            p.startsWith("09-08") || p.startsWith("09-sab-oct") -> "nativity"
            p.startsWith("11-21") -> "presentation"
            // Lourdes too: "In Apparitióne B.M.V. Immaculátæ".
            p.startsWith("12-08") || p.startsWith("02-11") -> "conception"
            p.startsWith("09-15") || p.startsWith("quad5-5") -> "transfixion"
            p.startsWith("07-16") -> "commemoration"
            // Within her octaves, the day's feast (but the Immaculate Heart on the 22nd).
            d.rite != MissalRite.PRE_1955 -> null
            day in 816..821 -> "assumption"
            day in 1209..1215 -> "conception"
            else -> null
        }
    }

    fun preface(d: Day): MissalSection? {
        val slug = prefaceSlug(d)
        val section = section(slug) ?: return null
        val (stands, said) = prefaceWords(d, slug) ?: return section
        val old = ContentStore.canonVariant("preface_words", stands) ?: return section
        val new = ContentStore.canonVariant("preface_words", said) ?: return section
        return section.copy(body = section.body.map { line ->
            line.copy(lat = line.lat.replaceFirst(old.first, new.first), eng = line.eng.replaceFirst(old.second, new.second))
        })
    }

    // ---- Canon ------------------------------------------------------------------

    /**
     * The proper Communicántes / Hanc ígitur (and on Holy Thursday the
     * Qui prídie) of the day, as a canon_variants.json key.
     */
    fun canonVariantKey(d: Day): String? {
        val t = d.temporal
        val date = d.ctx.date
        val m = date.monthValue
        val day = date.dayOfMonth
        val pre1955 = d.rite == MissalRite.PRE_1955
        return when {
            d.triduum == Triduum.HOLY_THURSDAY || (!d.sanctoral && t == "quad6-4") -> "holy_thursday"
            (m == 12 && day >= 25) || (m == 1 && day == 1) -> "christmas"
            m == 1 && day == 6 -> "epiphany"
            pre1955 && m == 1 && day in 7..13 -> "epiphany"
            t == "quad6-6" -> "easter_vigil"
            t.startsWith("pasc0-") -> "easter"
            t == "pasc5-4" -> "ascension"
            pre1955 && (t == "pasc5-5" || t == "pasc5-6" || (t.startsWith("pasc6-") && t != "pasc6-5" && t != "pasc6-6")) -> "ascension"
            t == "pasc6-6" || t.startsWith("pasc7-") -> "pentecost"
            else -> null
        }
    }

    fun canon(d: Day): MissalSection? {
        val section = ContentStore.missal.firstOrNull { it.slug == "canon" } ?: return null
        val key = canonVariantKey(d)
        fun swap(type: String, line: MissalSection.Line): MissalSection.Line {
            val v = key?.let { ContentStore.canonVariant(type, it) } ?: return line
            return line.copy(lat = v.first, eng = v.second)
        }
        return section.copy(body = section.body.map { line ->
            val swapped = when {
                line.lat.startsWith("Commúnicántes") || line.lat.startsWith("Communicántes") -> swap("communicantes", line)
                line.lat.startsWith("Hanc ígitur") -> swap("hanc_igitur", line)
                line.lat.startsWith("Qui prídie") -> swap("qui_pridie", line)
                else -> line
            }
            withJosephClause(swapped, d.rite)
        })
    }

    /**
     * The 1962 Canon (decree of 13 Nov 1962) names St Joseph in the
     * Communicántes; the older rites do not.
     */
    fun withJosephClause(line: MissalSection.Line, rite: MissalRite): MissalSection.Line {
        if (rite != MissalRite.RITE_1962) return line
        if (!(line.lat.startsWith("Commúnicántes") || line.lat.startsWith("Communicántes"))) return line
        if ("beáti Joseph" in line.lat) return line
        val lat = line.lat.replaceFirst(
            "Jesu Christi: sed et",
            "Jesu Christi: sed et beáti Joseph, ejúsdem Vírginis Sponsi: sed et",
        )
        // Only one anchor is present: English, or the Spanish or French text.
        val eng = when {
            ": and also of the blessed Apostles" in line.eng -> line.eng.replaceFirst(
                ": and also of the blessed Apostles",
                ": and also of blessed Joseph, spouse of the same Virgin: and also of the blessed Apostles",
            )
            ": y también de tus bienaventurados Apóstoles" in line.eng -> line.eng.replaceFirst(
                ": y también de tus bienaventurados Apóstoles",
                ": y también del bienaventurado José, esposo de la misma Virgen: y también de tus bienaventurados Apóstoles",
            )
            ", puis de vos bienheureux apôtres" in line.eng -> line.eng.replaceFirst(
                ", puis de vos bienheureux apôtres",
                ", puis du bienheureux Joseph, époux de la même Vierge, puis de vos bienheureux apôtres",
            )
            else -> line.eng
        }
        return line.copy(lat = lat, eng = eng)
    }

    // ---- Adapted Ordinary sections ------------------------------------------

    private fun section(slug: String): MissalSection? = ContentStore.missal.firstOrNull { it.slug == slug }

    private val vernacularGloriaPatri = Regex("""\s*(Glory be to the Father|Gloria al Padre|Gloire au Père).*$""")

    /** The Lavabo without its Glória Patri (Passiontide of the season, Requiems). */
    fun withoutLavaboGloria(s: MissalSection): MissalSection = s.copy(body = s.body.map { line ->
        if (!line.lat.startsWith("Lavábo")) return@map line
        val i = line.lat.indexOf(" Glória Patri")
        line.copy(
            lat = if (i > 0) line.lat.substring(0, i) else line.lat,
            eng = line.eng.replace(vernacularGloriaPatri, ""),
        )
    })

    /** Agnus Dei with "miserére nobis" thrice (Holy Thursday: no Pax). */
    private fun agnusThriceMiserere(s: MissalSection): MissalSection =
        if (s.body.size < 3) s else s.copy(body = s.body.take(2) + s.body[0].copy(rubric = null))

    /**
     * The Introit without its Glória Patri. The verse is a line of its own
     * in Latin and in every vernacular; a text without one is unchanged.
     */
    fun stripIntroitGloria(t: ProperText): ProperText {
        val lat = t.lat.split("\n")
        val eng = t.eng.split("\n")
        val i = lat.indexOfFirst { it.trimStart().removePrefix("℣.").removePrefix("V.").trimStart().startsWith("Glória Patri") }
        if (i < 0) return t
        val newEng = if (eng.size == lat.size) eng.filterIndexed { j, _ -> j != i }
        else eng.filterNot { vernacularGloriaPatri.containsMatchIn(it) && it.trimStart().let { s -> s.startsWith("Glory") || s.startsWith("Gloria") || s.startsWith("Gloire") || s.startsWith("V.") || s.startsWith("℣.") } }
        return t.copy(lat = lat.filterIndexed { j, _ -> j != i }.joinToString("\n"), eng = newEng.joinToString("\n"))
    }

    // ---- Dismissal, Last Gospel ----------------------------------------------

    fun dismissalSlug(d: Day): String = when {
        d.requiem -> "requiescant"
        d.triduum == Triduum.HOLY_THURSDAY -> "benedicamus"
        d.temporal.startsWith("pasc0-") || d.triduum == Triduum.EASTER_VIGIL -> "ite-alleluia"
        gloria(d) || d.rite == MissalRite.RITE_1962 -> "ite"
        else -> "benedicamus"
    }

    /** The Last Gospel's section slug, or null where none is said. */
    fun lastGospelSlug(d: Day, gospelIsPrologue: Boolean): String? {
        // Holy Thursday (the procession to the altar of repose follows), the
        // Vigil; before 1955 both have St John's.
        if (d.triduum != Triduum.NONE) {
            return if (d.triduum == Triduum.EASTER_VIGIL && d.rite == MissalRite.PRE_1955) "ultimum" else null
        }
        // A Mass whose Gospel is the Prologue of St John (the third Mass of
        // Christmas): none in 1960; before, the Gospel of the Epiphany.
        if (gospelIsPrologue) {
            return if (d.rite == MissalRite.RITE_1962 || section("ultimum-epiphany") == null) null else "ultimum-epiphany"
        }
        // Palm Sunday: a Mass that follows no blessing of palms has the
        // Gospel of the blessing (Matt 21:1-9). [palmSunday] adds when.
        if ((d.proper.slug.startsWith("quad6-0") || d.temporal == "quad6-0") && section("ultimum-palm-sunday") != null) {
            return "ultimum-palm-sunday"
        }
        return "ultimum"
    }

    /** Palm Sunday, whose Mass differs as it follows the procession or not. */
    private fun palmSunday(d: Day): Boolean = !d.sanctoral && d.temporal == "quad6-0"

    /**
     * When the prayers at the foot of the altar are left out because a blessing
     * goes before the Mass: on Palm Sunday from 1955, and by the rubrics of 1960
     * (n. 424) on 2 February and Ash Wednesday too.
     */
    private fun leftOutAfterCeremony(d: Day): String? {
        val day = ceremonyDay(d)
        return when {
            palmSunday(d) && d.rite != MissalRite.PRE_1955 || day == "02-02" && d.rite == MissalRite.RITE_1962 ->
                ContentStore.uiString("missal.note.after_procession",
                    "Left out, as far as the Introit, when the Mass follows the procession.")
            day == "quadp3-3" && d.rite == MissalRite.RITE_1962 ->
                ContentStore.uiString("missal.note.after_ashes",
                    "Left out, as far as the Introit, when the Mass follows the blessing of ashes.")
            else -> null
        }
    }

    /** [s] with [note] at its head. */
    private fun withNote(s: MissalSection, note: String): MissalSection {
        val first = s.body.firstOrNull() ?: return s
        return s.copy(body = listOf(first.copy(rubric = listOfNotNull(note, first.rubric).joinToString(" "))) + s.body.drop(1))
    }

    /**
     * Before 1955 the Gospel of a commemorated Sunday, greater weekday or vigil, or of
     * a commemorated feast that has one strictly its own, is the last one in place of
     * St John's Prologue (Additiones et Variationes IX; scripts/mass_qa/last_gospels.py).
     */
    fun commemoratedLastGospel(d: Day): MissalSection? {
        if (d.rite != MissalRite.PRE_1955) return null
        val table = ContentStore.massCommemorations()
        val (id, mass) = table.lastGospels[d.ctx.date.toString()]?.split(" ")?.takeIf { it.size == 2 } ?: return null
        val name = table.prayers[id]?.name ?: return null
        val gospel = ContentStore.massGospel(mass) ?: return null
        val frame = section("ultimum-commemoratio")?.takeIf { it.body.size == 3 } ?: return null
        val (greeting, answer, thanks) = frame.body
        fun opening(t: String) = t.substringBefore("\n").replace("+", "✠").trimEnd(' ', '.') + "."
        return frame.copy(
            title = "${frame.title} · ${name.lat}",
            english = "${frame.english} · ${name.eng}",
            body = listOf(
                MissalSection.Line(
                    lat = "${greeting.lat} ${opening(gospel.lat)} ${answer.lat}",
                    eng = "${greeting.eng} ${opening(gospel.eng)} ${answer.eng}",
                    rubric = "${greeting.rubric} (${gospel.ref}).",
                ),
                MissalSection.Line(lat = gospel.lat.substringAfter("\n"), eng = gospel.eng.substringAfter("\n")),
                thanks,
            ),
        )
    }

    // ---- The walk -------------------------------------------------------------

    /** Ordinary sections shown when no Mass resolves (the plain Ordo Missæ). */
    fun ordinaryOnly(): List<MissalSection> = ContentStore.missal.filter { s ->
        !s.slug.startsWith("preface-") && !s.slug.startsWith("ultimum-") &&
            s.slug !in setOf("agnus-requiem", "ite-alleluia")
    }

    /**
     * A reading of two lessons kept as one ("Os 6:1-6; Ex 12:1-11", the
     * texts parted by "¶"), as two; otherwise the reading itself.
     */
    fun splitLessons(r: ProperReading): List<ProperReading> {
        val sep = Regex("""\n\s*¶\s*\n""")
        val lat = r.lat.split(sep).map { it.trim() }
        if (lat.size < 2) return listOf(r)
        val eng = r.eng.split(sep).map { it.trim() }
        val refs = r.ref.split(";").map { it.trim() }
        return lat.indices.map { i ->
            ProperReading(
                ref = refs.getOrElse(i) { "" },
                lat = lat[i],
                eng = if (eng.size == lat.size) eng[i] else if (i == 0) r.eng else "",
            )
        }
    }

    /**
     * The day's key in ceremonies.json: 2 February by its date, the others by the
     * season. Null on the days that have no ceremonies, so the file is not loaded.
     */
    private fun ceremonyDay(d: Day): String? = when {
        d.ctx.date.monthValue == 2 && d.ctx.date.dayOfMonth == 2 -> "02-02"
        d.sanctoral -> null
        d.temporal.startsWith("quad6-") || d.temporal == "quadp3-3" || d.temporal == "pasc6-6" -> d.temporal
        else -> null
    }

    /** The ceremonies of the day that stand at [slot]; most days have none. */
    private fun ceremonies(d: Day, slot: Slot): List<MassStep> {
        val day = ceremonyDay(d) ?: return emptyList()
        val table = ContentStore.ceremonies()
        val slugs = table.plan[d.rite.rawValue]?.get(day)?.get(slot.key).orEmpty()
        return slugs.mapNotNull { slug -> table.sections.firstOrNull { it.slug == slug } }.map { MassStep.Ordinary(it) }
    }

    /**
     * The parts of a day that has ceremonies, each with the place in [steps]
     * where it begins: a list to go to them by. Empty on every other day.
     */
    fun contents(steps: List<MassStep>): List<Pair<String, Int>> {
        val named = steps.mapIndexedNotNull { i, s -> (s as? MassStep.Ordinary)?.section?.contents?.let { it to i } }
        if (named.isEmpty()) return emptyList()
        // The Mass begins at the foot of the altar, or at the Kyrie; Good Friday has none.
        val mass = steps.indexOfFirst { it is MassStep.Ordinary && it.section.slug in setOf("preces", "kyrie") }
        val own = if (mass >= 0) ContentStore.uiString("missal.contents.mass", "The Mass") to mass
        else ContentStore.uiString("missal.contents.passion", "The Passion") to
            steps.indexOfFirst { it is MassStep.Reading && it.part == MassPart.GOSPEL }
        return (named + own).sortedBy { it.second }
    }

    /**
     * Good Friday: no Mass is said, so none of the Ordinary. The proper
     * texts in the order of the rite: the first lesson and its tract, the
     * prayer, the second lesson and its tract, the Passion. The ceremonies
     * stand before them (from 1955) and after them.
     */
    private fun goodFriday(d: Day): List<MassStep> {
        val p = d.proper
        val lessons = splitLessons(p.epistle)
        val out = ceremonies(d, Slot.BEFORE).toMutableList()
        out.add(MassStep.Reading(MassPart.LESSON, lessons[0]))
        out.add(MassStep.Proper(MassPart.TRACT, p.introit))
        out.add(MassStep.Proper(MassPart.COLLECT, p.collect))
        lessons.drop(1).forEach { out.add(MassStep.Reading(MassPart.LESSON, it)) }
        p.gradual?.let { out.add(MassStep.Proper(MassPart.TRACT, it)) }
        out.add(MassStep.Reading(MassPart.GOSPEL, p.gospel))
        out.addAll(ceremonies(d, Slot.GOSPEL))
        return out
    }

    /**
     * The day's own prayer and the second prayers after it. The first keeps its
     * conclusion, unless the next is said under one conclusion with it; of the
     * others only the last has one (Rubricae generales 1960, nn. 436-437, 446),
     * and with it the one that may be said in its place.
     */
    private fun prayers(d: Day, part: MassPart, own: ProperText): List<MassStep> {
        val table = ContentStore.massCommemorations()
        val ids = table.days[d.rite.rawValue]?.get(d.ctx.date.toString())?.split(" ").orEmpty()
        val added = ids.mapNotNull { sign -> table.prayers[sign.trimStart('&', '|', '?')]?.let { sign[0] to it } }
        if (added.isEmpty()) return listOf(MassStep.Proper(part, own))
        val joined = added[0].first == '&'
        val out = mutableListOf<MassStep>(MassStep.Proper(part, if (joined) withoutConclusion(own) else own))
        added.forEachIndexed { i, (sign, p) ->
            val t = when (part) {
                MassPart.SECRET -> p.secreta
                MassPart.POSTCOMMUNION -> p.postcommunio
                else -> p.oratio
            }
            val last = i == added.lastIndex || sign == '&' || (i == added.lastIndex - 1 && added[i + 1].first == '|')
            val end = if (last) table.conclusions[t.end] else null
            out.add(MassStep.Added(part, AddedPrayer(
                name = p.name,
                text = ProperText(
                    lat = if (end == null) closed(t.lat) else t.lat + "\n" + end.lat,
                    eng = if (end == null) closed(t.eng) else t.eng + "\n" + end.eng,
                ),
                common = p.common,
                link = when (sign) {
                    '&' -> AddedPrayer.Link.ONE_CONCLUSION
                    '|' -> AddedPrayer.Link.OR
                    '?' -> AddedPrayer.Link.AD_LIBITUM
                    else -> AddedPrayer.Link.NONE
                },
            )))
        }
        return out
    }

    /** A prayer without its last line, the conclusion. */
    private fun withoutConclusion(t: ProperText): ProperText = t.copy(
        lat = closed(t.lat.trimEnd().substringBeforeLast("\n")),
        eng = closed(t.eng.trimEnd().substringBeforeLast("\n")),
    )

    /** A prayer that leads on to its conclusion ("liberémur:") ends in a full stop without it. */
    private fun closed(s: String): String {
        val t = s.trimEnd(' ', ':', ';', ',')
        return if (t.length < s.length || t.lastOrNull()?.isLetter() == true) "$t." else s
    }

    fun steps(proper: MassProper, ctx: LiturgicalContext, rite: MissalRite, showLeonine: Boolean): List<MassStep> {
        val d = Day(proper, ctx, rite, ContentStore.ordoForDate(ctx.date, rite))
        return steps(d, showLeonine)
    }

    fun steps(d: Day, showLeonine: Boolean): List<MassStep> {
        val out = mutableListOf<MassStep>()
        val p = d.proper
        fun ord(slug: String, adapt: (MissalSection) -> MissalSection = { it }) {
            section(slug)?.let { out.add(MassStep.Ordinary(adapt(it))) }
        }

        if (d.triduum == Triduum.GOOD_FRIDAY) return goodFriday(d)
        out.addAll(ceremonies(d, Slot.BEFORE))
        // The Easter Vigil's Mass begins at the Kyrie (the Litany ends in
        // it): no Introit, and from 1955 no Prayers at the Foot of the Altar.
        val vigil = d.triduum == Triduum.EASTER_VIGIL
        // Its Epistle (Col 3:1-4) is the last lesson of the slot; the others
        // are among the ceremonies.
        val epistle = if (vigil) splitLessons(p.epistle).last().copy(ref = p.epistle.ref.split(";").last().trim()) else p.epistle

        if (!vigil || d.rite == MissalRite.PRE_1955) {
            // Prayers at the Foot of the Altar. Psalm 42 is left out in Masses
            // of the season in Passiontide and at Requiems; the rest is said.
            ord("preces") {
                val s = if (d.passiontideOfSeason || d.requiem) it.withoutPsalm42() else it
                leftOutAfterCeremony(d)?.let { note -> withNote(s, note) } ?: s
            }
            ord("confiteor")
            ord("versiculi")
            ord("aufer")
        }
        if (!vigil) out.add(MassStep.Proper(MassPart.INTROIT, if (d.passiontideOfSeason) stripIntroitGloria(p.introit) else p.introit))
        ord("kyrie")
        if (gloria(d)) ord("gloria")
        // Ember days: the lessons before the Epistle, each with its chant and
        // the collect that follows it. The second prayers come after the last
        // collect, before the Epistle (n. 442).
        val lessons = p.lessons.orEmpty()
        val lastCollect = lessons.indexOfLast { it.collect != null }
        if (lastCollect < 0) out.addAll(prayers(d, MassPart.COLLECT, p.collect))
        else out.add(MassStep.Proper(MassPart.COLLECT, p.collect))
        lessons.forEachIndexed { i, l ->
            out.add(MassStep.Reading(MassPart.LESSON, l.lesson))
            l.chant?.let { out.add(MassStep.Proper(if (l.hymn) MassPart.HYMN else MassPart.GRADUAL, it)) }
            l.collect?.let {
                if (i == lastCollect) out.addAll(prayers(d, MassPart.COLLECT, it))
                else out.add(MassStep.Proper(MassPart.COLLECT, it))
            }
        }
        out.add(MassStep.Reading(MassPart.EPISTLE, epistle))
        p.gradual?.let { out.add(MassStep.Proper(MassPart.GRADUAL, it)) }
        p.alleluia?.let { out.add(MassStep.Proper(MassPart.ALLELUIA, it)) }
        p.tract?.let { out.add(MassStep.Proper(MassPart.TRACT, it)) }
        p.sequence?.let { out.add(MassStep.Proper(MassPart.SEQUENCE, it)) }
        out.add(MassStep.Reading(MassPart.GOSPEL, p.gospel))
        out.addAll(ceremonies(d, Slot.GOSPEL))
        if (credo(d)) ord("credo")

        // No Offertory antiphon at the Vigil.
        if (!vigil) out.add(MassStep.Proper(MassPart.OFFERTORY, p.offertory))
        ord("offertory_prayers") { if (d.passiontideOfSeason || d.requiem) withoutLavaboGloria(it) else it }
        out.addAll(prayers(d, MassPart.SECRET, p.secret))

        preface(d)?.let { out.add(MassStep.Ordinary(it)) }
        ord("sanctus")
        canon(d)?.let { out.add(MassStep.Ordinary(it, canon = true)) }
        ord("pater")
        ord("libera")
        when {
            vigil -> Unit // no Agnus Dei at the Vigil
            d.requiem -> ord("agnus-requiem")
            d.triduum == Triduum.HOLY_THURSDAY -> ord("agnus") { agnusThriceMiserere(it) }
            else -> ord("agnus")
        }
        // The prayer for peace (Dómine Jesu Christe, qui dixísti) is left out
        // at Requiems, on Holy Thursday and at the Vigil (no Pax).
        ord("orationes-ante-communionem") {
            if (d.requiem || d.triduum != Triduum.NONE) it.copy(body = it.body.drop(1).let { b ->
                if (b.isNotEmpty() && b[0].rubric == null) listOf(b[0].copy(rubric = it.body.first().rubric)) + b.drop(1) else b
            }) else it
        }
        ord("panem-caelestem")
        ord("domine")
        ord("communio-sacerdotis")
        // The Confiteor and communion of the faithful (retained in
        // preconciliar practice; suppressed by Inter Oecumenici 1964).
        ord("confiteor-communion")
        // At the Vigil, Lauds of Easter (Vespers before 1955) take the place of the Communion antiphon.
        if (!vigil) out.add(MassStep.Proper(MassPart.COMMUNION, p.communion))
        ord("ablutiones")
        out.addAll(ceremonies(d, Slot.POSTCOMMUNION))
        out.addAll(prayers(d, MassPart.POSTCOMMUNION, p.postcommunion))
        // Lenten ferias: the Prayer over the People.
        p.superPopulum?.let { out.add(MassStep.Proper(MassPart.SUPER_POPULUM, it)) }

        // The dismissal precedes the Placeat; the blessing is left out at
        // Requiems and on Holy Thursday.
        ord(dismissalSlug(d))
        ord("placeat")
        if (!d.requiem && d.triduum != Triduum.HOLY_THURSDAY) ord("benedictio")
        lastGospelSlug(d, gospelIsPrologue = p.gospel.lat.contains("In princípio erat Verbum"))?.let { slug ->
            val own = if (slug == "ultimum") commemoratedLastGospel(d) else null
            when {
                own != null -> out.add(MassStep.Ordinary(own))
                slug != "ultimum-palm-sunday" -> ord(slug)
                // After the blessing of palms: St John's, and from 1955 none.
                d.rite == MissalRite.PRE_1955 -> {
                    ord("ultimum") { withNote(it, ContentStore.uiString("missal.note.after_palms",
                        "When the Mass follows the blessing of palms:")) }
                    ord(slug)
                }
                else -> ord(slug) { withNote(it, ContentStore.uiString("missal.note.no_last_gospel",
                    "There is no Last Gospel when the Mass follows the blessing of palms.")) }
            }
        }
        // Leonine Prayers — after Low Mass (a setting); not on Holy Thursday.
        if (showLeonine && d.triduum == Triduum.NONE && d.temporal != "quad6-4") ord("leonine")
        out.addAll(ceremonies(d, Slot.AFTER))
        return out
    }
}
