package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.model.strippingEm
import com.lampstandhq.introibo.storage.settings.MissalRite
import java.time.LocalDate

/** A piece of a page, drawn by CellaReader. */
sealed interface CellaBlock {
    data class Heading(val text: String) : CellaBlock

    /** Latin and vernacular of the same words, shown by the reader's language setting. */
    data class Line(val lat: String, val eng: String) : CellaBlock

    /** A long text with its Latin; one is shown at a time. Either may be empty. */
    data class Text(val eng: List<String>, val lat: List<String> = emptyList()) : CellaBlock

    data class Note(val text: String) : CellaBlock

    /** A link to another screen (CellaNav). */
    data class Open(val link: String, val label: String) : CellaBlock
}

/** One screen of the reader. An item has one or more; the last one's button ticks it. */
data class CellaPage(
    val item: CellaItem,
    val index: Int,
    val count: Int,
    val title: String,
    val sub: String = "",
    /** "I", "II", "III" above the title. */
    val numeral: String = "",
    /** Beads to tap, when the prayer is said more than once. */
    val beads: Int = 0,
    val blocks: List<CellaBlock>,
) {
    val last: Boolean get() = index == count - 1
}

/**
 * The pages of each item: a novena's day and a chaplet step by step, a prayer
 * or a reading on one page. iOS mirror: Introibo/Data/Cella/CellaPages.swift.
 */
object CellaPages {
    private fun ui(key: String, en: String) = CellaDay.ui(key, en)

    private class Draft(val title: String, val sub: String = "", val numeral: String = "", val beads: Int = 0, val blocks: List<CellaBlock>)

    fun of(items: List<CellaItem>, date: LocalDate, plan: CellaPlan, rite: MissalRite, latinOnly: Boolean = false): List<CellaPage> =
        items.flatMap { item ->
            val drafts = drafts(item, date, plan, rite, latinOnly)
            drafts.mapIndexed { i, d -> CellaPage(item, i, drafts.size, d.title, d.sub, d.numeral, d.beads, d.blocks) }
        }

    private fun drafts(item: CellaItem, date: LocalDate, plan: CellaPlan, rite: MissalRite, latinOnly: Boolean): List<Draft> {
        val rest = item.id.substringAfter(":")
        fun one(vararg b: CellaBlock) = listOf(Draft(item.title, item.sub, blocks = b.toList()))
        return when (item.id.substringBefore(":")) {
            "prayer" -> if (rest.startsWith("office-")) one(CellaBlock.Open(item.id, ui("open_hour", "Open the Office"))) else {
                val p = ContentStore.prayer(rest) ?: return emptyList()
                one(*(p.lines.map { CellaBlock.Line(it.lat.strippingEm, it.eng.strippingEm) }.toTypedArray()))
            }
            "devotion" -> devotion(item, rest, date, plan)
            "practice" -> {
                val p = CellaDay.practice(rest) ?: return emptyList()
                one(*listOfNotNull(CellaBlock.Text(listOf(p.d)), p.link?.let { CellaBlock.Open(it, linkTitle(it)) }).toTypedArray())
            }
            "saint" -> {
                val s = ContentStore.saint(rest) ?: return emptyList()
                one(CellaBlock.Text(listOf(s.quote.strippingEm)), CellaBlock.Open(item.id, ui("open_saint", "Open the practices")))
            }
            "open" -> one(CellaBlock.Open(item.id, ui("open", "Open")))
            "reading" -> reading(item, rest, date, rite, latinOnly)
            else -> emptyList()
        }
    }

    private fun devotion(item: CellaItem, slug: String, date: LocalDate, plan: CellaPlan): List<Draft> {
        val d = ContentStore.devotion(slug) ?: return emptyList()
        // Opened again on a day already prayed, or from the library: that day, or the first.
        val n = if (d.isNovena) (plan.novenaDay(d, date) ?: 0) else 0
        val day = d.days[n]
        return day.steps.mapIndexed { i, s ->
            val meditation = s.n in listOf("I", "II", "III")
            Draft(
                title = s.h.ifEmpty { day.title.ifEmpty { d.title } },
                sub = if (s.n != null && !meditation) s.n else if (i == 0) day.title else "",
                numeral = if (meditation) s.n!! else "",
                beads = s.times ?: 0,
                blocks = s.lines.map { CellaBlock.Line(it.lat, it.eng) } +
                    (if (i == day.steps.lastIndex && d.source.isNotEmpty()) listOf(CellaBlock.Note(d.source)) else emptyList()),
            )
        }
    }

