package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.MissalRite

/**
 * The last touches on an assembled hour, after the vernacular overlay (so
 * they see the reader's language), each one a text Divinum Officium prints
 * that the layers before leave out or leave raw:
 *
 *  - DO's "_" line (a pause) is never text: a blank line between a hymn's
 *    stanzas, dropped elsewhere (the collects of St Peter and St Paul);
 *  - an antiphon part left without text (the psalms of the Triduum and the
 *    Easter octave have none) is not drawn as an empty heading;
 *  - "$ant" in Psalm 94 as a nocturn psalm (the Epiphany) is its antiphon;
 *  - Vexilla Regis' "O Crux, ave" stanza takes DO's seasonal line
 *    ("Hoc Passiónis témpore" in Passiontide, "Paschále quæ fers gáudium"
 *    in Paschaltide) in place of the Exaltation's "In hac triúmphi glória";
 *  - the kneeling rubric DO prints before Ave maris stella and Veni Creátor,
 *    and the reverences and the kneeling of the Te Deum;
 *  - "Jube, Dómine, benedícere" under the 1960 rubrics (DO's Jube domne), at
 *    Matins and Compline as already at Prime;
 *  - Compline's "Custódi nos" with its Paschal alleluias, and not at all in
 *    the Easter octave (Hæc dies stands in its place);
 *  - in Paschaltide every antiphon ends with an alleluia (DO postprocess_ant:
 *    the canticles', the psalms', the invitatory's), but Hæc dies;
 *  - the Office of Our Lady on Saturday takes Commune C10's absolution and
 *    blessings at Matins (DO specmatins), not the weekday's;
 *  - the older books' rubric on "Jube, Dómine" in private recitation, once
 *    before the hour's first "Jube, domne" (DO prints it at each).
 *
 * The vernacular texts are DO's own (its English, Spanish and French
 * columns); a language DO has no text for keeps what the overlay gave.
 * Swift mirror: Introibo/Data/OfficeFinish.swift
 */
object OfficeFinish {

    fun apply(parts: List<Hour.Part>, hourSlug: String, rite: MissalRite, office: OfficeRubrics.Office?, lang: String): List<Hour.Part> {
        val dayName = office?.dayName ?: ""
        val key = if (office != null && office.temporal) office.key.lowercase() else ""
        val paschal = dayName.startsWith("Pasc") && office != null && !office.ruleHas("C9|C12") && office.communeKey != "C9" && office.communeKey != "C12"
        val out = ArrayList<Hour.Part>(parts.size + 2)
        // DO: a winner from Commune C10 (Our Lady on Saturday, in all its seasonal forms C10a, C10b...)
        val c10 = hourSlug == "matutinum" && office != null && (office.isC10 || office.communeKey?.startsWith("C10") == true)
        var blessing = 0
        var extraChorum = rite == MissalRite.PRE_1955
        for (p0 in parts) {
            var p = stanzaMarks(p0)
            if (p.type == "antiphon" && p.lat.isNullOrBlank() && p.eng.isNullOrBlank()) continue
            if (p.type == "psalm" || p.type == "canticle") p = antInPsalm(teDeum(p, lang))
            if (paschal) p = paschalAntiphon(p, lang)
            if (p.type == "hymn") {
                p = vexilla(p, dayName, lang)
                kneel(p, lang)?.let { r -> if (out.lastOrNull()?.lat != r.lat) out += r }
            }
            if (p.type == "vr" && c10) {
                if (p.label == "Absolutio") p = p.copy(lat = C10[0][0], eng = c10Text(0, lang))
                else if ((p.label ?: "").startsWith("Blessing before") && blessing < 3) { blessing++; p = p.copy(lat = C10[blessing][0], eng = c10Text(blessing, lang)) }
            }
            if (extraChorum && (p.lat ?: "").contains("Jube, domne, benedícere")) {
                out += Hour.Part(type = "rubric", lat = EXTRA_CHORUM)
                extraChorum = false
            }
            if (p.type == "vr") {
                p = jube(p, hourSlug, rite, lang)
                if (hourSlug == "completorium" && (p.lat ?: "").startsWith("Custódi nos")) {
                    if (key.startsWith("pasc0") || key.startsWith("quad6-6")) continue
                    if (dayName.startsWith("Pasc")) p = alleluia(p, lang)
                }
            }
            out += p
        }
        return out
    }

    // ---- Commune C10 (DO Commune/C10.txt [Benedictio], in each language) ----

