package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.storage.settings.MissalRite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The Mass and the Office keep the same day, in each of the three calendars.
 * The Mass takes its day from ordo*.json, the Office from office_ordo_*.json;
 * both come from Divinum Officium (scripts/build_ordo_older.py and
 * scripts/office_qa).
 */
class SameDayTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }.first { it.isDirectory }
    }

    private fun table(file: String) = Json.parseToJsonElement(File(assets, file).readText()).jsonObject
    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private val calendars = listOf(
        "ordo.json" to "office_ordo_1962.json",
        "ordo_1955.json" to "office_ordo_1955.json",
        "ordo_pre1955.json" to "office_ordo_pre1955.json",
    )

    /** Before 1955 a vigil in Advent has its Mass, but the Office is of the feria. */
    private val vigilsInAdvent = setOf("2027-11-29", "2027-12-20", "2029-12-20")

    /** Rogation Tuesday: the Mass of the Rogations, the Office of the weekday. */
    private val rogations = setOf("2028-05-23")

    /**
     * The Mass of the Sunday within the octave of the Epiphany, given way to the
     * Holy Family: on the Monday, whose Office is of the octave (the Missal).
     */
    private val epiphanySunday = setOf("2026-01-12", "2027-01-11", "2028-01-10")

    /** The same day under the names the Mass and the Office files give it. */
    private fun day(key: String): String {
        val k = key.substringAfter(':').lowercase()
        return when {
            k.startsWith("c10") || k.startsWith("bvm-sab") -> "Saturday of Our Lady"
            k == "nat2-0" || k == "01-00" -> "Holy Name"
            k == "01-08g" || k == "epi1-0a" -> "epi1-0"
            k == "11-03sec" -> "11-02"
            k.startsWith("12-09") -> "12-09"
            k.startsWith("10-du") -> "10-du"
            // January: counted from Christmas in the one, by the date in the other.
            k.startsWith("nat") -> "nat"
            // The September Ember days.
            k.startsWith("093-") -> "ember-" + k.last()
            k.endsWith("feria") -> k.removeSuffix("feria")
            else -> Regex("""^(.*\d)[a-z]{1,2}$""").find(k)?.groupValues?.get(1) ?: k
        }
    }

    @Test
    fun theMassAndTheOfficeKeepTheSameDay() {
        for ((massFile, officeFile) in calendars) {
            val mass = table(massFile)
            val office = table(officeFile)
            var compared = 0
            val wrong = mass.mapNotNull { (date, e) ->
                val o = office[date]?.jsonObject?.getValue("l")?.jsonObject?.text("w") ?: return@mapNotNull null
                compared++
                val m = e.jsonObject.text("winnerKey")
                val want = day(m)
                val got = if (want.startsWith("ember-") && Regex("""tempora:pent1[3-9]-\d""").matches(o)) "ember-" + o.last() else day(o)
                if (want == got) null else "$date Mass $m, Office $o"
            }
            val known = when (massFile) {
                "ordo_pre1955.json" -> vigilsInAdvent + rogations + epiphanySunday
                "ordo_1955.json" -> rogations
                else -> emptySet()
            }
            assertEquals(massFile, known, wrong.map { it.substringBefore(' ') }.toSet().also {
                if (it != known) println(wrong.joinToString("\n"))
            })
            assertTrue("$massFile: only $compared days", compared > 2500)
        }
    }

    private fun collect(date: String, rite: MissalRite): String {
        ContentStore.initFromDirectory(assets)
        return ContentStore.properForDate(LocalDate.parse(date), rite)!!.collect.lat
    }

    private fun says(words: String, date: String, rite: MissalRite) =
        collect(date, rite).let { assertTrue("$date $rite: $it", it.contains(words)) }

    /** Days the old tables gave to another Mass. */
    @Test
    fun daysThatHadAnotherMass() {
        // 1955: a feast of the 2nd class takes an ordinary Sunday; the vigil comes before a simple.
        says("Philíppi et Jacóbi", "2025-05-11", MissalRite.RITE_1955)
        says("a quo bona cuncta procédunt", "2030-05-29", MissalRite.RITE_1955)
        // A dedication is a feast of Our Lord and takes an ordinary Sunday.
        says("sancti templi tui consecratiónis", "2029-11-18", MissalRite.RITE_1955)
        says("sancti templi tui consecratiónis", "2029-11-18", MissalRite.PRE_1955)
        // 1962, after 2030: St Joseph the Worker moved; no vigil of St John when
        // the feast is moved; Christmas on a Sunday has no Sunday in its octave.
        says("Rerum cónditor Deus", "2038-05-03", MissalRite.RITE_1962)
        says("in te sperántium fortitúdo", "2038-06-23", MissalRite.RITE_1962)
        says("nova per carnem Natívitas", "2033-12-30", MissalRite.RITE_1962)
    }

    /** St Joseph moved past Easter takes the Alleluia, not the Gradual and Tract. */
    @Test
    fun saintJosephAfterEaster() {
        ContentStore.initFromDirectory(assets)
        val m = ContentStore.properForDate(LocalDate.of(2035, 4, 3), MissalRite.RITE_1962)!!
        assertTrue(m.gradual!!.lat, m.gradual!!.lat.startsWith("Allelúja, allelúja."))
        assertEquals(null, m.tract)
    }

    private fun steps(date: String, rite: MissalRite): List<String> {
        ContentStore.initFromDirectory(assets)
        val day = LocalDate.parse(date)
        return MassPlan.steps(ContentStore.properForDate(day, rite)!!, LiturgicalContext.forDate(day), rite, showLeonine = false)
            .filterIsInstance<MassStep.Ordinary>().map { it.section.slug }
    }

    private fun preface(date: String, rite: MissalRite) = steps(date, rite).single { it.startsWith("preface") }

    /** Rubricae generales 1960, nn. 482-498: no preface of Advent, and Corpus Christi has the common one. */
    @Test
    fun prefacesOf1962() {
        val rite = MissalRite.RITE_1962
        assertEquals("preface-trinity", preface("2026-11-29", rite)) // First Sunday of Advent
        assertEquals("preface", preface("2026-12-01", rite)) // Tuesday in Advent
        assertEquals("preface", preface("2026-06-04", rite)) // Corpus Christi
        assertEquals("preface-nativity", preface("2026-12-27", rite))
        assertEquals("preface-trinity", preface("2026-07-05", rite))
    }

    /** Cum nostra hac aetate (1955), nn. 14-15: the Mass of the feast is repeated in January without the Creed. */
    @Test
    fun januaryWeekdaysHaveNoCreed() {
        for (rite in listOf(MissalRite.RITE_1962, MissalRite.RITE_1955)) {
            assertEquals("$rite", false, "credo" in steps("2026-01-08", rite))
            assertEquals("$rite", true, "credo" in steps("2026-01-06", rite))
        }
        assertEquals(true, "credo" in steps("2026-01-08", MissalRite.PRE_1955)) // in the octave
    }
}
