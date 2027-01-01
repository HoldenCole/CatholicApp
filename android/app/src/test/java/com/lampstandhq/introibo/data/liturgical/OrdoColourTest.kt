package com.lampstandhq.introibo.data.liturgical

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.storage.settings.MissalRite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The colour of the day in the three calendars. 1962: Rubricæ generales
 * (1960) nn. 117-132; before: Rubricæ generales Missalis XVIII. The colours
 * are written by scripts/ordo_colours.py; this pins them from the outside.
 */
class OrdoColourTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }.first { it.isDirectory }
    }

    private class Day(val date: LocalDate, o: JsonObject) {
        val sanctoral = o["winner"]!!.jsonPrimitive.content == "sanctoral"
        val key = o["winnerKey"]!!.jsonPrimitive.content
        val name = o["name"]!!.jsonPrimitive.content
        val colour = o["color"]!!.jsonPrimitive.content
    }

    private fun days(file: String) = Json.parseToJsonElement(File(assets, file).readText()).jsonObject
        .map { (d, o) -> Day(LocalDate.parse(d), o.jsonObject) }

    private val rites = mapOf("1962" to days("ordo.json"), "1955" to days("ordo_1955.json"), "pre1955" to days("ordo_pre1955.json"))

    /** Every day [pick] chooses has the colour; at least one is found in each rite asked. */
    private fun colour(expected: String, vararg rite: String, pick: (Day) -> Boolean) = rite.forEach { r ->
        val found = rites.getValue(r).filter(pick)
        assert(found.isNotEmpty()) { "$r: no such day" }
        assertEquals(r, emptyList<String>(), found.filter { it.colour != expected }.map { "${it.date} ${it.name}: ${it.colour}" })
    }

    private val all = arrayOf("1962", "1955", "pre1955")
    private fun feast(vararg keys: String): (Day) -> Boolean = { it.sanctoral && it.key in keys }

    @Test
    fun greenAfterEpiphanyAndPentecost() {
        val white = setOf("pent01-0", "pent01-4", "pent02-5")
        colour("green", "1962", "1955") { !it.sanctoral && it.key.startsWith("pent") && it.key !in white }
        colour("white", *all) { !it.sanctoral && it.key in white }
        colour("green", *all) {
            !it.sanctoral && it.key.startsWith("epi") && it.key != "epi1-0" && !(it.date.monthValue == 1 && it.date.dayOfMonth <= 13)
        }
        // Before 1955, outside the octaves.
        colour("green", "pre1955") { !it.sanctoral && it.key.startsWith("pent") && it.date.monthValue in 9..10 }
    }

    @Test
    fun octavesKeepTheirColourBefore1955() {
        colour("white", "pre1955") { !it.sanctoral && it.key.startsWith("pent") && Regex("Octav\\w+ .*(Corporis|Cordis)").containsMatchIn(it.name) }
        colour("white", "pre1955") { !it.sanctoral && it.date.dayOfWeek == DayOfWeek.SUNDAY && it.date.monthValue == 8 && it.date.dayOfMonth in 15..22 }
        colour("red", "pre1955") { !it.sanctoral && it.date.dayOfWeek == DayOfWeek.SUNDAY && it.date.monthValue == 7 && it.date.dayOfMonth in 2..6 }
    }

    @Test
    fun whiteTimes() {
        colour("white", *all) { it.date.monthValue == 1 && it.date.dayOfMonth in 6..13 }
        colour("white", *all) { it.key == "quad6-4" }
        colour("white", "1962", "1955", "pre1955") { it.key == "pasc5-3" }
    }

    @Test
    fun penitentialDays() {
        colour("rose", *all) { it.key == "adv3-0" || it.key == "quad4-0" }
        colour("black", *all) { it.key == "quad6-5" || it.key == "11-02" }
        // Before 1955 a saint's double has each September Ember day of these years.
        colour("violet", "1962", "1955") { !it.sanctoral && it.key.startsWith("093-") }
        colour("violet", *all) { it.sanctoral && it.name.startsWith("In Vigilia") && "Epiphani" !in it.name }
        colour("violet", *all) { !it.sanctoral && it.key.startsWith("adv") && it.key != "adv3-0" }
    }

    @Test
    fun redFeasts() {
        colour("red", *all) { it.sanctoral && "artyr" in it.name }
        colour("red", *all) { it.key == "pasc6-6" || it.key.startsWith("pasc7-") }
        colour("red", *all, pick = feast("07-01", "08-29", "09-14", "06-29", "06-30", "12-26"))
        colour("red", "1955", "pre1955", pick = feast("01-02", "01-04", "02-15", "05-03", "08-03"))
        // The Holy Innocents: red in 1962; before, violet but on a Sunday.
        colour("red", "1962", pick = feast("12-28"))
        colour("red", "1955", "pre1955") { it.sanctoral && it.key == "12-28" && it.date.dayOfWeek == DayOfWeek.SUNDAY }
        colour("violet", "1955", "pre1955") { it.sanctoral && it.key == "12-28" && it.date.dayOfWeek != DayOfWeek.SUNDAY }
    }

    @Test
    fun whiteFeasts() {
        colour("white", *all, pick = feast("01-25", "02-22", "12-27", "07-12", "11-26", "11-18", "06-24", "11-01"))
        colour("white", "1955", "pre1955", pick = feast("01-03", "01-18", "08-01", "03-07", "03-12", "03-21"))
    }

    @Test
    fun theEighthOfJanuaryIsNoOctave() {
        ContentStore.initFromDirectory(assets)
        val january = CalendarMonth.build(2027, 1, MissalRite.RITE_1962).days.associateBy { it.date.dayOfMonth }
        assertEquals("Die Octava Januarii", january.getValue(8).ordo?.name)
        assertEquals(listOf(1), january.values.filter { it.isOctaveDay }.map { it.date.dayOfMonth })
    }
}
