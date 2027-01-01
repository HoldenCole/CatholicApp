package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.data.model.MassCommemorations
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.OfficeForm
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The last points of the 1955 and pre-1955 books (docs/office-qa-register.md,
 * nos. 18 and 26): the Creed and the Preface, the Sundays resumed in the week,
 * and the commemorations of the Office on the greater feasts.
 */
class OlderBooksTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }.first { it.isDirectory }
    }
    private val r62 = MissalRite.RITE_1962
    private val r55 = MissalRite.RITE_1955
    private val old = MissalRite.PRE_1955

    @Before
    fun load() = ContentStore.initFromDirectory(assets)

    @After
    fun restore() {
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        ContentStore.officeForm = OfficeForm.ROMAN
    }

    private fun steps(date: String, rite: MissalRite): List<MassStep> {
        val d = LocalDate.parse(date)
        return MassPlan.steps(ContentStore.properForDate(d, rite)!!, LiturgicalContext.forDate(d, rite = rite), rite, showLeonine = false)
    }

    private fun section(date: String, rite: MissalRite, start: String) =
        steps(date, rite).filterIsInstance<MassStep.Ordinary>().map { it.section }.firstOrNull { it.slug.startsWith(start) }

    private fun preface(date: String, rite: MissalRite) =
        section(date, rite, "preface-")!!.let { it.slug to it.body.joinToString(" ") { l -> l.lat } }

    private fun names(date: String, rite: MissalRite): List<String> {
        val t = Json { ignoreUnknownKeys = true }.decodeFromString<MassCommemorations>(File(assets, "mass_commemorations.json").readText())
        return t.days.getValue(rite.rawValue)[date]?.split(" ").orEmpty().map { t.prayers.getValue(it.trimStart('&', '|', '?')).name.lat }
    }

    /** The titles of the commemorations at an hour, by the first words of their prayers. */
    private fun commemorations(slug: String, date: String, rite: MissalRite): List<String> {
        val parts = ContentStore.hourForDate(slug, LocalDate.parse(date), rite)!!.parts
        return parts.indices.filter { parts[it].type == "heading" && parts[it].label == "Commemoratio" }.map { i ->
            parts.drop(i + 1).takeWhile { it.type != "heading" || it.label != "Commemoratio" }
                .first { p: Hour.Part -> p.type == "prayer" || p.type == "oration" || p.type == "collect" }.lat!!.take(40)
        }
    }

    @Test
    fun theCreedOfEverySunday() {
        for (rite in listOf(r62, r55, old)) {
            var d = LocalDate.of(2024, 1, 7)
            while (d.year < 2031) {
                val plan = steps(d.toString(), rite)
                val says = plan.any { it is MassStep.Ordinary && it.section.slug.startsWith("credo") }
                // All Souls is never kept on a Sunday in these books.
                assertTrue("${rite.rawValue} $d", says)
                d = d.plusDays(7)
            }
        }
    }

    @Test
    fun theSevenSorrowsAndSaintPeterInChains() {
        for (rite in listOf(r55, old)) {
            val day = ContentStore.ordoForDate(LocalDate.of(2024, 3, 22), rite)!!
            assertEquals("white", day.color)
            assertTrue(section("2024-03-22", rite, "gloria") != null && section("2024-03-22", rite, "credo") != null)
            val (slug, words) = preface("2024-03-22", rite)
            assertEquals("preface-bvm", slug)
            assertTrue(words, "Et te in Transfixióne" in words)
            assertEquals("preface-apostles", preface("2024-08-01", rite).first)
        }
        assertEquals("violet", ContentStore.ordoForDate(LocalDate.of(2024, 3, 22), r62)!!.color)
        assertTrue(section("2024-08-01", old, "credo") != null)
        assertTrue(section("2024-08-01", r55, "credo") == null)
    }

    /** The rubrics before the Prefaces in the Missal. */
    @Test
    fun thePrefaceNamesTheDay() {
        for (code in listOf(VernacularLanguage.ENGLISH, VernacularLanguage.SPANISH, VernacularLanguage.FRENCH)) {
            ContentStore.applyVernacular(code)
            val said = mapOf(
                "2025-03-25" to "in Annuntiatióne", "2024-07-02" to "in Visitatióne", "2024-08-15" to "in Assumptióne",
                "2025-09-08" to "in Nativitáte", "2024-11-21" to "in Præsentatióne", "2025-12-08" to "in Conceptióne immaculáta",
                "2025-02-11" to "in Conceptióne immaculáta", "2025-09-15" to "in Transfixióne", "2024-02-03" to "in Veneratióne",
                "2024-10-07" to "in Festivitáte",
            )
            for ((date, words) in said) assertTrue("$code $date", words in preface(date, r62).second)
            for (rite in listOf(r62, r55, old)) {
                assertTrue("in hac potíssimum nocte" in preface("2024-03-30", rite).second)
                assertTrue("in hac potíssimum die" in preface("2024-04-02", rite).second)
                assertTrue("in hoc potíssimum" in preface("2024-04-14", rite).second)
                assertTrue("hodiérna die" in preface("2024-05-19", rite).second)
                assertTrue("noctem sacratíssimam" in section("2024-03-30", rite, "canon")!!.body.joinToString(" ") { it.lat })
                assertTrue("diem sacratíssimum" in section("2024-03-31", rite, "canon")!!.body.joinToString(" ") { it.lat })
            }
            // Within her octave, before 1955.
            assertTrue("in Assumptióne" in preface("2024-08-19", old).second)
        }
    }

    @Test
    fun resumedSundaysAndOtherDays() {
        // A Sunday kept off by a feast returns on the first free day, as the first commemoration.
        assertEquals("Dominica XIX Post Pentecosten", names("2024-10-01", old).first())
        assertEquals("Dominica XII Post Pentecosten", names("2026-08-18", old).first())
        assertEquals("ultimum", section("2024-10-01", old, "ultimum")!!.slug)
        // The Assumption on a Sunday, in both books.
        for (rite in listOf(r55, old)) assertEquals(listOf("Dominica XIII Post Pentecosten"), names("2027-08-15", rite))
        // The Sunday within the octave of the Epiphany, on the Monday.
        for (date in listOf("2026-01-12", "2027-01-11", "2028-01-10")) {
            assertEquals("Dominica infra Octavam Epiphaniæ", ContentStore.ordoForDate(LocalDate.parse(date), old)!!.name)
            assertEquals("Infra Octavam Epiphaniæ", names(date, old).first())
        }
        // Rogation Tuesday has the Mass of the Rogations.
        for (rite in listOf(r55, old)) {
            val d = ContentStore.ordoForDate(LocalDate.of(2028, 5, 23), rite)!!
            assertEquals("Feria Tertia in Rogationibus" to "violet", d.name to d.color)
            assertEquals("pasc5-1", d.winnerKey)
        }
    }

    /** Before 1955: Additiones et Variationes VII; 1955: Cum nostra hac aetate III. */
    @Test
    fun theOfficeOfTheGreaterFeasts() {
        // The Sacred Heart has no saint at Lauds.
        for (date in listOf("2026-06-12", "2027-06-04", "2030-06-28")) assertEquals(date, 0, commemorations("laudes", date, old).size)
        // Trinity Sunday: the Sunday alone at Lauds; at II Vespers St Bede, not the simple feast.
        assertTrue(commemorations("laudes", "2024-05-26", old).single().startsWith("Deus, in te sperántium"))
        assertEquals(2, commemorations("vesperae", "2024-05-26", old).size)
        // The next day's feast at II Vespers of the Ascension, Corpus Christi, the Assumption and Easter Tuesday.
        for ((date, words) in mapOf(
            "2024-05-09" to "Sancti Antoníni", "2026-06-04" to "Deus, qui multitúdinem", "2024-08-15" to "Deus, qui præ ómnibus Sanctis",
            "2029-04-03" to "Deus, qui pópulo tuo", "2026-05-26" to "Deus, qui Ecclésiam tuam",
        )) assertTrue("$date ${commemorations("vesperae", date, old)}", commemorations("vesperae", date, old).single().startsWith(words))
        // The Assumption and the Sunday.
        for (rite in listOf(r55, old)) {
            val sunday = "Omnípotens sempitérne Deus, da nob"
            assertTrue(commemorations("vesperae", "2027-08-14", rite).single().startsWith(sunday))
            assertTrue(commemorations("laudes", "2027-08-15", rite).single().startsWith(sunday))
            assertTrue(commemorations("vesperae", "2027-08-15", rite).last().startsWith(sunday))
        }
        assertEquals(0, commemorations("laudes", "2024-08-15", r55).size)
        // St John Cantius on Mission Sunday in 1955.
        for (hour in listOf("laudes", "vesperae")) for (date in listOf("2024-10-20", "2030-10-20")) {
            assertTrue(commemorations(hour, date, r55).single().startsWith("Da, quǽsumus, omnípotens Deus: ut"))
        }
    }
}
