package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.data.model.strippingEm
import com.lampstandhq.introibo.storage.progress.PrayerRule
import com.lampstandhq.introibo.storage.settings.MissalRite
import java.time.LocalDate

/** One row of the day. [id] is what it opens and what its tick is kept under. */
data class CellaItem(
    val id: String,
    val at: String,
    val kind: Kind,
    val title: String,
    val sub: String = "",
) {
    enum class Kind { PRACTICE, DEVOTION, READING }

    /** The prayer rule's slug, when the row is one of its prayers. */
    val prayer: String? get() = id.takeIf { it.startsWith("prayer:") }?.removePrefix("prayer:")
}

/**
 * What the Cella tab shows on a date: the prayers of the rule, the devotions
 * and practices the reader has added, and the readings of the day.
 * iOS mirror: Introibo/Data/Cella/CellaDay.swift.
 */
object CellaDay {
    fun ui(key: String, en: String): String = ContentStore.uiString("cella.$key", en)

    fun items(
        date: LocalDate,
        plan: CellaPlan,
        rule: PrayerRule,
        followedSaint: String?,
        rite: MissalRite = MissalRite.RITE_1962,
        latinOnly: Boolean = false,
    ): List<CellaItem> {
        val out = mutableListOf<CellaItem>()
        if (plan.shows(CellaPlan.DEVOTIONS)) {
            for ((at, slugs) in listOf("morning" to rule.morning, "midday" to rule.midday, "evening" to rule.evening)) {
                for (s in slugs) item("prayer:$s", at, plan, date, latinOnly)?.let { out += it }
            }
            for (i in plan.items) if (!i.id.startsWith("practice:")) item(i.id, i.at, plan, date, latinOnly)?.let { out += it }
        }
        if (plan.shows(CellaPlan.PRACTICES)) {
            for (i in plan.items) if (i.id.startsWith("practice:")) item(i.id, i.at, plan, date, latinOnly)?.let { out += it }
            ContentStore.saint(followedSaint ?: "")?.let { s ->
                out += CellaItem("saint:${s.slug}", "allday", CellaItem.Kind.PRACTICE, ui("saint_rule", "The rule of {0}").replace("{0}", s.name), s.title.strippingEm)
            }
        }
        out += readings(date, plan, rite, latinOnly)
        return out
    }

    /** The row of a prayer, devotion or practice; null when it no longer exists or its novena is finished. */
    fun item(id: String, at: String, plan: CellaPlan, date: LocalDate, latinOnly: Boolean = false): CellaItem? {
        val (type, rest) = id.substringBefore(":") to id.substringAfter(":")
        return when (type) {
            "prayer" -> if (rest.startsWith("office-")) {
                ContentStore.hour(rest.removePrefix("office-"))?.let { h ->
                    CellaItem(id, at, CellaItem.Kind.DEVOTION, if (latinOnly) h.name else h.eng, if (latinOnly) "" else h.name)
                }
            } else ContentStore.prayer(rest)?.let { p ->
                CellaItem(id, at, CellaItem.Kind.DEVOTION, if (latinOnly) p.title.strippingEm else p.eng, if (latinOnly) "" else p.title.strippingEm)
            }
            "devotion" -> ContentStore.devotion(rest)?.let { d ->
                val sub = if (!d.isNovena) d.sub else {
                    val day = plan.novenaDay(d, date) ?: return null
                    ui("day_of", "Day {0} of {1}").replace("{0}", "${day + 1}").replace("{1}", "${d.days.size}")
                }
                CellaItem(id, at, CellaItem.Kind.DEVOTION, d.title, sub)
            }
            "open" -> openTitle(rest)?.let { CellaItem(id, at, CellaItem.Kind.DEVOTION, it.first, it.second) }
            "practice" -> practice(rest)?.let { CellaItem(id, at, CellaItem.Kind.PRACTICE, it.t) }
            else -> null
        }
    }

    /** A row opened from the library or a spirituality's page, not one of the day's: it has no time, and is not ticked. */
    fun fromLibrary(id: String, date: LocalDate, latinOnly: Boolean): CellaItem? =
        ContentStore.devotion(id.removePrefix("devotion:"))?.takeIf { id.startsWith("devotion:") }
            ?.let { CellaItem(id, "", CellaItem.Kind.DEVOTION, it.title, it.sub) }
            ?: item(id, "", CellaPlan(), date, latinOnly)

    fun openTitle(what: String): Pair<String, String>? = when (what) {
        "rosary" -> ui("rosary", "The Holy Rosary") to "Rosárium"
        "stations" -> ui("stations", "The Way of the Cross") to "Via Crucis"
        "confession" -> ui("confession", "Examination of Conscience") to "Exámen Consciéntiæ"
        else -> null
    }

