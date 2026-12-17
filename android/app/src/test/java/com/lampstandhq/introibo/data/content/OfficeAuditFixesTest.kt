package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.OfficeForm
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The findings of the December 2026 Office audit, each pinned on a day that
 * showed it: texts the data carried that never reached the reader, or reached
 * it wrong (docs/office-qa-register.md).
 */
class OfficeAuditFixesTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }
            .firstOrNull { it.isDirectory } ?: error("no assets")
    }

    @After
    fun restore() {
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        ContentStore.officeForm = OfficeForm.ROMAN
    }

    private fun hour(slug: String, y: Int, m: Int, d: Int, rite: MissalRite = MissalRite.RITE_1962): List<Hour.Part> {
        ContentStore.initFromDirectory(assets)
        return ContentStore.hourForDate(slug, LocalDate.of(y, m, d), rite)!!.parts
    }

    private fun texts(parts: List<Hour.Part>): List<String> = parts.flatMap { p ->
        listOfNotNull(p.lat, p.eng, p.latR, p.engR, p.antiphonLat, p.antiphonEng) + (p.verses ?: emptyList()).flatMap { listOf(it.lat, it.eng) }
    }

    @Test
    fun commemorationHeadingCarriesTheOfficesName() {
        val ps = hour("laudes", 2026, 12, 2, MissalRite.RITE_1955)
        val h = ps.first { it.type == "heading" && it.label == "Commemoratio" }
        assertEquals("S. Bibianæ Virginis et Martyris", h.title)
    }

    @Test
    fun paschalShortResponsoryKeepsItsVersicleBare() {
        val r = hour("tertia", 2027, 4, 14).first { it.type == "responsory" }.lat!!
        assertTrue(r, r.contains("℣. Vos elégit Deus in hereditátem sibi.\n"))
        assertTrue(r, r.contains("℟. Allelúja, allelúja."))
    }

    @Test
    fun paschalComplineVersicleAndInvitatory() {
        val c = hour("completorium", 2027, 4, 14).first { (it.lat ?: "").startsWith("Custódi nos") }
        assertTrue(c.lat, c.lat!!.endsWith("allelúja."))
        assertTrue(c.latR, c.latR!!.endsWith("allelúja."))
        // the Easter octave: Hæc dies, no versicle
        assertFalse(hour("completorium", 2027, 3, 29).any { (it.lat ?: "").startsWith("Custódi nos") })
        val inv = hour("matutinum", 2027, 4, 21).first { it.variationKey == "invit" }
        assertTrue(inv.lat, inv.lat!!.contains("allel"))
    }

    @Test
    fun passiontideOmitsTheGloriaPatri() {
        val r = hour("tertia", 2027, 3, 15).first { it.type == "responsory" }.lat!!
        assertFalse(r, r.contains("Glória Patri"))
        val venite = hour("matutinum", 2027, 3, 15).first { it.variationKey == "matutinum.psalm1" }
        assertFalse(venite.verses!!.any { it.lat.contains("Glória Patri") })
    }

    @Test
    fun vexillaRegisTakesThePassiontideLine() {
        val h = hour("vesperae", 2027, 3, 20).first { it.type == "hymn" }
        assertTrue(h.lat!!.contains("Hoc Passiónis témpore"))
        assertTrue(h.eng!!.contains("This holy Passiontide avail"))
    }

    @Test
    fun epiphanyPsalm94HasItsAntiphonNotAPlaceholder() {
        assertFalse(texts(hour("matutinum", 2027, 1, 6)).any { it.contains("\$ant") })
    }

    @Test
    fun noUnderscoreLinesAnywhere() {
        for ((slug, d) in listOf("laudes" to 18, "vesperae" to 18, "laudes" to 25)) {
            for (rite in MissalRite.entries) {
                ContentStore.initFromDirectory(assets)
                val ps = ContentStore.hourForDate(slug, LocalDate.of(2027, 1, d), rite)?.parts ?: continue
                assertFalse("$rite $slug 01-$d", texts(ps).any { t -> t.split("\n").any { it.trim() == "_" } })
            }
        }
    }

    @Test
    fun theVernacularFrameTextsAreTranslated() {
        ContentStore.initFromDirectory(assets)
        for (lang in listOf(VernacularLanguage.SPANISH, VernacularLanguage.FRENCH)) {
            ContentStore.applyVernacular(lang)
            for (slug in listOf("matutinum", "completorium")) {
                val ps = ContentStore.hourForDate(slug, LocalDate.of(2026, 11, 29), MissalRite.RITE_1962)!!.parts
                val v = ps.flatMap { listOfNotNull(it.eng, it.engR) }
                assertFalse("$lang $slug", v.any { it.contains("Glory be to the Father") || it.contains("world without end") })
                // the French hymns are cut in stanzas like the Latin
                ps.filter { it.type == "hymn" && it.eng != null }.forEach { h ->
                    assertFalse("$lang $slug hymn", h.eng!!.contains("\n_\n"))
                }
            }
        }
    }

    @Test
    fun jubeDomineUnderTheRubricsOf1960() {
        val m = hour("matutinum", 2027, 1, 13).filter { (it.lat ?: "").startsWith("Jube") }
        assertTrue(m.isNotEmpty() && m.all { it.lat == "Jube, Dómine, benedícere." })
        val c = hour("completorium", 2027, 1, 13, MissalRite.PRE_1955).first { it.label == "Blessing" }
        assertEquals("Jube, domne, benedícere.", c.lat)
    }

    @Test
    fun noEmptyAntiphonHeadings() {
        val ps = hour("tertia", 2027, 3, 25)
        assertFalse(ps.any { it.type == "antiphon" && it.lat.isNullOrBlank() })
    }

    @Test
    fun linesPairByTheirMarks() {
        val lat = "℟. Vidéntes stellam Magi:\n* Et intrántes.\n℣. Stella.\n℟. Et intrántes."
        val eng = "℟. When the wise men saw the star:\n* And when they were come\nand had opened their treasures.\n℣. The star.\n℟. And when they were come."
        val pairs = OfficeLines.responsory(lat, eng)
        assertEquals(3, pairs.size)
        assertTrue(pairs[1].first.startsWith("℣.") && pairs[1].second.startsWith("℣."))
        val st = OfficeLines.stanzas("A\nB\n\nC\nD", "a\nb\nc\nd")
        assertEquals(listOf("A\nB" to "a\nb", "C\nD" to "c\nd"), st)
        assertNotNull(OfficeLines.stanzas("A\n_\nB", "a\n\nb").let { s -> s.takeIf { it.size == 2 } })
    }
}