    private val C10 = listOf(
        listOf("Précibus et méritis beátæ Maríæ semper Vírginis et ómnium Sanctórum, perdúcat nos Dóminus ad regna cælórum.",
            "May the prayers and merits of blessed Mary ever Virgin and all the Saints bring us to the kingdom of heaven.",
            "Por las preces y los méritos de la Bienaventurada siempre Virgen María y de todos los Santos, el Señor nos conduzca a la unión de su divino Hijo.",
            "Que par les prières et les mérites de la bienheureuse Marie toujours Vierge et de tous les saints, le Seigneur nous conduise au royaume des Cieux."),
        listOf("Nos cum prole pia benedícat Virgo María.", "May the Virgin Mary with her Loving Offspring bless us.",
            "La bienaventurada Virgen María nos bendiga en unión de su divino Hijo.", "Que la Vierge Marie nous obtienne la bénédiction de Son divin Fils."),
        listOf("Ipsa Virgo Vírginum intercédat pro nobis ad Dóminum.", "May the Virgin of virgins, intercede for us to the Lord.",
            "La Virgen de las vírgenes interceda por nosotros delante del Señor.", "Que la Vierge des vierges Elle-même, intercède pour nous auprès du Seigneur."),
        listOf("Per Vírginem matrem concédat nobis Dóminus salútem et pacem.", "Through the Virgin Mother, the Lord grant us salvation and peace.",
            "Por la Virgen Madre nos conceda el Señor la salud y la paz.", "Par la Vierge Mère, donnez-nous Seigneur, le salut et la paix."),
    )

    private fun c10Text(i: Int, lang: String) = C10[i][when (lang) { "es" -> 2; "fr" -> 3; else -> 1 }]

    /** DO Psalterium/Common/Rubricae [Jube] (its Latin column only). */
    private const val EXTRA_CHORUM = "Extra Chorum, quando ab uno tantum recitatur Officium dicitur: «Jube, Dómine, benedícere;» et subjungitur congruens Benedictio."

    // ---- DO's "_" ----

    private val BLANKS = Regex("\n{3,}")

    private fun marks(t: String?, hymn: Boolean): String? {
        if (t == null || !t.contains('_')) return t
        val ls = t.split("\n")
        if (ls.none { it.trim() == "_" }) return t
        return if (hymn) ls.joinToString("\n") { if (it.trim() == "_") "" else it }.replace(BLANKS, "\n\n").trim('\n')
        else ls.filter { it.trim() != "_" }.joinToString("\n")
    }

    private fun stanzaMarks(p: Hour.Part): Hour.Part {
        val h = p.type == "hymn"
        val fields = listOf(p.lat, p.eng, p.latR, p.engR, p.antiphonLat, p.antiphonEng)
        if (fields.none { it != null && it.contains('_') }) return p
        return p.copy(lat = marks(p.lat, h), eng = marks(p.eng, h), latR = marks(p.latR, h), engR = marks(p.engR, h),
            antiphonLat = marks(p.antiphonLat, h), antiphonEng = marks(p.antiphonEng, h))
    }

    // ---- "$ant" ----

    private fun antInPsalm(p: Hour.Part): Hour.Part {
        val vs = p.verses ?: return p
        if (vs.none { it.lat.trim() == "\$ant" }) return p
        val a = p.antiphonLat ?: return p.copy(verses = vs.filter { it.lat.trim() != "\$ant" })
        val e = p.antiphonEng ?: a
        return p.copy(verses = vs.map { if (it.lat.trim() == "\$ant") Hour.Part.Verse("Ant. $a", "Ant. $e") else it })
    }

    // ---- Vexilla Regis ----

    private const val OCRUX = "O Crux, ave, spes única,"
    private const val TRIUMPHI = "In hac triúmphi glória"

    private fun vexilla(p: Hour.Part, dayName: String, lang: String): Hour.Part {
        val lat = p.lat ?: return p
        if (!lat.contains("$OCRUX\n$TRIUMPHI")) return p
        val passion = Regex("^Quad[56]").containsMatchIn(dayName)
        val pasch = dayName.startsWith("Pasc")
        if (!passion && !pasch) return p
        val newLat = lat.replace("$OCRUX\n$TRIUMPHI", OCRUX + "\n" + if (passion) "Hoc Passiónis témpore" else "Paschále quæ fers gáudium")
        // DO's English and French columns carry the same three lines (its Spanish has one form only)
        val swaps = when (lang) {
            "en" -> "On this triumphant day avail" to (if (passion) "This holy Passiontide avail" else "Thou joy of Eastertide, avail")
            "fr" -> "En ce jour triomphant," to (if (passion) "En ce temps de la Passion," else "En ce temps de la joie Pascale,")
            else -> null
        }
        val eng = if (swaps != null) p.eng?.replace(swaps.first, swaps.second) else p.eng
        return p.copy(lat = newLat, eng = eng)
    }

    // ---- kneeling and reverences ----