    fun practice(id: String) = ContentStore.spirituality(id.substringBefore("."))?.practices?.firstOrNull { it.id == id.substringAfter(".") }

    private fun readings(date: LocalDate, plan: CellaPlan, rite: MissalRite, latinOnly: Boolean): List<CellaItem> {
        val out = mutableListOf<CellaItem>()
        fun add(id: String, at: String, title: String, sub: String) { out += CellaItem("reading:$id", at, CellaItem.Kind.READING, title, sub) }
        if (plan.shows(CellaPlan.DAILY)) ContentStore.properForDate(date, rite)?.let { p ->
            val refs = listOf(p.epistle.ref, p.gospel.ref).filter { it.isNotBlank() }.map { displayRef(it, latinOnly) }
            add("daily", "morning", ui("daily", "Daily readings"), refs.joinToString(" · "))
        }
        if (plan.shows(CellaPlan.SAINT) && martyrology(date).isNotEmpty()) {
            add("saint", "morning", ui("saint", "Saint of the day"), ui("martyrology", "From the Roman Martyrology"))
        }
        if (plan.shows(CellaPlan.PSALM)) add("psalm", "morning", ui("psalm", "Psalm of the day"), displayRef(DailyPsalm.verse(date).ref, latinOnly))
        if (plan.shows(CellaPlan.YEAR) && Library.hasVernacular) GuerangerYear.chapters(date, Library.year).firstOrNull()?.let {
            add("year", "midday", ui("year", "The Liturgical Year"), it.title)
        }
        if (plan.shows(CellaPlan.IMITATION)) imitation(date)?.let { (id, c) ->
            add("imitation", "evening", ui("imitation", "The Imitation of Christ"),
                "${roman(id.substringBefore("-").toInt())}, ${id.substringAfter("-")} · ${if (latinOnly || !Library.hasVernacular) c.lat else c.eng}")
        }
        if (plan.shows(CellaPlan.HOMILY) && homily(date, rite).isNotEmpty()) {
            add("homily", "evening", ui("homily", "Homily from Matins"), dayName(date, rite, latinOnly))
        }
        return out
    }

    /** The chapter of the Imitation for [date]: the four books in order, begun again when finished. */
    fun imitation(date: LocalDate): Pair<String, com.lampstandhq.introibo.data.model.Imitation.Chapter>? {
        val all = Library.imitation.books.flatMapIndexed { b, book -> book.chapters.mapIndexed { c, ch -> "${b + 1}-${c + 1}" to ch } }
        return if (all.isEmpty()) null else all[(date.dayOfYear - 1) % all.size]
    }

    /** The feast or feria of [date] in the reader's language. */
    fun dayName(date: LocalDate, rite: MissalRite, latinOnly: Boolean): String {
        val name = ContentStore.ordoForDate(date, rite)?.name ?: return ""
        return if (latinOnly) name else ContentStore.ordoNameEnglish(name) ?: name
    }

    /** The Martyrology's entries for the day itself (at Prime it is read a day ahead). */
    fun martyrology(date: LocalDate) =
        ContentStore.martyrology?.days?.get("%02d-%02d".format(date.monthValue, date.dayOfMonth))?.entries ?: emptyList()

    /** The Father's homily on the day's Gospel, from the lessons of Matins. */
    fun homily(date: LocalDate, rite: MissalRite): List<Hour.Part> {
        val parts = try { ContentStore.hourForDate("matutinum", date, rite)?.parts } catch (_: Throwable) { null } ?: return emptyList()
        val lessons = parts.filter { it.variationKey?.startsWith("lectio") == true && !it.lat.isNullOrBlank() }
        val at = lessons.indexOfFirst { it.lat!!.contains("Homilía") || it.lat.contains("Homília") }
        return if (at < 0) emptyList() else lessons.drop(at)
    }

    /** "Luke 21:25-33" for the Missal's "Luc 21:25-33"; the Latin abbreviation in Latin only. */
    fun displayRef(ref: String, latinOnly: Boolean): String {
        if (latinOnly) return ref
        val b = Library.parse(ref)?.let { Library.info(it.book) } ?: return ref
        val m = Regex("""\d+[:,].*$""").find(ref.dropWhile { it.isDigit() || it == ' ' || it == '.' }) ?: return ref
        return Library.name(b) + " " + m.value
    }

    fun roman(n: Int): String = listOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").getOrElse(n) { "$n" }
}
