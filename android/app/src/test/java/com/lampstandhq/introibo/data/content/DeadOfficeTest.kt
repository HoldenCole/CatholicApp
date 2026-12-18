package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.OfficeForm
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The Office of the Dead (DeadOffice) is Divinum Officium's votive office
 * (C9) in each book, Vespers, Matins and Lauds, as DO prints it: this pins
 * the structure of each book, the weekday's nocturn of the 1955 Matins, and
 * that the Spanish and French columns are whole.
 */
class DeadOfficeTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }
            .firstOrNull { it.isDirectory } ?: error("no assets")
    }

    private val drawn = setOf("heading", "antiphon", "psalm", "canticle", "vr", "reading", "responsory", "pater", "text", "rubric", "collect")

    // Monday 18 January 2027 and the six days after it.
    private val week = (0L..6L).map { LocalDate.of(2027, 1, 18).plusDays(it) }

    private val rites = mapOf("1962" to MissalRite.RITE_1962, "1955" to MissalRite.RITE_1955, "pre1955" to MissalRite.PRE_1955)

    @After
    fun restore() {
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        ContentStore.officeForm = OfficeForm.ROMAN
    }

    /** The Office of the Dead of [book] on [date]. */
    private fun office(book: String, date: LocalDate = week[0]): Hour {
        ContentStore.officeForm = if (book == "monastic") OfficeForm.MONASTIC_1963 else OfficeForm.ROMAN
        return ContentStore.officeOfTheDead(rites[book] ?: MissalRite.RITE_1962, date)!!
    }

    /** The parts of one hour ("Ad Vésperas", "Ad Matutínum", "Ad Laudes") of [h]. */
    private fun hourOf(h: Hour, heading: String): List<Hour.Part> {
        val start = h.parts.indexOfFirst { it.type == "heading" && it.label == heading }
        assertTrue("no $heading", start >= 0)
        val end = h.parts.withIndex().indexOfFirst { (i, p) -> i > start && p.type == "heading" && p.label?.startsWith("Ad ") == true && p.label != "Ad Nocturnum" }
        return h.parts.subList(start + 1, if (end < 0) h.parts.size else end)
    }

    private fun psalms(parts: List<Hour.Part>) = parts.filter { it.type == "psalm" || it.type == "canticle" }.map { it.label }

    @Test
    fun everyBookComesOutWholeInEveryLanguage() {
        ContentStore.initFromDirectory(assets)
        for (lang in VernacularLanguage.entries) {
            ContentStore.applyVernacular(lang)
            for (book in DeadOffice.BOOKS) for (day in week) {
                val h = office(book, day)
                assertEquals("$book: Vespers, Matins, Lauds", listOf("Ad Vésperas", "Ad Matutínum", "Ad Laudes"),
                    h.parts.filter { it.type == "heading" && it.label?.startsWith("Ad ") == true && it.label != "Ad Nocturnum" }.map { it.label })
                for (p in h.parts) {
                    assertTrue("$lang $book: undrawn part ${p.type}", p.type in drawn)
                    when (p.type) {
                        "heading" -> assertTrue(p.label != null)
                        "psalm", "canticle" -> assertTrue("$book ${p.label}", !p.verses.isNullOrEmpty() && p.verses!!.all { it.lat.isNotBlank() && it.eng.isNotBlank() })
                        else -> assertTrue("$lang $book ${p.type}: no text", !p.lat.isNullOrBlank() && !p.eng.isNullOrBlank())
                    }
                }
            }
        }
    }

    @Test
    fun theSpanishAndFrenchColumnsAreWhole() {
        val bundle = Json.parseToJsonElement(File(assets, "office_dead.json").readText()).jsonObject
        val texts = bundle["texts"]!!.jsonArray
        // every text a reader sees as content (not a label: the Latin headings and "Ant.")
        val content = HashSet<Int>()
        for (p in bundle["parts"]!!.jsonArray) {
            val o = p.jsonObject
            for (k in listOf("x", "r")) o[k]?.let { content += it.jsonPrimitive.int }
            (o["v"] as? JsonArray)?.forEach { content += it.jsonPrimitive.int }
        }
        for (code in listOf("es", "fr")) {
            val col = Json.parseToJsonElement(File(assets, "office_dead_$code.json").readText()).jsonArray
            assertEquals(texts.size, col.size)
            val missing = content.filter { col[it] is JsonNull }.map { texts[it].jsonArray[0].jsonPrimitive.content }
            assertTrue("$code lacks: $missing", missing.isEmpty())
        }
        // and they are Spanish and French: Psalm 50's first verse
        ContentStore.initFromDirectory(assets)
        val first = { lang: VernacularLanguage ->
            ContentStore.applyVernacular(lang)
            hourOf(office("1962"), "Ad Laudes").first { it.label == "Psalmus 50" }.verses!!.first().eng
        }
        val en = first(VernacularLanguage.ENGLISH); val es = first(VernacularLanguage.SPANISH); val fr = first(VernacularLanguage.FRENCH)
        assertTrue("$en / $es / $fr", en != es && en != fr && es != fr)
    }

    @Test
    fun laudsAndVespersAreTheBooks() {
        ContentStore.initFromDirectory(assets)
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        for (book in DeadOffice.BOOKS) {
            val h = office(book)
            val lauds = psalms(hourOf(h, "Ad Laudes"))
            val vespers = psalms(hourOf(h, "Ad Vésperas"))
            // Divino Afflatu says Psalm 129 (Lauds) and Psalm 145 (Vespers) among the preces
            // after the canticle; the 1955 and 1960 books (and the Monastic, as DO prints it) leave them out.
            val older = book == "pre1955"
            assertEquals(book, listOf("Psalmus 50", "Psalmus 64", "Psalmus 62", "Canticum Ezechiæ", "Psalmus 150", "Canticum Zachariæ") +
                (if (older) listOf("Psalmus 129") else emptyList()), lauds)
            assertEquals(book, listOf("Psalmus 114", "Psalmus 119", "Psalmus 120", "Psalmus 129", "Psalmus 137", "Canticum B. Mariæ Virginis") +
                (if (older) listOf("Psalmus 145") else emptyList()), vespers)
            // no opening versicle, no hymn; the older books' secret Pater opens each hour
            assertTrue(book, h.parts.none { it.type == "vr" && (it.lat!!.contains("Dómine, lábia") || it.lat!!.contains("Deus, in adjutórium")) })
            assertTrue(book, h.parts.none { it.type == "hymn" })
            assertEquals(book, if (older) 3 else 0, h.parts.count { it.type == "heading" && it.label == "Incipit" })
            // each verse of the psalms ends with Réquiem ætérnam, not the Glória Patri
            assertTrue(book, h.parts.none { p -> p.verses?.any { it.lat.startsWith("Glória Patri") } == true })
            assertTrue(book, hourOf(h, "Ad Laudes").first { it.label == "Psalmus 150" }.verses!!.last().lat.startsWith("℟. Et lux perpétua"))
            // DO prints each antiphon again after its psalm: the views add no repeat of their own
            assertTrue(book, AntiphonPlacement.repeats(h.parts).isEmpty())
        }
    }

    @Test
    fun matinsHasTheInvitatoryWovenIntoTheVeniteAndItsNocturns() {
        ContentStore.initFromDirectory(assets)
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        for (book in DeadOffice.BOOKS) {
            val matins = hourOf(office(book), "Ad Matutínum")
            // the Invitatory said twice, then woven into the Venite's five stanzas, whole or its second half,
            // Réquiem ætérnam in place of the Glória Patri, and said twice more
            val inv = matins.dropWhile { it.label != "Invitatorium" }.drop(1).takeWhile { it.type != "heading" }
            val shape = inv.joinToString(" ") { p ->
                when {
                    p.type == "antiphon" && p.lat!!.startsWith("Regem") -> "A"
                    p.type == "antiphon" && p.lat!!.startsWith("Veníte adorémus") -> "a"
                    p.type == "text" -> "V"
                    p.type == "vr" && p.lat!!.startsWith("℣. Réquiem") -> "R"
                    else -> "?"
                }
            }
            assertEquals(book, "A A V A V a V A V a V A R a A", shape)
            val nocturns = matins.filter { it.type == "heading" && (it.label!!.startsWith("Nocturnus") || it.label == "Ad Nocturnum") }.map { it.label }
            val readings = matins.count { it.type == "reading" && it.label!!.startsWith("Lectio") }
            if (book == "1955") {
                assertEquals(listOf("Ad Nocturnum"), nocturns)
                assertEquals(3, readings)
            } else {
                assertEquals(book, listOf("Nocturnus I", "Nocturnus II", "Nocturnus III"), nocturns)
                assertEquals(book, 9, readings)
                assertEquals(book, listOf("Psalmus 5", "Psalmus 6", "Psalmus 7", "Psalmus 22", "Psalmus 24", "Psalmus 26",
                    "Psalmus 39", "Psalmus 40", "Psalmus 41") + (if (book == "pre1955") listOf("Psalmus 129") else emptyList()), psalms(matins))
            }
        }
    }

    @Test
    fun the1955MatinsSaysTheNocturnOfTheWeekday() {
        ContentStore.initFromDirectory(assets)
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        val first = listOf("Psalmus 5", "Psalmus 6", "Psalmus 7")
        val second = listOf("Psalmus 22", "Psalmus 24", "Psalmus 26")
        val third = listOf("Psalmus 39", "Psalmus 40", "Psalmus 41")
        // Monday … Sunday
        val expected = listOf(first, second, third, first, second, third, first)
        for ((day, ps) in week.zip(expected)) {
            assertEquals(day.dayOfWeek.name, ps, psalms(hourOf(office("1955", day), "Ad Matutínum")))
            // the antiphons intoned before the psalm, said whole after it
            val m = hourOf(office("1955", day), "Ad Matutínum")
            val i = m.indexOfFirst { it.label == ps[0] }
            assertTrue(m[i + 1].lat!!.startsWith(m[i - 1].lat!!.trimEnd('.', ',', ':')))
        }
    }

    @Test
    fun theOfficeFormChoosesTheBookAndAnchorsFollow() {
        ContentStore.initFromDirectory(assets)
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        // the template (what search indexes) is the 1962 book
        val template = ContentStore.hour(DeadOffice.SLUG)!!
        assertEquals(office("1962").parts, template.parts)
        // the Office screen and anchor-free links open the reader's book, today's nocturn
        val today = office("1955", LocalDate.now()).parts
        assertEquals(today, ContentStore.hourForToday(DeadOffice.SLUG, MissalRite.RITE_1955)!!.parts)
        assertNotNull(ContentStore.hourForDate(DeadOffice.SLUG, week[0], MissalRite.PRE_1955))
        ContentStore.officeForm = OfficeForm.MONASTIC_1963
        assertEquals(office("monastic").parts, ContentStore.hourForDate(DeadOffice.SLUG, week[0], MissalRite.RITE_1955)!!.parts)
        // a search hit on the 1962 book lands on the same part of the reader's
        val i = template.parts.indexOfFirst { it.label == "Psalmus 150" }
        val pre = office("pre1955")
        assertEquals("Psalmus 150", pre.parts[DeadOffice.anchor(i, template, pre)].label)
        val r = template.parts.indexOfLast { it.type == "collect" }
        assertEquals(template.parts[r].lat, pre.parts[DeadOffice.anchor(r, template, pre)].lat)
    }
}
