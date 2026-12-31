package com.lampstandhq.introibo.data.model

import kotlinx.serialization.Serializable

/**
 * The content files of the Cella tab and its library (devotions.json,
 * spiritualities.json, bible_*.json, imitation.json, gueranger_*.json).
 * iOS mirror: Introibo/Data/Cella/CellaModels.swift.
 */

/** A devotion prayed in steps: a novena (nine days) or a chaplet (one). */
@Serializable
data class Devotion(
    val slug: String,
    val title: String,
    val sub: String = "",
    /** "novena" or "steps". */
    val kind: String,
    val at: String = "morning",
    val note: String = "",
    val source: String = "",
    val days: List<Day>,
) {
    @Serializable
    data class Day(val title: String = "", val steps: List<Step>)

    @Serializable
    data class Step(
        val h: String = "",
        /** "I", "II" for the points of a meditation; "Six small beads" on a chaplet. */
        val n: String? = null,
        /** Said this many times, on as many beads. */
        val times: Int? = null,
        val lines: List<Line>,
    )

    @Serializable
    data class Line(val eng: String, val lat: String = "")

    val isNovena: Boolean get() = kind == "novena"
}

/** A school of spirituality, with what it recommends. */
@Serializable
data class Spirituality(
    val id: String,
    val name: String,
    val sub: String = "",
    val lat: String = "",
    val eng: String = "",
    val ref: String = "",
    val about: String = "",
    val devotions: List<Item> = emptyList(),
    val practices: List<Practice> = emptyList(),
    val saints: List<String> = emptyList(),
    val reading: List<Reading> = emptyList(),
    val feasts: List<Feast> = emptyList(),
) {
    @Serializable
    data class Item(val id: String, val at: String)

    @Serializable
    data class Practice(val id: String, val t: String, val d: String, val at: String, val link: String? = null)

    @Serializable
    data class Reading(val t: String, val d: String = "", val link: String)

    /** A feast of the order, on [md] ("MM-dd"). */
    @Serializable
    data class Feast(val md: String, val name: String)
}

@Serializable
data class BibleBookInfo(
    val id: String,
    val nt: Boolean,
    val chapters: Int,
    val lat: String,
    val eng: String,
    val es: String,
    val fr: String,
)

/** One book: chapters of verses, the same count in both languages. */
@Serializable
data class BibleBook(val lat: List<List<String>>, val eng: List<List<String>>)

@Serializable
data class Imitation(val books: List<Book> = emptyList()) {
    @Serializable
    data class Book(val lat: String, val eng: String, val chapters: List<Chapter>)

    @Serializable
    data class Chapter(val eng: String, val lat: String, val e: List<String>, val l: List<String>)
}

/** A chapter of Dom Guéranger's Liturgical Year. [key] says when it is read (GuerangerYear). */
@Serializable
data class YearChapter(
    val id: Int,
    val key: String,
    val title: String,
    val vol: Int,
    val volTitle: String,
)
