package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.model.MissalSection
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The ceremonies of Holy Week in the three books, and of the Vigil of
 * Pentecost before 1955 (docs/office-qa-register.md, no. 27); the blessing of
 * candles and of ashes (no. 28).
 */
class HolyWeekTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }.first { it.isDirectory }
    }
    private val r62 = MissalRite.RITE_1962
    private val r55 = MissalRite.RITE_1955
    private val old = MissalRite.PRE_1955

    // 2027: Easter is 28 March.
    private val candles = "2027-02-02"
    private val ashes = "2027-02-10"
    private val palms = "2027-03-21"
    private val thursday = "2027-03-25"
    private val friday = "2027-03-26"
    private val vigil = "2027-03-27"
    private val pentecost = "2027-05-15"

    @Before
    fun load() = ContentStore.initFromDirectory(assets)

    @After
    fun restore() = ContentStore.applyVernacular(VernacularLanguage.ENGLISH)

    private fun steps(date: String, rite: MissalRite, leonine: Boolean = false): List<MassStep> {
        val d = LocalDate.parse(date)
        return MassPlan.steps(ContentStore.properForDate(d, rite)!!, LiturgicalContext.forDate(d, rite = rite), rite, leonine)
    }

    private fun sections(date: String, rite: MissalRite) =
        steps(date, rite).filterIsInstance<MassStep.Ordinary>().map { it.section }

    /** The day in order: the sections by slug, the propers by part. */
    private fun order(date: String, rite: MissalRite) = steps(date, rite).map {
        when (it) {
            is MassStep.Ordinary -> it.section.slug
            is MassStep.Proper -> it.part.name
            is MassStep.Reading -> it.part.name
            is MassStep.Added -> "ADDED"
        }
    }

    private fun parts(date: String, rite: MissalRite) = MassPlan.contents(steps(date, rite)).map { it.first }
    private fun text(s: MissalSection) = s.body.joinToString(" ") { it.lat }

    @Test
    fun theOtherDaysHaveNone() {
        val ceremonies = ContentStore.ceremonies().sections.map { it.slug }.toSet()
        for (rite in listOf(r62, r55, old)) {
            val days = generateSequence(LocalDate.of(2027, 1, 1)) { it.plusDays(1) }.takeWhile { it.year == 2027 }
                .filter { d -> order(d.toString(), rite).any { it in ceremonies } }.map { it.toString() }.toList()
            assertEquals(rite.rawValue, listOf(candles, ashes, palms, thursday, friday, vigil) + if (rite == old) listOf(pentecost) else emptyList(), days)
            assertTrue(MassPlan.contents(steps("2027-03-28", rite)).isEmpty())
        }
    }

    @Test
    fun everySectionIsUsedAndEveryUseExists() {
        val c = ContentStore.ceremonies()
        val used = c.plan.values.flatMap { days -> days.values.flatMap { it.values.flatten() } }
        assertEquals(c.sections.map { it.slug }.toSet(), used.toSet())
        assertEquals(c.sections.size, c.sections.map { it.slug }.toSet().size)
        assertEquals(c.plan["1962"]!!.keys, c.plan["1955"]!!.keys)
    }

    @Test
    fun theBlessingOfCandles() {
        for ((rite, b) in listOf(r62 to "1962", r55 to "old", old to "old")) {
            val o = order(candles, rite)
            assertEquals(listOf("candles-$b-blessing", "candles-$b-distribution", "candles-$b-procession", "preces"), o.take(4))
            assertEquals(listOf("The Blessing of Candles", "The Procession", "The Mass"), parts(candles, rite))
            val s = sections(candles, rite)
            assertEquals(5, s[0].body.count { it.lat.startsWith("Orémus.") })
            assertEquals(7, s[0].body.sumOf { l -> l.lat.count { it == '✠' } })
            val whole = s.take(3).joinToString(" ") { text(it) }
            // The rubrics of 1960: white, the short endings, neither Exsúrge nor Flectámus.
            assertEquals(b == "old", "Exsúrge, Dómine" in whole)
            assertEquals(b == "old", "Flectámus génua" in whole)
            assertEquals(b == "old", "per ómnia sǽcula sæculórum" in whole)
            assertTrue((if (b == "old") "violet cope" else "white cope") in s[0].body[0].rubric!!)
            assertEquals(b == "1962", s[3].body[0].rubric!!.startsWith("Left out"))
            assertTrue("ultimum" in o)
        }
        // Every year, on the day itself.
        for (y in 2024..2030) for (rite in listOf(r62, r55, old)) assertTrue(order("$y-02-02", rite).first().startsWith("candles-"))
    }

    @Test
    fun theBlessingOfAshes() {
        for ((rite, b) in listOf(r62 to "1962", r55 to "old", old to "old")) {
            val o = order(ashes, rite)
            assertEquals(listOf("ashes-$b-blessing", "ashes-imposition", "preces"), o.take(3))
            assertEquals(listOf("The Blessing of Ashes", "The Imposition of Ashes", "The Mass"), parts(ashes, rite))
            val s = sections(ashes, rite)
            val prayers = s[0].body.filter { it.lat.startsWith("Orémus.") }
            assertEquals(4, prayers.size)
            assertEquals(3, s[0].body.sumOf { l -> l.lat.count { it == '✠' } })
            assertEquals(b == "old", "qui tecum vivit" in prayers[3].lat)
            assertTrue("Meménto, homo, quia pulvis es" in text(s[1]))
            val note = s[2].body[0].rubric!!
            assertEquals(b == "1962", note.startsWith("Left out") && "ashes" in note)
            assertTrue("ultimum" in o)
        }
    }

    @Test
    fun palmSunday() {
        for (rite in listOf(r62, r55)) {
            val o = order(palms, rite)
            assertEquals("palms-restored-blessing", o.first())
            assertTrue(o.indexOf("palms-restored-entry") < o.indexOf("preces"))
            assertEquals(listOf("The Blessing of Palms", "The Procession", "The Mass"), parts(palms, rite))
            assertEquals(listOf("ultimum-palm-sunday"), o.filter { it.startsWith("ultimum") })
            assertTrue(sections(palms, rite).first { it.slug == "preces" }.body[0].rubric!!.startsWith("Left out"))
            assertTrue(sections(palms, rite).first { it.slug == "ultimum-palm-sunday" }.body[0].rubric!!.startsWith("There is no Last Gospel"))
        }
        // Before 1955 the long blessing with its own Preface; St John's last Gospel after it.
        val o = order(palms, old)
        assertTrue("palms-old-preface" in o)
        assertEquals(listOf("ultimum", "ultimum-palm-sunday"), o.filter { it.startsWith("ultimum") })
        assertFalse(sections(palms, old).first { it.slug == "preces" }.body[0].rubric!!.startsWith("Left out"))
    }

    @Test
    fun holyThursday() {
        for (rite in listOf(r62, r55)) {
            val o = order(thursday, rite)
            assertEquals(o.indexOf("GOSPEL") + 1, o.indexOf("thursday-restored-mandatum"))
            assertEquals(listOf("thursday-restored-repose", "thursday-restored-stripping"), o.takeLast(2))
        }
        // Before 1955 the washing of the feet comes last, after the stripping.
        assertEquals(listOf("ultimum", "thursday-old-repose", "thursday-old-stripping", "thursday-old-mandatum"), order(thursday, old).takeLast(4))
        assertFalse(steps(thursday, old, leonine = true).any { it is MassStep.Ordinary && it.section.slug == "leonine" })
    }

    @Test
    fun goodFriday() {
        for (rite in listOf(r62, r55)) {
            val o = order(friday, rite)
            assertEquals(listOf("friday-restored-opening", "LESSON", "TRACT", "COLLECT", "LESSON", "TRACT", "GOSPEL"), o.take(7))
            assertEquals(listOf("The Passion", "The Solemn Prayers", "The Adoration of the Cross", "Holy Communion"), parts(friday, rite))
            assertEquals("friday-restored-end", o.last())
        }
        val o = order(friday, old)
        assertEquals("LESSON", o.first())
        assertEquals(listOf("friday-old-prayers", "friday-old-cross", "friday-old-reproaches", "friday-old-hymn", "friday-old-procession", "friday-old-presanctified"), o.takeLast(6))
    }

    /** Each book keeps the prayer for the Jews it had: the 1962 Missal has the words of 1959. */
    @Test
    fun thePrayerForTheJewsOfEachBook() {
        fun prayers(rite: MissalRite) = sections(friday, rite).first { it.slug.endsWith("-prayers") }
        for (rite in listOf(r55, old)) {
            assertTrue("Orémus et pro pérfidis Judǽis" in text(prayers(rite)))
            assertTrue("qui étiam judáicam perfídiam" in text(prayers(rite)))
        }
        assertTrue("Orémus et pro Judǽis" in text(prayers(r62)))
        assertFalse("perfíd" in text(prayers(r62)))
        // Before 1955 no one kneels at it; from 1955 they do, as at the eight others.
        fun kneel(rite: MissalRite) = prayers(rite).body.count { "Flectámus génua" in it.lat }
        assertEquals(listOf(9, 9, 8), listOf(r62, r55, old).map { kneel(it) })
        // And the prayer for the Emperor gave way to one for those who govern.
        assertTrue("Christianíssimo Imperatóre" in text(prayers(old)))
        assertTrue("res públicas moderántibus" in text(prayers(r55)))
    }

    @Test
    fun theEasterVigil() {
        for (rite in listOf(r62, r55)) {
            val o = order(vigil, rite)
            assertEquals(4, o.count { it.startsWith("vigil-restored-lesson-") })
            assertTrue(o.indexOf("vigil-restored-promises") < o.indexOf("vigil-restored-litany-2"))
            assertEquals("kyrie", o[o.indexOf("vigil-restored-litany-2") + 1])
            assertEquals("POSTCOMMUNION", o[o.indexOf("vigil-restored-lauds") + 1])
            assertFalse("preces" in o)
            assertFalse("ultimum" in o)
        }
        val o = order(vigil, old)
        assertEquals(12, o.count { it.startsWith("vigil-old-prophecy-") })
        assertEquals("POSTCOMMUNION", o[o.indexOf("vigil-old-vespers") + 1])
        // The Mass has Psalm 42 and the Confession, no Introit, and St John's last Gospel.
        assertEquals(listOf("preces", "confiteor", "versiculi", "aufer", "kyrie"), o.subList(o.indexOf("preces"), o.indexOf("kyrie") + 1))
        assertEquals("ultimum", o.last())
        assertTrue("Júdica me, Deus" in text(sections(vigil, old).first { it.slug == "preces" }))
        // The Epistle alone is left of the lessons kept with the propers.
        for (rite in listOf(r62, r55, old)) {
            val readings = steps(vigil, rite).filterIsInstance<MassStep.Reading>()
            assertEquals(listOf(MassPart.EPISTLE, MassPart.GOSPEL), readings.map { it.part })
            assertEquals("Col 3:1-4", readings[0].reading.ref)
            assertTrue("consurrexístis cum Christo" in readings[0].reading.lat)
        }
    }

    @Test
    fun theVigilOfPentecostBefore1955() {
        val o = order(pentecost, old)
        assertEquals(6, o.count { it.startsWith("pentecost-prophecy-") })
        assertEquals("preces", o[o.indexOf("pentecost-litany") + 1])
        assertTrue("INTROIT" in o)
        assertEquals(listOf("The Prophecies", "The Blessing of the Font", "The Litany of the Saints", "The Mass"), parts(pentecost, old))
        assertEquals("preces", order(pentecost, r62).first())
    }

    /** The list at the top leads to the section or the Mass it names. */
    @Test
    fun thePartsLeadToTheirPlace() {
        for (rite in listOf(r62, r55, old)) for (d in listOf(candles, ashes, palms, thursday, friday, vigil)) {
            val steps = steps(d, rite)
            val places = MassPlan.contents(steps)
            assertEquals(places.map { it.second }.sorted(), places.map { it.second })
            for ((name, i) in places) when (val s = steps[i]) {
                is MassStep.Ordinary -> if (s.section.contents != null) assertEquals(name, s.section.contents)
                    else assertEquals("The Mass" to true, name to (s.section.slug in setOf("preces", "kyrie")))
                is MassStep.Reading -> assertEquals("The Passion" to MassPart.GOSPEL, name to s.part)
                else -> throw AssertionError("$rite $d $name")
            }
        }
    }

    /** Every line, rubric and name has its Spanish and its French. */
    @Test
    fun everythingIsTranslated() {
        val eng = ContentStore.ceremonies().sections
        for (lang in listOf(VernacularLanguage.SPANISH, VernacularLanguage.FRENCH)) {
            ContentStore.applyVernacular(lang)
            ContentStore.ceremonies().sections.zip(eng).forEach { (t, e) ->
                assertNotEquals("${e.slug} $lang", e.english, t.english)
                assertEquals(e.contents == null, t.contents == null)
                if (e.contents != null) assertNotEquals("${e.slug} $lang", e.contents, t.contents)
                t.body.zip(e.body).forEachIndexed { i, (a, b) ->
                    assertEquals(b.lat, a.lat)
                    assertTrue("${e.slug} $i $lang", a.eng.isNotBlank() && a.eng != b.eng)
                    assertEquals("${e.slug} $i $lang", b.rubric == null, a.rubric == null)
                    if (b.rubric != null) assertNotEquals("${e.slug} $i $lang", b.rubric, a.rubric)
                    // The crosses of the blessings stand in every language.
                    assertEquals("${e.slug} $i $lang", b.lat.count { it == '✠' }, a.eng.count { it == '✠' })
                }
            }
            assertNotEquals("The Mass", parts(palms, r62).last())
            assertNotEquals("The Passion", parts(friday, r62).first())
        }
    }
}