    private fun kneel(p: Hour.Part, lang: String): Hour.Part? {
        val lat = p.lat ?: return null
        val (l, v) = when {
            lat.startsWith("Ave maris stella") -> "Prima stropha sequentis hymni dicitur flexis genibus." to when (lang) {
                "es" -> "La primera estrofa de este himno se dice de rodillas."
                "fr" -> "La première strophe de l’Hymne suivante est dite à genoux."
                else -> "The first verse of the following hymn is said genuflecting."
            }
            lat.startsWith("Veni Creátor Spíritus") -> "Prima stropha hymni sequentis dicitur flexis genibus." to when (lang) {
                "es" -> "La primera estrofa del himno se dice de rodillas."
                "fr" -> "La première strophe de l’hymne suivant est dite à genoux."
                else -> "The first verse of the following hymn is said genuflecting."
            }
            else -> return null
        }
        return Hour.Part(type = "rubric", lat = l, eng = v)
    }

    /** The Te Deum's reverences and its kneeling verse, as DO prints them (Psalterium/Common/Prayers [Te Deum]). */
    private fun teDeum(p: Hour.Part, lang: String): Hour.Part {
        if (!(p.label ?: "").contains("Te Deum") && p.variationKey != "matutinum.canticle") return p
        val vs = p.verses ?: return p
        fun marks(i: Int): Pair<String, String> {
            val lat = listOf("(Fit reverentia)", "(Fit reverentia)", "(Sequens versus dicitur flexis genibus)", "(Fit reverentia, secundum consuetudinem)")[i]
            val v = when (lang) {
                "es" -> listOf("(Reverencia)", "(Reverencia)", "(El siguiente verso se dice de rodillas.)", "(Reverencia, como es costumbre)")
                "fr" -> listOf("(On s’incline)", "(On s’incline)", "(Le verset suivant se dit à genoux)", "(On s’incline selon la coutume)")
                else -> listOf("(bow head)", "(During the following verse all make a profound bow)", "(Kneel for the following verse)", "(During the following verse, by local custom, all make a profound bow)")
            }[i]
            return lat to v
        }
        val starts = listOf("Sanctus, Sanctus, Sanctus", "Tu, ad liberándum", "Te ergo quǽsumus", "Et laudámus nomen tuum")
        var changed = false
        val nv = vs.map { v ->
            val i = starts.indexOfFirst { v.lat.startsWith(it) }
            if (i < 0) v else {
                changed = true
                val (l, e) = marks(i)
                Hour.Part.Verse("$l ${v.lat}", if (v.eng.isBlank()) v.eng else "$e ${v.eng}")
            }
        }
        return if (changed) p.copy(verses = nv) else p
    }

    // ---- Jube, Dómine ----

    private fun jube(p: Hour.Part, hourSlug: String, rite: MissalRite, lang: String): Hour.Part {
        val lat = p.lat ?: return p
        if (hourSlug != "matutinum" && hourSlug != "completorium") return p
        val t = lat.trim()
        if (t != "Jube, domne, benedícere." && t != "Iube, dómne, benedícere.") return p
        if (rite != MissalRite.RITE_1962) return p.copy(lat = "Jube, domne, benedícere.")
        val eng = when (p.eng?.trim()) {
            "Pray, sir, a blessing." -> "Pray, Lord, a blessing."
            "Veuillez, père, bénir." -> "Veuillez, Seigneur, bénir."
            else -> p.eng
        }
        return p.copy(lat = "Jube, Dómine, benedícere.", eng = eng)
    }

    // ---- Paschal alleluias (DO ensure_single_alleluia) ----

    private val ALLELUIA = Regex("allel[uú][ij]a|aleluya|alléluia", RegexOption.IGNORE_CASE)

    private fun single(t: String?, word: String): String? {
        if (t.isNullOrBlank() || ALLELUIA.containsMatchIn(t.takeLast(14))) return t
        return t.trimEnd().trimEnd('.', ',', ';', ':') + ", $word."
    }

    private fun word(lang: String) = when (lang) { "es" -> "aleluya"; "fr" -> "alléluia"; else -> "alleluia" }

    private fun paschalAntiphon(p: Hour.Part, lang: String): Hour.Part {
        val w = word(lang)
        fun skip(t: String?) = t == null || t.trimStart().startsWith("Hæc dies")
        return when {
            p.type == "antiphon" && !p.lat.isNullOrBlank() && !skip(p.lat) ->
                p.copy(lat = single(p.lat, "allelúja"), eng = single(p.eng, w))
            (p.type == "psalm" || p.type == "canticle") && !p.antiphonLat.isNullOrBlank() && !skip(p.antiphonLat) ->
                p.copy(antiphonLat = single(p.antiphonLat, "allelúja"), antiphonEng = single(p.antiphonEng, w))
            else -> p
        }
    }

    private fun alleluia(p: Hour.Part, lang: String): Hour.Part {
        val w = when (lang) { "es" -> "aleluya"; "fr" -> "alléluia"; else -> "alleluia" }
        return p.copy(lat = single(p.lat, "allelúja"), latR = single(p.latR, "allelúja"), eng = single(p.eng, w), engR = single(p.engR, w))
    }
}
