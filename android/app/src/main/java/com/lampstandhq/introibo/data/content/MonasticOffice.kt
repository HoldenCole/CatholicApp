package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The 1963 Monastic Breviary (Breviarium Monasticum) as Divinum Officium
 * prints it. The hours are not re-derived by rule: like the Matins lessons
 * of the Roman books, the apps show DO's own text for each date of the table
 * (scripts/office_qa/do_monastic_extract.py → build_office_monastic.py).
 *
 *   office_monastic.json     texts [[lat, en]], parts, hours (part lists), days {date: [hour per HOURS]}
 *   office_monastic_es.json  the Spanish of every text, index for index (null where none)
 *   office_monastic_fr.json  the French, likewise
 *
 * A vernacular text the column lacks falls back to the English, then to
 * the Latin, as everywhere in the Office.
 *
 * iOS mirror: Introibo/Data/MonasticOffice.swift
 */
class MonasticOffice(
    private val read: (String) -> String?,
    private val json: Json,
) {
    @Serializable
    data class Bundle(
        val texts: List<List<String?>> = emptyList(),
        val parts: List<MPart> = emptyList(),
        val hours: List<List<Int>> = emptyList(),
        val days: Map<String, List<Int>> = emptyMap(),
    )

    /** One part: [t] its type, the rest indices into [Bundle.texts]. */
    @Serializable
    data class MPart(
        val t: String,
        val l: Int? = null,
        val x: Int? = null,
        val r: Int? = null,
        val v: List<Int>? = null,
        val ti: Int? = null,
        val f: Int? = null,
    )

    private val bundle: Bundle by lazy {
        read("office_monastic.json")?.let { runCatching { json.decodeFromString<Bundle>(it) }.getOrNull() } ?: Bundle()
    }
    private val vernacular = HashMap<String, List<String?>>()

    private fun column(lang: VernacularLanguage): List<String?>? {
        val code = lang.rawValue
        if (code == "en") return null
        return vernacular.getOrPut(code) {
            read("office_monastic_$code.json")?.let { runCatching { json.decodeFromString<List<String?>>(it) }.getOrNull() } ?: emptyList()
        }
    }

    /** The dates the table covers ("yyyy-mm-dd"). */
    fun covers(date: java.time.LocalDate): Boolean = bundle.days.containsKey(key(date))

    private fun key(date: java.time.LocalDate) = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)

    /** [template] (its name, time, glyph, introduction) with the monastic hour of [date], or null outside the table. */
    fun hour(template: Hour, date: java.time.LocalDate, lang: VernacularLanguage): Hour? {
        val row = bundle.days[key(date)] ?: return null
        val index = HOURS.indexOf(template.slug)
        if (index < 0 || index >= row.size) return null
        val parts = bundle.hours.getOrNull(row[index])?.let { render(it, bundle.texts, bundle.parts, column(lang)) }.orEmpty()
        return template.copy(parts = parts)
    }

    companion object {
        /** The order of a day's hours in the table. */
        val HOURS = listOf("matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium")

        /**
         * The parts [ids] of a bundle cut from Divinum Officium (this table, or the
         * Office of the Dead's: DeadOffice) as the Office views draw them; [col] is
         * the vernacular column (null in English), falling back to the English, then the Latin.
         */
        fun render(ids: List<Int>, texts: List<List<String?>>, bparts: List<MPart>, col: List<String?>?): List<Hour.Part> {
            fun lat(i: Int?): String? = i?.let { texts.getOrNull(it)?.getOrNull(0) }
            fun ver(i: Int?): String? {
                if (i == null) return null
                val t = texts.getOrNull(i) ?: return null
                return col?.getOrNull(i) ?: t.getOrNull(1) ?: t.getOrNull(0)
            }
            return ids.mapNotNull { pid ->
                val p = bparts.getOrNull(pid) ?: return@mapNotNull null
                when (p.t) {
                    "psalm", "canticle" -> Hour.Part(
                        type = p.t, label = lat(p.l),
                        verses = p.v.orEmpty().map { Hour.Part.Verse(lat(it) ?: "", ver(it) ?: "") },
                    )
                    "heading" -> Hour.Part(type = "heading", label = lat(p.l))
                    "hymn" -> Hour.Part(type = "hymn", label = lat(p.l), title = lat(p.ti), lat = lat(p.x), eng = ver(p.x))
                    "vr" -> if (p.x == null && p.r == null) null else Hour.Part(
                        type = "vr", label = lat(p.l),
                        lat = lat(p.x) ?: lat(p.r), eng = ver(p.x) ?: ver(p.r),
                        latR = if (p.x != null) lat(p.r) else null, engR = if (p.x != null) ver(p.r) else null,
                    )
                    "reading", "capitulum" -> Hour.Part(type = "reading", label = lat(p.l), ref = lat(p.f), lat = lat(p.x), eng = ver(p.x))
                    else -> Hour.Part(type = p.t, label = lat(p.l), ref = lat(p.f), lat = lat(p.x), eng = ver(p.x))
                }
            }
        }
    }
}