    private fun reading(item: CellaItem, which: String, date: LocalDate, rite: MissalRite, latinOnly: Boolean): List<Draft> {
        val day = CellaDay.dayName(date, rite, latinOnly)
        return when (which) {
            "daily" -> {
                val p = ContentStore.properForDate(date, rite) ?: return emptyList()
                val b = mutableListOf<CellaBlock>()
                fun add(name: String, ref: String, lat: String, eng: String) {
                    if (lat.isBlank()) return
                    b += CellaBlock.Heading(name)
                    if (ref.isNotBlank()) b += CellaBlock.Note(CellaDay.displayRef(ref, latinOnly))
                    b += CellaBlock.Line(lat.strippingEm, eng.strippingEm)
                    Library.parse(ref)?.let { b += CellaBlock.Open(it.link, ui("whole_chapter", "Read {0}").replace("{0}", Library.title(it))) }
                }
                p.lessons?.forEach { add(ui("lesson", "Lesson"), it.lesson.ref, it.lesson.lat, it.lesson.eng) }
                add(ui("epistle", "Epistle"), p.epistle.ref, p.epistle.lat, p.epistle.eng)
                add(ui("gospel", "Gospel"), p.gospel.ref, p.gospel.lat, p.gospel.eng)
                listOf(Draft(item.title, day, blocks = b))
            }
            "saint" -> listOf(Draft(item.title, day, blocks = listOf(CellaBlock.Heading(ui("martyrology", "From the Roman Martyrology"))) +
                CellaDay.martyrology(date).map { CellaBlock.Line(it.lat, it.eng) }))
            "psalm" -> {
                val v = DailyPsalm.verse(date)
                listOf(Draft(item.title, item.sub, blocks = listOfNotNull(CellaBlock.Line(v.latin, v.english),
                    Library.parse(v.ref)?.let { CellaBlock.Open(it.link, ui("whole_psalm", "Read the whole psalm")) })))
            }
            "homily" -> listOf(Draft(item.title, day, blocks = CellaDay.homily(date, rite).map { CellaBlock.Line(it.lat!!.strippingEm, (it.eng ?: "").strippingEm) }))
            "imitation" -> {
                val (id, c) = CellaDay.imitation(date) ?: return emptyList()
                listOf(imitation(id, c, latinOnly), )
            }
            "year" -> GuerangerYear.chapters(date, Library.year).map { c ->
                Draft(c.title, c.volTitle, blocks = listOf(CellaBlock.Text(Library.yearText(c))))
            }
            else -> emptyList()
        }
    }

    private fun imitation(id: String, c: com.lampstandhq.introibo.data.model.Imitation.Chapter, latinOnly: Boolean): Draft {
        val eng = Library.hasVernacular
        return Draft(
            if (latinOnly || !eng) c.lat else c.eng,
            bookAndChapter(id),
            blocks = listOf(CellaBlock.Text(if (eng) c.e else emptyList(), c.l)),
        )
    }

    /** "Book I, chapter 3" for "1-3". */
    fun bookAndChapter(id: String): String = ui("book_chapter", "Book {0}, chapter {1}")
        .replace("{0}", CellaDay.roman(id.substringBefore("-").toInt())).replace("{1}", id.substringAfter("-"))

    /** The name of what a link of spiritualities.json opens. */
    fun linkTitle(link: String): String {
        val rest = link.substringAfter(":")
        return when (link.substringBefore(":")) {
            "prayer" -> if (rest.startsWith("office-")) ContentStore.hour(rest.removePrefix("office-"))?.eng else ContentStore.prayer(rest)?.eng
            "reference" -> ContentStore.referenceEntry(rest)?.title
            "saint" -> ContentStore.saint(rest)?.name
            "devotion" -> ContentStore.devotion(rest)?.title
            "open" -> CellaDay.openTitle(rest)?.first
            "bible" -> rest.split(":").let { Library.title(BibleRef(it[0], it[1].toInt())) }
            "imitation" -> ui("imitation", "The Imitation of Christ")
            else -> null
        } ?: ui("open", "Open")
    }
}
