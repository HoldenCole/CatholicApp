package com.lampstandhq.introibo.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * mass_commemorations.json: the prayers said after the Mass's own Collect,
 * Secret and Postcommunion, by book and date (scripts/mass_qa/build_commemorations.py).
 * iOS mirror: MassCommemorations (Introibo/Data/MassCommemorations.swift).
 */
@Serializable
data class MassCommemorations(
    /** The endings of the prayers ("per" → Per Dóminum nostrum …). */
    val conclusions: Map<String, ProperText> = emptyMap(),
    val prayers: Map<String, SecondPrayers> = emptyMap(),
    /** Book → date → the ids of the day, in order, parted by spaces. Signs before
     *  an id: "&" under one conclusion with the prayer before it, "|" or this one
     *  instead, "?" at the priest's choice. */
    val days: Map<String, Map<String, String>> = emptyMap(),
    /** Before 1955: date → the id of the commemoration whose Gospel is the last
     *  one in place of St John's Prologue, and the Mass that has that Gospel. */
    @SerialName("last_gospels") val lastGospels: Map<String, String> = emptyMap(),
)

/** One commemoration (or other added prayer) with its Collect, Secret and Postcommunion. */
@Serializable
data class SecondPrayers(
    val name: ProperText,
    /** Not a commemoration, but a prayer of the season or for a need. */
    val common: Boolean = false,
    val oratio: SecondPrayer,
    val secreta: SecondPrayer,
    val postcommunio: SecondPrayer,
)

/** A prayer without its ending; [end] names the ending it takes when it is the last. */
@Serializable
data class SecondPrayer(val lat: String, val eng: String, val end: String)

/** mass_commemorations_es.json, _fr.json. */
@Serializable
data class MassCommemorationsES(
    val conclusions: Map<String, String> = emptyMap(),
    val prayers: Map<String, Map<String, String>> = emptyMap(),
)

/** A second prayer as it stands in the Mass of the day, its ending already settled. */
data class AddedPrayer(
    val name: ProperText,
    val text: ProperText,
    val common: Boolean,
    val link: Link,
) {
    enum class Link {
        NONE,
        /** Said under one conclusion with the prayer before it. */
        ONE_CONCLUSION,
        /** Or this one instead of the prayer before it. */
        OR,
        /** The third prayer, which the priest chooses. */
        AD_LIBITUM,
    }
}
