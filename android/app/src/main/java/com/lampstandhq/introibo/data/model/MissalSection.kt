package com.lampstandhq.introibo.data.model

import kotlinx.serialization.Serializable

/**
 * Matches missal.json.
 * 13 sections of the Ordinary of the Mass, in order.
 */
@Serializable
data class MissalSection(
    val slug: String,
    val label: String? = null,
    val title: String,
    val english: String? = null,
    val body: List<Line>,
    /** A ceremony's name in the list of the day's parts, where it opens one. */
    val contents: String? = null,
) {
    @Serializable
    data class Line(
        val lat: String,
        val eng: String,
        val rubric: String? = null,
    )

    /**
     * The Prayers at the Foot of the Altar as said in Passiontide and at
     * Requiems: Psalm 42 (Júdica me … Sicut erat) and the antiphon repeated
     * after it are left out; the sign of the cross, the antiphon Introíbo said
     * once and the Adjutórium remain. Any other section is unchanged.
     * iOS mirror: MissalSection.withoutPsalm42().
     */
    fun withoutPsalm42(): MissalSection {
        if (slug != "preces") return this
        val start = body.indexOfFirst { it.lat.contains("Júdica me, Deus") }
        val end = body.indexOfFirst { it.lat.contains("Adjutórium nostrum") }
        if (start < 0 || end <= start) return this
        val kept = body.take(start) + body.drop(end)
        return copy(body = kept.map { if (it.rubric?.contains("42") == true) it.copy(rubric = null) else it })
    }
}
