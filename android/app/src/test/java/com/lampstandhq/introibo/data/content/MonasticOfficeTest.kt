package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.OfficeForm
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The 1963 Monastic Breviary (MonasticOffice): every hour of a day of the
 * table comes out whole, in the parts the Office views draw, with Latin on
 * one side and the reader's vernacular on the other; outside the table the
 * Roman Office stands.
 */
class MonasticOfficeTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }
            .firstOrNull { it.isDirectory } ?: error("no assets")
    }

    private val drawn = setOf(
        "heading", "antiphon", "psalm", "canticle", "hymn", "vr", "reading", "responsory",
        "responsory_breve", "collect", "pater", "text", "rubric",
    )

    // The first Sunday of Advent 2026, and a weekday of Lent 2027.
    private val days = listOf(LocalDate.of(2026, 11, 29), LocalDate.of(2027, 3, 10))

    @After
    fun restore() {
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        ContentStore.officeForm = OfficeForm.ROMAN
    }

    @Test
    fun everyHourComesOutWholeInEveryLanguage() {
        ContentStore.initFromDirectory(assets)
        for (lang in VernacularLanguage.entries) {
            ContentStore.applyVernacular(lang)
            for (day in days) {
                for (slug in MonasticOffice.HOURS) {
                    val h = ContentStore.monasticHourForDate(slug, day)
                    assertNotNull("$lang $day $slug", h)
                    val parts = h!!.parts
                    assertTrue("$lang $day $slug: too few parts (${parts.size})", parts.size >= 6)
                    for (p in parts) {
                        assertTrue("$lang $day $slug: undrawn part ${p.type}", p.type in drawn)
                        when (p.type) {
                            "heading" -> assertTrue(p.label != null)
                            "psalm", "canticle" -> assertTrue("$day $slug ${p.label}", !p.verses.isNullOrEmpty())
                            else -> assertTrue("$lang $day $slug ${p.type}: no text", !p.lat.isNullOrBlank() && !p.eng.isNullOrBlank())
                        }
                    }
                }
            }
        }
    }

    @Test
    fun theMonasticHoursAreTheRuleOfStBenedicts() {
        ContentStore.initFromDirectory(assets)
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        val day = days[0]
        // Matins opens with Domine, labia mea aperies thrice and Psalm 3, then the Invitatory.
        val matins = ContentStore.monasticHourForDate("matutinum", day)!!
        val opening = matins.parts.filter { it.type == "vr" }.take(3)
        assertTrue(opening.all { it.lat!!.startsWith("℣. Dómine, lábia") })
        assertTrue(matins.parts.any { it.type == "psalm" && it.label == "Psalmus 3" })
        // A Sunday has twelve lessons, each after its "Jube, domne" and blessing (DO prints them
        // ahead of the lesson's title), and the secret Pater's rubric is a rubric.
        assertEquals(12, matins.parts.count { it.type == "reading" && it.label?.startsWith("Lectio") == true })
        assertEquals(12, matins.parts.count { it.type == "vr" && it.lat!!.startsWith("℣. Jube, domne") })
        assertEquals(12, matins.parts.count { it.type == "text" && it.lat!!.startsWith("Benedictio.") })
        assertTrue(matins.parts.any { it.type == "rubric" && it.lat!!.startsWith("Pater Noster dicitur secreto") })
        // Lauds: Psalm 66, then Psalm 50 (outside Paschaltide), and the Laudate psalms.
        val lauds = ContentStore.monasticHourForDate("laudes", day)!!
        val psalms = lauds.parts.filter { it.type == "psalm" }.map { it.label }
        assertEquals("Psalmus 66", psalms.first())
        assertTrue(psalms.containsAll(listOf("Psalmus 148", "Psalmus 149", "Psalmus 150")))
        // Compline: Psalms 4, 90 and 133, and no Nunc dimittis.
        val compline = ContentStore.monasticHourForDate("completorium", day)!!
        assertEquals(listOf("Psalmus 4", "Psalmus 90", "Psalmus 133"), compline.parts.filter { it.type == "psalm" }.map { it.label })
        assertTrue(compline.parts.none { it.type == "canticle" })
    }

    @Test
    fun theSpanishAndFrenchAreTheirOwn() {
        ContentStore.initFromDirectory(assets)
        val day = days[0]
        ContentStore.applyVernacular(VernacularLanguage.SPANISH)
        val es = ContentStore.monasticHourForDate("completorium", day)!!
        ContentStore.applyVernacular(VernacularLanguage.FRENCH)
        val fr = ContentStore.monasticHourForDate("completorium", day)!!
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        val en = ContentStore.monasticHourForDate("completorium", day)!!
        val v = { h: com.lampstandhq.introibo.data.model.Hour -> h.parts.first { it.type == "psalm" }.verses!!.first().eng }
        assertTrue(v(en), v(en).isNotBlank())
        assertTrue(v(es) != v(en) && v(fr) != v(en) && v(es) != v(fr))
    }

    @Test
    fun outsideTheTableTheRomanOfficeStands() {
        ContentStore.initFromDirectory(assets)
        assertNull(ContentStore.monasticHourForDate("laudes", LocalDate.of(2031, 6, 1)))
        assertTrue(ContentStore.monasticCovers(days[0]))
        assertNotNull(ContentStore.hourForDate("laudes", LocalDate.of(2026, 11, 29), MissalRite.RITE_1962))
    }
}
