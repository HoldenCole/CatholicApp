package com.lampstandhq.introibo.data.model

import kotlinx.serialization.Serializable

/**
 * The Schola Latina course (schola.json; schola_es.json / schola_fr.json for
 * the vernaculars, same structure). Format: docs/schola-format.md.
 * Pages and exercises are flat records keyed by `type` / `kind`, so the
 * file decodes without polymorphism. iOS mirror: Introibo/Data/Schola.swift.
 */
@Serializable
data class ScholaCourse(
    val version: Int = 1,
    val chapters: List<ScholaChapter> = emptyList(),
    val lessons: List<ScholaLesson> = emptyList(),
    val words: List<ScholaWord> = emptyList(),
) {
    fun lesson(id: String): ScholaLesson? = lessons.firstOrNull { it.id == id }
    fun word(id: String): ScholaWord? = words.firstOrNull { it.id == id }
    fun lessonsIn(chapter: String): List<ScholaLesson> = lessons.filter { it.chapter == chapter }
}

@Serializable
data class ScholaChapter(
    val id: String,
    val num: Int,
    val latin: String,
    val title: String,
    val blurb: String,
)

@Serializable
data class ScholaWord(
    val id: String,
    val lat: String,
    val phon: String,
    val eng: String,
    val note: String? = null,
)

@Serializable
data class ScholaLesson(
    val id: String,
    val chapter: String,
    val num: Int,
    val title: String,
    val latin: String,
    val summary: String,
    val words: List<String> = emptyList(),
    val pages: List<ScholaPage> = emptyList(),
    val check: List<ScholaPage> = emptyList(),
) {
    /** Right answers needed to pass the check: 80%, rounded up. */
    val passMark: Int get() = (check.size * 4 + 4) / 5
}

/** A page (teach, reading) or an exercise (type "exercise", or a check item). */
@Serializable
data class ScholaPage(
    val type: String = "exercise",
    val title: String? = null,
    val body: String? = null,
    val example: ScholaExample? = null,
    val table: ScholaTable? = null,
    val note: String? = null,
    val lines: List<ScholaLine>? = null,
    // exercise
    val kind: String? = null,
    val prompt: String? = null,
    val explain: String? = null,
    val options: List<String>? = null,
    val answer: Int? = null,
    val pairs: List<List<String>>? = null,
    val tiles: List<String>? = null,
    val extra: List<String>? = null,
    val before: String? = null,
    val after: String? = null,
    val eng: String? = null,
    val side: String? = null,
) {
    val isExercise: Boolean get() = type == "exercise"
}

@Serializable
data class ScholaExample(
    val lat: String,
    val eng: String,
    val gloss: List<ScholaGloss> = emptyList(),
)

@Serializable
data class ScholaGloss(val lat: String, val eng: String, val mark: Boolean = false)

@Serializable
data class ScholaTable(
    val caption: String? = null,
    val head: List<String>? = null,
    val rows: List<List<String>> = emptyList(),
)

@Serializable
data class ScholaLine(val lat: String, val eng: String, val phon: String? = null)
