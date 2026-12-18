package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.OfficeForm
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * All Souls (AllSoulsOffice) is Divinum Officium's own page in every book:
 * this pins the day DO keeps it on, the hours taken from DO and the shape of
 * the Office of the Dead in each, and that the assembled Office stands on
 * every other day.
 */
class AllSoulsOfficeTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }
            .firstOrNull { it.isDirectory } ?: error("no assets")
    }

    private val hours = listOf("matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium")
    private val rites = listOf(MissalRite.RITE_1962, MissalRite.RITE_1955, MissalRite.PRE_1955)
    private val years = 2025..2035

    /** DO's day for All Souls: the 2nd, or the 3rd when the 2nd is a Sunday. */
    private fun allSouls(year: Int): LocalDate =
        LocalDate.of(year, 11, 2).let { if (it.dayOfWeek == DayOfWeek.SUNDAY) it.plusDays(1) else it }

    @After
    fun restore() {
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        ContentStore.officeForm = OfficeForm.ROMAN
    }

    private fun lats(h: Hour) = h.parts.flatMap { p -> listOfNotNull(p.ref, p.lat, p.latR) + p.verses.orEmpty().map { it.lat } }

    @Test
    fun theDayIsDOsAndOtherDaysAreAssembled() {
        ContentStore.initFromDirectory(assets)
        assertEquals(LocalDate.of(2025, 11, 3), allSouls(2025))
        assertEquals(LocalDate.of(2031, 11, 3), allSouls(2031))
        for (rite in rites) for (year in years) {
            val day = allSouls(year)
            for (slug in hours) {
                val h = ContentStore.allSoulsHourForDate(slug, day, rite.rawValue)
                assertNotNull("$rite $day $slug", h)
                // hourForDate (what every screen and the dumps use) shows DO's page
                assertEquals("$rite $day $slug", h!!.parts, ContentStore.hourForDate(slug, day, rite)!!.parts)
            }
            // the evening before: only Divino Afflatu's Compline of the Dead
            val eve = day.minusDays(1)
            for (slug in hours) {
                val taken = ContentStore.allSoulsHourForDate(slug, eve, rite.rawValue) != null
                assertEquals("$rite $eve $slug", rite == MissalRite.PRE_1955 && slug == "completorium", taken)
            }
            // the day after is assembled
            if (day.dayOfMonth == 2) assertNull(ContentStore.allSoulsHourForDate("laudes", day.plusDays(1), rite.rawValue))
        }
        // a Sunday 2 November is the Sunday's own office
        assertNull(ContentStore.allSoulsHourForDate("matutinum", LocalDate.of(2031, 11, 2), "1962"))
        assertNull(ContentStore.allSoulsHourForDate("matutinum", LocalDate.of(2025, 11, 2), "pre1955"))
    }

    @Test
    fun everyHourIsTheOfficeOfTheDead() {
        ContentStore.initFromDirectory(assets)
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        for (rite in rites) for (year in years) {
            val day = allSouls(year)
            val h = hours.associateWith { ContentStore.hourForDate(it, day, rite)!! }
            val label = "$rite $day"
            // no opening versicles, no hymn, no doxology part, Réquiem ætérnam for the Glória Patri
            for (slug in hours.take(6)) {
                val l = lats(h.getValue(slug))
                assertTrue("$label $slug: Glória Patri", l.none { it.startsWith("Glória Patri") })
                assertTrue("$label $slug: opening", h.getValue(slug).parts.none { it.type == "vr" && (it.lat!!.contains("Dómine, lábia mea") || it.lat!!.contains("Deus ✠ in adjutórium")) })
                assertTrue("$label $slug: Réquiem", l.any { it.startsWith("℣. Réquiem ætérnam") })
                assertTrue("$label $slug", h.getValue(slug).parts.none { it.type == "hymn" || it.type == "doxology" })
            }
            // Matins: the invitatory woven into the Venite; no absolution, blessings or Tu autem;
            // St Augustine and 1 Corinthians 15 in the 2nd and 3rd nocturns; the Libera me
            val m = h.getValue("matutinum")
            val ml = lats(m)
            assertTrue(label, m.parts.count { it.type == "text" && it.lat!!.startsWith("Veníte, exsultémus") } == 1)
            assertTrue(label, m.parts.count { it.type == "antiphon" && it.lat!!.startsWith("Regem, cui ómnia vivunt") } >= 5)
            assertTrue(label, ml.none { it.startsWith("Exáudi, Dómine Jesu Christe") || it.contains("Jube, domne") || it.startsWith("℣. Tu autem, Dómine") })
            assertEquals(label, 9, m.parts.count { it.type == "reading" && it.label!!.startsWith("Lectio") })
            assertTrue(label, ml.any { it.startsWith("Ex Libro sancti Augustíni") })
            assertTrue(label, ml.any { it.contains("1 Cor 15:51-58") })
            assertTrue(label, ml.any { it.startsWith("℟. Líbera me, Dómine, de morte ætérna") })
            // Lauds: Pater noster, A porta ínferi and Requiéscant before Dómine, exáudi; the Fidelium collect
            val lauds = lats(h.getValue("laudes"))
            val porta = lauds.indexOfFirst { it.startsWith("℣. A porta ínferi") }
            val exaudi = lauds.indexOfFirst { it.startsWith("℣. Dómine, exáudi") }
            assertTrue(label, porta in 0 until exaudi && lauds.subList(porta, exaudi).any { it.startsWith("℣. Requiéscant in pace") })
            assertTrue(label, lauds.any { it.startsWith("Pater noster") })
            assertTrue(label, h.getValue("laudes").parts.any { it.type == "collect" && it.lat!!.contains("Fidélium, Deus") })
            // the antiphons said whole before their psalms (1955 doubles them on All Souls too)
            assertTrue(label, h.getValue("laudes").parts.any { it.type == "antiphon" && it.lat == "Exsultábunt Dómino * ossa humiliáta." })
            assertTrue(label, AntiphonPlacement.repeats(h.getValue("laudes").parts).isEmpty())
            // Prime reads the day's notice in the martyrology
            assertTrue(label, lats(h.getValue("prima")).any { it.contains("Hac die Commemorátio ómnium Fidélium Defunctórum") })
            // Vespers and Compline: of the Dead in 1960 (unless the next day is a Sunday);
            // in the older books those of the following day, Compline with its short lesson
            val vesp = lats(h.getValue("vesperae"))
            val comp = lats(h.getValue("completorium"))
            val deadEvening = rite == MissalRite.RITE_1962 && day.dayOfWeek != DayOfWeek.SATURDAY
            assertEquals(label, deadEvening, vesp.any { it.contains("Fidélium, Deus") })
            assertEquals(label, deadEvening, comp.none { it.startsWith("Fratres: Sóbrii estóte") })
            if (!deadEvening) assertTrue(label, comp.any { it.startsWith("Glória Patri") })
        }
        // Divino Afflatu: the Compline of the Dead on the evening before (Psalms 122, 141, 142)
        val eve = ContentStore.hourForDate("completorium", LocalDate.of(2026, 11, 1), MissalRite.PRE_1955)!!
        assertEquals(listOf("Psalmus 122", "Psalmus 141", "Psalmus 142"), eve.parts.filter { it.type == "psalm" }.map { it.label })
    }

    @Test
    fun theMonasticBookAndTheLanguages() {
        ContentStore.initFromDirectory(assets)
        // the Monastic Breviary's All Souls, also outside its own table (2026, 2031)
        ContentStore.officeForm = OfficeForm.MONASTIC_1963
        for (year in years) {
            val day = allSouls(year)
            for (slug in hours) assertNotNull("$day $slug", ContentStore.monasticHourForDate(slug, day))
            assertTrue(lats(ContentStore.monasticHourForDate("laudes", day)!!).none { it.startsWith("Glória Patri") })
        }
        ContentStore.officeForm = OfficeForm.ROMAN
        // DO's Spanish and French: every text a reader sees has its column (DO's own, or "" where DO prints none)
        val day = allSouls(2026)
        val first = { lang: VernacularLanguage ->
            ContentStore.applyVernacular(lang)
            ContentStore.hourForDate("laudes", day, MissalRite.RITE_1962)!!.parts.first { it.type == "psalm" }.verses!!.first().eng
        }
        val en = first(VernacularLanguage.ENGLISH); val es = first(VernacularLanguage.SPANISH); val fr = first(VernacularLanguage.FRENCH)
        assertTrue("$en / $es / $fr", en != es && en != fr && es != fr && en.isNotBlank() && es.isNotBlank() && fr.isNotBlank())
        for (lang in listOf(VernacularLanguage.SPANISH, VernacularLanguage.FRENCH)) {
            ContentStore.applyVernacular(lang)
            for (rite in rites) for (slug in hours) {
                val h = ContentStore.hourForDate(slug, day, rite)!!
                assertFalse("$lang $rite $slug", h.parts.any { p -> p.type != "heading" && p.eng == null && p.lat != null })
            }
        }
    }
}
