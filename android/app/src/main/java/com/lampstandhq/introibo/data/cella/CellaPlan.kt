package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.model.Devotion
import com.lampstandhq.introibo.data.model.Spirituality
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * What the reader has chosen for the Cella tab, kept as one JSON record (key
 * "cella.plan"). Prayers with a time of day are not here: they stay in the
 * prayer rule, so the Oratio tab and Cella show the same ones. Pure values:
 * every change returns a new record.
 * iOS mirror: Introibo/Data/Cella/CellaPlan.swift.
 */
@Serializable
data class CellaPlan(
    val spirituality: String? = null,
    /** The switches turned off in Customize. */
    val off: List<String> = listOf(PSALM, HOMILY, NOTES),
    /** "time" or "kind". */
    val arrange: String = "time",
    val items: List<Item> = emptyList(),
    /** For each novena begun, the days on which it was prayed (yyyy-MM-dd, in order). */
    val novenas: Map<String, List<String>> = emptyMap(),
) {
    @Serializable
    data class Item(val id: String, val at: String)

    fun shows(switch: String): Boolean = switch !in off
    fun switched(switch: String, on: Boolean): CellaPlan =
        copy(off = if (on) off - switch else if (switch in off) off else off + switch)

    fun has(id: String): Boolean = items.any { it.id == id }

    /** [id] at [at]; adding a novena again begins it anew. */
    fun added(id: String, at: String): CellaPlan {
        val kept = items.map { if (it.id == id) it.copy(at = at) else it }
        return if (has(id)) copy(items = kept)
        else copy(items = items + Item(id, at), novenas = novenas - id.removePrefix("devotion:"))
    }

    fun removed(id: String): CellaPlan =
        copy(items = items.filter { it.id != id }, novenas = novenas - id.removePrefix("devotion:"))

    /** [s] is followed: its practices replace those of the order followed before. */
    fun following(s: Spirituality?): CellaPlan = copy(
        spirituality = s?.id,
        items = items.filterNot { it.id.startsWith("practice:") } +
            (s?.practices ?: emptyList()).map { Item("practice:${s!!.id}.${it.id}", it.at) },
    )

    /**
     * The day of the novena on [date] (from 0), or null when it was finished
     * before. A day left out is not lost: the next one follows the last prayed.
     */
    fun novenaDay(d: Devotion, date: LocalDate): Int? {
        val n = (novenas[d.slug] ?: emptyList()).count { it < date.toString() }
        return n.takeIf { it < d.days.size }
    }

    fun novenaPrayed(slug: String, date: LocalDate): Boolean = date.toString() in (novenas[slug] ?: emptyList())

    fun prayedNovena(slug: String, date: LocalDate, done: Boolean): CellaPlan {
        val days = (novenas[slug] ?: emptyList()) - date.toString()
        return copy(novenas = novenas + (slug to if (done) (days + date.toString()).sorted() else days))
    }

    companion object {
        const val PRACTICES = "practices"
        const val DEVOTIONS = "devotions"
        const val IMITATION = "imitation"
        const val DAILY = "daily"
        const val YEAR = "year"
        const val SAINT = "saint"
        const val PSALM = "psalm"
        const val HOMILY = "homily"
        const val NOTES = "notes"

        val TIMES = listOf("morning", "midday", "evening", "allday")
    }
}
