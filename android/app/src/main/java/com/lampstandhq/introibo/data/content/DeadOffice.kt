package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.OfficeForm
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The Office of the Dead (Officium Defunctorum) as Divinum Officium prints
 * its votive office (Commune C9) in each book: Vespers, Matins and Lauds,
 * shown on one page in that order. As for the Monastic Breviary
 * (MonasticOffice), the apps show DO's own text rather than re-deriving it
 * (scripts/office_qa/do_dead_extract.py → build_office_dead.py).
 *
 *   office_dead.json     texts [[lat, en]], parts, hours (part lists),
 *                        books {"1962"|"1955"|"pre1955"|"monastic": [vesperae, matutinum, laudes]},
 *                        nocturns {book: [Matins with the 1st, 2nd, 3rd nocturn]}
 *   office_dead_es.json  the Spanish of every text, index for index (null where none)
 *   office_dead_fr.json  the French, likewise
 *
 * The book follows the Office form chosen in Settings: the Monastic
 * Breviary's when that is chosen, else the Roman book of the Missal rite.
 * Where Matins has a single nocturn (1955), DO says the one of the weekday:
 * the 1st on Sunday, Monday and Thursday, the 2nd on Tuesday and Friday,
 * the 3rd on Wednesday and Saturday.
 *
 * iOS mirror: Introibo/Data/DeadOffice.swift
 */
class DeadOffice(
    private val read: (String) -> String?,
    private val json: Json,
) {
    @Serializable
    data class Bundle(
        val texts: List<List<String?>> = emptyList(),
        val parts: List<MonasticOffice.MPart> = emptyList(),
        val hours: List<List<Int>> = emptyList(),
        val books: Map<String, List<Int>> = emptyMap(),
        val nocturns: Map<String, List<Int>> = emptyMap(),
    )

    private val bundle: Bundle by lazy {
        read("office_dead.json")?.let { runCatching { json.decodeFromString<Bundle>(it) }.getOrNull() } ?: Bundle()
    }
    private val vernacular = HashMap<String, List<String?>>()

    private fun column(lang: VernacularLanguage): List<String?>? {
        val code = lang.rawValue
        if (code == "en") return null
        return vernacular.getOrPut(code) {
            read("office_dead_$code.json")?.let { runCatching { json.decodeFromString<List<String?>>(it) }.getOrNull() } ?: emptyList()
        }
    }

    /** [template] (its name, description, glyph) with the Office of the Dead of [book] on [date], or null when the bundle lacks it. */
    fun hour(template: Hour, book: String, lang: VernacularLanguage, date: java.time.LocalDate): Hour? {
        var row = bundle.books[book] ?: return null
        bundle.nocturns[book]?.getOrNull(nocturn(date))?.takeIf { row.size > 1 }?.let { m -> row = row.toMutableList().also { it[1] = m } }
        val col = column(lang)
        val parts = row.flatMap { h -> bundle.hours.getOrNull(h)?.let { MonasticOffice.render(it, bundle.texts, bundle.parts, col) }.orEmpty() }
        if (parts.isEmpty()) return null
        return template.copy(parts = parts)
    }

    companion object {
        const val SLUG = "office-of-the-dead"
        val BOOKS = listOf("1962", "1955", "pre1955", "monastic")

        /** The single nocturn of [date] (0, 1, 2): the 1st on Sunday, Monday and Thursday, the 2nd on Tuesday and Friday, the 3rd on Wednesday and Saturday. */
        fun nocturn(date: java.time.LocalDate): Int = (date.dayOfWeek.value - 1) % 3

        /** The book of the Office form chosen in Settings: the Monastic Breviary, else the Roman book of [rite]. */
        fun book(rite: MissalRite, form: OfficeForm): String =
            if (form == OfficeForm.MONASTIC_1963) "monastic" else rite.rawValue

        /**
         * Where the part [index] of [from] (a search hit's anchor, indexed on the
         * 1962 book) falls in [to] (the reader's book): the same text at the same
         * occurrence, else the nearest index [to] has.
         */
        fun anchor(index: Int, from: Hour, to: Hour): Int {
            val key = from.parts.getOrNull(index)?.let(::key) ?: return index.coerceIn(0, (to.parts.size - 1).coerceAtLeast(0))
            val nth = from.parts.take(index).count { key(it) == key }
            val hits = to.parts.indices.filter { key(to.parts[it]) == key }
            return hits.getOrNull(nth) ?: hits.lastOrNull() ?: index.coerceIn(0, (to.parts.size - 1).coerceAtLeast(0))
        }

        private fun key(p: Hour.Part): String =
            listOf(p.type, p.label, p.lat, p.verses?.firstOrNull()?.lat).joinToString("\u0001")
    }
}
