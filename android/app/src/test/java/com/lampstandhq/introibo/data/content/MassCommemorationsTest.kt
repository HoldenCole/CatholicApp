package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.model.AddedPrayer.Link
import com.lampstandhq.introibo.data.model.MassCommemorations
import com.lampstandhq.introibo.data.model.MassCommemorationsES
import com.lampstandhq.introibo.storage.settings.MissalRite
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The commemorations and other second prayers at Mass, in each calendar
 * (mass_commemorations.json, scripts/mass_qa/build_commemorations.py).
 */
class MassCommemorationsTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }.first { it.isDirectory }
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val table by lazy { json.decodeFromString<MassCommemorations>(File(assets, "mass_commemorations.json").readText()) }

    private fun ids(rite: MissalRite, date: String) = table.days.getValue(rite.rawValue)[date]?.split(" ").orEmpty()
    private fun names(rite: MissalRite, date: String) = ids(rite, date).map { id ->
        id.takeWhile { it in "&|?" } + table.prayers.getValue(id.trimStart('&', '|', '?')).name.lat
    }

    private fun steps(date: LocalDate, rite: MissalRite): List<MassStep> {
        val ctx = LiturgicalContext.forDate(date, rite = rite)
        return MassPlan.steps(ContentStore.properForDate(date, rite)!!, ctx, rite, showLeonine = false)
    }

    @Test
    fun everyPrayerIsThereInEachLanguage() {
        val parts = listOf("name", "oratio", "secreta", "postcommunio")
        for (code in listOf("es", "fr")) {
            val t = json.decodeFromString<MassCommemorationsES>(File(assets, "mass_commemorations_$code.json").readText())
            assertEquals(table.conclusions.keys, t.conclusions.keys)
            assertEquals(table.prayers.keys, t.prayers.keys)
            for ((id, p) in t.prayers) for (part in parts) assertTrue("$code $id $part", !p[part].isNullOrBlank())
        }
        for ((id, p) in table.prayers) for (t in listOf(p.oratio, p.secreta, p.postcommunio)) {
            assertTrue(id, t.lat.isNotBlank() && t.eng.isNotBlank() && t.end in table.conclusions)
            // The ending is kept apart from the prayer.
            assertTrue("$id: ${t.lat}", !t.lat.contains("sǽcula sæculórum"))
        }
        for ((rite, days) in table.days) for ((date, v) in days) {
            val list = v.split(" ").map { it.trimStart('&', '|', '?') }
            assertEquals("$rite $date", list.distinct(), list)
            assertTrue("$rite $date", list.all { it in table.prayers })
        }
    }

    /** How many the books allow (1960, nn. 111, 433-437; 1955, Title V). */
    @Test
    fun theNumberFollowsTheClassOfTheDay() {
        ContentStore.initFromDirectory(assets)
        for (date in table.days.getValue("1962").keys) {
            val rank = ContentStore.ordoForDate(LocalDate.parse(date), MissalRite.RITE_1962)!!.rank
            // The prayer under one conclusion counts as one with the day's own (n. 446).
            val n = ids(MissalRite.RITE_1962, date).count { !it.startsWith("&") }
            val sunday = LocalDate.parse(date).dayOfWeek == DayOfWeek.SUNDAY
            assertTrue("$date class $rank has $n", n <= if (rank >= 5.0 || sunday) 1 else 2)
        }
        for (date in table.days.getValue("1955").keys) {
            val n = names(MissalRite.RITE_1955, date).count { it != "Pro Fidei Propagatione" }
            assertTrue("$date has $n", n <= 2)
        }
    }

    @Test
    fun knownDays() {
        val r62 = MissalRite.RITE_1962
        val r55 = MissalRite.RITE_1955
        val old = MissalRite.PRE_1955
        // St Peter and St Paul go together, in 1960 under one conclusion (n. 110).
        assertEquals(listOf("&S. Petri Apostoli"), names(r62, "2024-01-25"))
        assertEquals(listOf("&S. Pauli Apostoli", "Feria Quinta infra Hebdomadam I in Quadragesima"), names(r62, "2024-02-22"))
        assertEquals(listOf("S. Pauli Apostoli", "Feria Quinta infra Hebdomadam I in Quadragesima"), names(r55, "2024-02-22"))
        assertEquals(listOf("S. Pauli Apostoli", "Feria Quinta infra Hebdomadam I in Quadragesima"), names(old, "2024-02-22"))
        // The Greater Litanies, also in the octave of Easter; the Mission Sunday.
        assertEquals(listOf("In Litaniis Majoribus"), names(r62, "2024-04-25"))
        assertEquals(listOf("In Litaniis Majoribus"), names(r62, "2030-04-25"))
        assertEquals(listOf("&Pro Fidei Propagatione"), names(r62, "2024-10-20"))
        assertEquals(listOf("S. Joannis Cantii Confessoris", "Pro Fidei Propagatione"), names(r55, "2024-10-20"))
        // The prayers of the season before 1955, and the days that have none.
        assertEquals(listOf("Ad poscenda suffragia Sanctorum", "?Contra persecutores Ecclesiæ"), names(old, "2024-06-17"))
        assertEquals(listOf("De S. Maria", "Pro Papa", "|Contra persecutores Ecclesiæ"), names(old, "2024-04-10"))
        assertEquals(listOf("Dominica I post Pentecosten"), names(old, "2024-05-26"))
        for (r in listOf(r62, r55, old)) for (d in listOf("2024-03-24", "2024-03-28", "2024-03-31", "2024-11-02", "2024-12-25")) {
            assertEquals("$r $d", emptyList<String>(), names(r, d))
        }
    }

    /** The day's own prayer and the last of the others have an ending, those between have none. */
    @Test
    fun theEndings() {
        ContentStore.initFromDirectory(assets)
        val ending = Regex("""sǽcula sæculórum""")
        for (rite in listOf(MissalRite.RITE_1962, MissalRite.RITE_1955, MissalRite.PRE_1955)) {
            var d = LocalDate.of(2026, 1, 1)
            while (d.year < 2028) {
                val all = steps(d, rite)
                for (part in listOf(MassPart.COLLECT, MassPart.SECRET, MassPart.POSTCOMMUNION)) {
                    val added = all.filterIsInstance<MassStep.Added>().filter { it.part == part }.map { it.prayer }
                    assertEquals("$rite $d $part", ids(rite, d.toString()).size, added.size)
                    if (added.isEmpty()) continue
                    val own = all[all.indexOfFirst { it is MassStep.Added && it.part == part } - 1] as MassStep.Proper
                    assertEquals(part, own.part)
                    assertEquals("$rite $d $part", if (added[0].link == Link.ONE_CONCLUSION) 0 else 1, ending.findAll(own.text.lat).count())
                    added.forEachIndexed { i, a ->
                        val want = i == added.lastIndex || a.link == Link.ONE_CONCLUSION || added[i + 1].link == Link.OR
                        assertEquals("$rite $d $part ${a.name.lat}", if (want) 1 else 0, ending.findAll(a.text.lat).count())
                        for (t in listOf(a.text.lat, a.text.eng, own.text.lat, own.text.eng)) assertTrue("$rite $d $part: $t", t.trimEnd().last() in ".!")
                    }
                }
                d = d.plusDays(1)
            }
        }
    }

    /** On Ember days they follow the last collect, just before the Epistle (n. 442). */
    @Test
    fun emberSaturday() {
        ContentStore.initFromDirectory(assets)
        val all = steps(LocalDate.of(2024, 2, 24), MissalRite.PRE_1955)
        val i = all.indexOfFirst { it is MassStep.Added }
        assertEquals(6, all.take(i).count { it is MassStep.Proper && it.part == MassPart.COLLECT })
        assertEquals(MassPart.EPISTLE, (all[i + 2] as MassStep.Reading).part)
    }

    private fun lastGospel(date: String, rite: MissalRite = MissalRite.PRE_1955) =
        steps(LocalDate.parse(date), rite).filterIsInstance<MassStep.Ordinary>().last { it.section.slug.startsWith("ultimum") }.section

    /** Before 1955 the last Gospel is a commemorated office's where the Missal says so (Additiones IX). */
    @Test
    fun lastGospelsOfTheOlderBooks() {
        ContentStore.initFromDirectory(assets)
        val known = mapOf(
            "2024-05-26" to "(Luc 6:36-42)",   // Trinity Sunday: the first Sunday after Pentecost
            "2027-02-24" to "(Matt 20:17-28)", // St Matthias in Lent: the weekday
            "2024-09-20" to "(Luc 7:36-50)",   // an Ember day and a vigil: the first commemorated
            "2024-12-20" to "(Joann 15:12-16)", // a vigil on an Ember day
            "2025-12-06" to "(Matt 1:1-16)",   // the vigil of 8 December, anticipated on Saturday
            "2024-05-08" to "(Joann 17:1-11)", // the vigil of the Ascension
            "2024-05-06" to "(Luc 11:5-13)",   // Rogation Monday
            "2024-02-11" to "(Luc 1:26-31)",   // Our Lady of Lourdes
            "2029-07-29" to "(Luc 10:38-42)",  // St Martha
            "2024-07-03" to "(Matt 19:27-29)", // the first commemoration of the octave of SS. Peter and Paul
        )
        for ((date, ref) in known) {
            val s = lastGospel(date)
            assertEquals(date, "ultimum-commemoratio", s.slug)
            assertTrue("$date: ${s.body[0].rubric}", s.body[0].rubric!!.endsWith("$ref."))
        }
        val prologue = listOf(
            "2024-05-07", // Rogation Tuesday
            "2024-04-25", // the Greater Litanies
            "2026-01-31", // St John Bosco: a Gospel chosen as fitting
            "2024-07-05", "2024-07-01", // repeated from a feast in its octave
            "2024-01-07", // the Holy Family: the Sunday has the same Gospel
            "2028-12-24", // the vigil of Christmas on a Sunday
            "2024-12-09", // a weekday of Advent
        )
        for (date in prologue) assertEquals(date, "ultimum", lastGospel(date).slug)
        assertEquals("ultimum-palm-sunday", lastGospel("2027-03-21").slug)
        assertEquals("ultimum-epiphany", lastGospel("2027-12-25").slug)
    }

    @Test
    fun everyOtherLastGospel() {
        ContentStore.initFromDirectory(assets)
        assertTrue(table.lastGospels.size > 250)
        for (date in table.lastGospels.keys) {
            val s = lastGospel(date)
            assertEquals(date, "ultimum-commemoratio", s.slug)
            val (head, text, thanks) = s.body
            assertTrue("$date: ${head.lat}", Regex("""℣\. Dóminus vobíscum\. ℟\. Et cum spíritu tuo\. (Sequéntia|Inítium) ✠ sancti Evangélii secúndum \S+\. ℟\. Glória tibi, Dómine\.""").matches(head.lat))
            assertTrue("$date: ${head.eng}", Regex("""according to (Matthew|Mark|Luke|John)\.""").containsMatchIn(head.eng))
            assertTrue(date, text.lat.length > 150 && text.eng.length > 150 && "\n" !in text.lat)
            assertEquals(date, "℟. Deo grátias.", thanks.lat)
            // Never the Gospel the Mass itself has read, even in its first words.
            val mass = steps(LocalDate.parse(date), MissalRite.PRE_1955).filterIsInstance<MassStep.Reading>().last { it.part == MassPart.GOSPEL }.reading
            assertTrue(date, !mass.lat.contains(text.lat.take(90)))
            for (rite in listOf(MissalRite.RITE_1955, MissalRite.RITE_1962)) assertEquals("$date ${rite.rawValue}", "ultimum", lastGospel(date, rite).slug)
        }
    }
}
