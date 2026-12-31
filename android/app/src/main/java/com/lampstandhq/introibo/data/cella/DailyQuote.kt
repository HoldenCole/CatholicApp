package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.model.strippingEm
import com.lampstandhq.introibo.storage.settings.MissalRite
import java.time.LocalDate

/** The quote on the home page. iOS mirror: Introibo/Data/Cella/DailyQuote.swift. */
data class DailyQuote(
    val label: String,
    val ref: String,
    val lat: String,
    val eng: String,
    /** What a tap opens, if anything (CellaNav). */
    val link: String? = null,
) {
    /** What the reader has chosen in Settings; [NONE] leaves the quote out. */
    enum class Choice(val rawValue: String, private val key: String, private val en: String) {
        PSALM("psalm", "psalm", "Psalm of the day"),
        GOSPEL("gospel", "gospel", "The day’s Gospel"),
        IMITATION("imitation", "imitation", "The Imitation of Christ"),
        SAINTS("saints", "saints", "Sayings of the saints"),
        OWN("own", "own", "Your own words"),
        NONE("none", "none", "No quote");

        val label: String get() = ContentStore.uiString("settings.quote.$key", en)

        companion object { fun fromRaw(raw: String?): Choice = entries.firstOrNull { it.rawValue == raw } ?: PSALM }
    }

    companion object {
        fun of(choice: Choice, own: String, date: LocalDate, rite: MissalRite): DailyQuote? = when (choice) {
            Choice.PSALM -> DailyPsalm.verse(date).let { DailyQuote("Psalmus Hodiernus", it.ref, it.latin, it.english, Library.parse(it.ref)?.link) }
            Choice.GOSPEL -> gospel(date, rite)
            Choice.IMITATION -> CellaDay.imitation(date)?.let { (id, c) ->
                DailyQuote("De Imitatione Christi", "${CellaDay.roman(id.substringBefore("-").toInt())}, ${id.substringAfter("-")}",
                    opening(c.l), if (Library.hasVernacular) opening(c.e) else "", "imitation:$id")
            }
            Choice.SAINTS -> ContentStore.saints.takeIf { it.isNotEmpty() }?.let { s ->
                val saint = s[(date.dayOfYear - 1) % s.size]
                DailyQuote("Dicta Sanctorum", saint.name, "", saint.quote.strippingEm, "saint:${saint.slug}")
            }
            Choice.OWN -> own.trim().takeIf { it.isNotEmpty() }?.let { DailyQuote("", "", "", it) }
            Choice.NONE -> null
        }

        /** The last verse of the day's Gospel, where our Lord's words most often close it. */
        private fun gospel(date: LocalDate, rite: MissalRite): DailyQuote? {
            val g = ContentStore.properForDate(date, rite)?.gospel ?: return null
            val ref = Library.parse(g.ref) ?: return null
            val book = Library.book(ref.book) ?: return null
            // The last number of the reference ("26:36-75; 27:1-60" ends in another chapter).
            val end = Regex("""(?:(\d+):)?(?:\d+-)?(\d+)\D*$""").find(g.ref)
            val chapter = Regex("""(\d+):""").findAll(g.ref).lastOrNull()?.groupValues?.get(1)?.toInt() ?: ref.chapter
            val verse = end?.groupValues?.get(2)?.toInt() ?: return null
            val lat = book.lat.getOrNull(chapter - 1)?.getOrNull(verse - 1) ?: return null
            val eng = if (Library.hasVernacular) book.eng[chapter - 1][verse - 1] else lastSentence(g.eng.strippingEm)
            return DailyQuote("Evangelium", Library.title(BibleRef(ref.book, chapter)) + ":$verse", lat, eng, BibleRef(ref.book, chapter, verse).link)
        }

        // A plain space only: French sets a no-break space before the closing quotation mark.
        private val SENTENCE = Regex("""(?<=[.!?][”»"’]?)[ \n]+""")

        /** The first sentences of a chapter, up to about [max] letters. */
        internal fun opening(paragraphs: List<String>, max: Int = 200): String {
            val s = (paragraphs.firstOrNull() ?: "").split(SENTENCE)
            var out = s.first()
            for (x in s.drop(1)) { if (out.length + x.length > max) break; out += " $x" }
            return out
        }

        internal fun lastSentence(text: String, min: Int = 40): String {
            val s = text.trim().split(SENTENCE)
            var out = s.last()
            for (x in s.dropLast(1).reversed()) { if (out.length >= min) break; out = "$x $out" }
            return out
        }
    }
}
