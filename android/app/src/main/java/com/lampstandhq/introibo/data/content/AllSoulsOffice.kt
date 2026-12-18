package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * All Souls (the Commemoration of All the Faithful Departed) as Divinum
 * Officium prints it in each book. The day is the Office of the Dead with
 * its own lessons, little hours and Compline, and DO's own rules for its days
 * (moved to the 3rd when the 2nd is a Sunday; in the older books its Vespers
 * are of the following day; in Divino Afflatu the Compline of the Dead is
 * said on the evening before). Like the Monastic Breviary (MonasticOffice),
 * the apps show DO's page for those hours instead of assembling them
 * (scripts/office_qa/do_allsouls_extract.py → build_office_allsouls.py).
 *
 *   office_allsouls.json     texts [[lat, en]], parts, hours (part lists),
 *                            days {"1962"|"1955"|"pre1955"|"monastic": {"yyyy-mm-dd": {hour slug: hour}}}
 *   office_allsouls_es.json  the Spanish of every text, index for index ("" where DO prints none)
 *   office_allsouls_fr.json  the French, likewise
 *
 * iOS mirror: Introibo/Data/AllSoulsOffice.swift
 */
class AllSoulsOffice(
    private val read: (String) -> String?,
    private val json: Json,
) {
    @Serializable
    data class Bundle(
        val texts: List<List<String?>> = emptyList(),
        val parts: List<MonasticOffice.MPart> = emptyList(),
        val hours: List<List<Int>> = emptyList(),
        val days: Map<String, Map<String, Map<String, Int>>> = emptyMap(),
    )

    private val bundle: Bundle by lazy {
        read("office_allsouls.json")?.let { runCatching { json.decodeFromString<Bundle>(it) }.getOrNull() } ?: Bundle()
    }
    private val vernacular = HashMap<String, List<String?>>()

    private fun column(lang: VernacularLanguage): List<String?>? {
        val code = lang.rawValue
        if (code == "en") return null
        return vernacular.getOrPut(code) {
            read("office_allsouls_$code.json")?.let { runCatching { json.decodeFromString<List<String?>>(it) }.getOrNull() } ?: emptyList()
        }
    }

    private fun key(date: java.time.LocalDate) = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)

    /** Whether DO's page stands for [slug] on [date] in [book]. */
    fun covers(book: String, date: java.time.LocalDate, slug: String): Boolean =
        bundle.days[book]?.get(key(date))?.containsKey(slug) == true

    /** [template] with DO's [book] page for its hour on [date], or null where the day is assembled. */
    fun hour(template: Hour, book: String, date: java.time.LocalDate, lang: VernacularLanguage): Hour? {
        val h = bundle.days[book]?.get(key(date))?.get(template.slug) ?: return null
        val ids = bundle.hours.getOrNull(h) ?: return null
        return template.copy(parts = MonasticOffice.render(ids, bundle.texts, bundle.parts, column(lang)))
    }
}
