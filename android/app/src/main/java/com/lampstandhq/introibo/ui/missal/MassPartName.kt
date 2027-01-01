package com.lampstandhq.introibo.ui.missal

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.model.AddedPrayer

/**
 * Vernacular names of the Mass parts (missal.part.<id>); the Latin halves
 * of the section labels are literals at the call sites.
 *
 * iOS mirror: MassPartName in Introibo/Screens/Missal/ProperView.swift
 */
object MassPartName {
    /** The heading of a second prayer: "Commemoratio · Commemoration", or the prayer's own name. */
    fun heading(p: AddedPrayer): String = when {
        !p.common -> "Commemoratio  ·  ${of("commemoration", "Commemoration")}"
        p.link == AddedPrayer.Link.OR -> "vel ${p.name.lat}  ·  ${of("or", "or")} ${p.name.eng}"
        else -> "${p.name.lat}  ·  ${p.name.eng}"
    }

    /** What stands under that heading: whose commemoration it is, and how it is said. */
    fun underHeading(p: AddedPrayer): List<String> = listOfNotNull(
        if (p.common) null else "${p.name.lat} · ${p.name.eng}",
        when (p.link) {
            AddedPrayer.Link.ONE_CONCLUSION -> "sub una conclusióne · ${of("one_conclusion", "under one conclusion")}"
            AddedPrayer.Link.AD_LIBITUM -> "tértia ad líbitum · ${of("ad_libitum", "the third, at the priest’s choice")}"
            else -> null
        },
    )

    fun of(id: String, en: String): String = ContentStore.uiString("missal.part.$id", en)
    val introit: String get() = of("introit", "Introit")
    val collect: String get() = of("collect", "Collect")
    val lesson: String get() = of("lesson", "Lesson")
    val epistle: String get() = of("epistle", "Epistle")
    val gradual: String get() = of("gradual", "Gradual")
    val alleluia: String get() = of("alleluia", "Alleluia")
    val tract: String get() = of("tract", "Tract")
    val sequence: String get() = of("sequence", "Sequence")
    val gospel: String get() = of("gospel", "Gospel")
    val offertory: String get() = of("offertory", "Offertory")
    val secret: String get() = of("secret", "Secret")
    val preface: String get() = of("preface", "Preface")
    val communion: String get() = of("communion", "Communion")
    val postcommunion: String get() = of("postcommunion", "Postcommunion")
    val superPopulum: String get() = of("super_populum", "Prayer over the People")
    val reproaches: String get() = of("reproaches", "The Reproaches")
    val hymn: String get() = of("hymn", "Hymn")
}
