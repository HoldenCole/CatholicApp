package com.lampstandhq.introibo.data.model

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.links.RelatedLink
import kotlinx.serialization.Serializable

/**
 * Matches propers.json — Mass propers for a given day/feast.
 */
@Serializable
data class MassProper(
    val slug: String,
    val title: String,
    val english: String,
    val rank: Int,
    val color: String,
    val season: String? = null,
    val introit: ProperText,
    val collect: ProperText,
    val epistle: ProperReading,
    val gradual: ProperText? = null,
    val alleluia: ProperText? = null,
    val tract: ProperText? = null,
    val sequence: ProperText? = null,
    val gospel: ProperReading,
    val offertory: ProperText,
    val secret: ProperText,
    val communion: ProperText,
    val postcommunion: ProperText,
    /** The Oratio super populum (Lenten ferias). */
    val superPopulum: ProperText? = null,
    /** The lessons before the Epistle (Ember days …). */
    val lessons: List<MassLesson>? = null,
    val preface: String? = null,
    // Optional rubric hints from DO data (rule.gloria, rule.credo)
    val glorOverride: Boolean? = null,
    val credoOverride: Boolean? = null,
    val related: List<RelatedLink>? = null,
) {
    /** English feast/feria name, resolved lazily from the translation map. */
    val englishTitle: String
        get() = ContentStore.ordoNameEnglish(title) ?: english
}

/** A lesson before the Epistle, with its chant and the collect after it. */
@Serializable
data class MassLesson(
    val lesson: ProperReading,
    val chant: ProperText? = null,
    val hymn: Boolean = false,
    val collect: ProperText? = null,
)

@Serializable
data class ProperText(
    val lat: String,
    val eng: String,
    val ref: String? = null,
)

@Serializable
data class ProperReading(
    val ref: String,
    val lat: String,
    val eng: String,
)
