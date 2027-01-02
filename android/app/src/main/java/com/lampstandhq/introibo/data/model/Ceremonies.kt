package com.lampstandhq.introibo.data.model

import kotlinx.serialization.Serializable

/**
 * Matches ceremonies.json: what is done besides the Mass on 2 February, Ash
 * Wednesday, the days of Holy Week, and the Vigil of Pentecost before 1955.
 * [plan] gives, for each rite and day (2 February by its date, the others by the
 * season), the sections said in each place ([Slot]).
 */
@Serializable
data class Ceremonies(
    val plan: Map<String, Map<String, Map<String, List<String>>>> = emptyMap(),
    val sections: List<MissalSection> = emptyList(),
) {
    /** Where in the Mass of the day a ceremony stands. */
    enum class Slot(val key: String) {
        /** Before the Mass begins. */
        BEFORE("before"),
        /** After the Gospel. */
        GOSPEL("gospel"),
        /** After the ablutions, before the Postcommunion. */
        POSTCOMMUNION("postcommunion"),
        /** After the Mass. */
        AFTER("after"),
    }
}
