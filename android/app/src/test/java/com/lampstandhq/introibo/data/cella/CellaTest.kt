package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.links.LinkTarget
import com.lampstandhq.introibo.data.liturgical.Computus
import com.lampstandhq.introibo.data.model.Devotion
import com.lampstandhq.introibo.data.model.MissalProperEntry
import com.lampstandhq.introibo.data.model.Spirituality
import com.lampstandhq.introibo.storage.progress.PrayerRule
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** The Cella tab: the plan, the day, the pages, and the shipped texts behind them. */
class CellaTest {
    private val assets = File("src/main/assets")
    private val json = Json { ignoreUnknownKeys = true }
    private val rite = MissalRite.RITE_1962

    @Before fun setUp() { ContentStore.initFromDirectory(assets); ContentStore.applyVernacular(VernacularLanguage.ENGLISH) }
    @After fun tearDown() { ContentStore.applyVernacular(VernacularLanguage.ENGLISH) }

    private fun day(s: String) = LocalDate.parse(s)
    private inline fun <reified T> read(f: String): T = json.decodeFromString(File(assets, f).readText())

    // ---- The plan ----

    @Test fun aNovenaWaitsForADayLeftOut() {
        val nov = ContentStore.devotion("holy-face-novena")!!
        var p = CellaPlan().added("devotion:${nov.slug}", "morning")
        assertEquals(0, p.novenaDay(nov, day("2027-02-01")))
        p = p.prayedNovena(nov.slug, day("2027-02-01"), true)
        assertEquals("the same day still shows the day prayed", 0, p.novenaDay(nov, day("2027-02-01")))
        assertEquals(1, p.novenaDay(nov, day("2027-02-02")))
        assertEquals("a day left out", 1, p.novenaDay(nov, day("2027-02-04")))
        for (d in 4..11) p = p.prayedNovena(nov.slug, day("2027-02-%02d".format(d)), true)
        assertEquals(8, p.novenaDay(nov, day("2027-02-11")))
        assertNull("finished", p.novenaDay(nov, day("2027-02-12")))
        assertTrue(CellaDay.items(day("2027-02-12"), p, PrayerRule(), null, rite).none { it.id.startsWith("devotion:") })
        p = p.removed("devotion:${nov.slug}").added("devotion:${nov.slug}", "evening")
        assertEquals("begun again", 0, p.novenaDay(nov, day("2027-02-12")))
        assertTrue(p.prayedNovena(nov.slug, day("2027-02-12"), true).prayedNovena(nov.slug, day("2027-02-12"), false).novenas[nov.slug]!!.isEmpty())
    }

    @Test fun followingAnOrderBringsItsPracticesAndOnlyIts() {
        val c = ContentStore.spirituality("carmelite")!!
        val b = ContentStore.spirituality("benedictine")!!
        var p = CellaPlan().added("open:rosary", "evening").following(c)
        assertEquals(c.practices.size + 1, p.items.size)
        p = p.following(b)
        assertTrue(p.items.none { it.id.startsWith("practice:carmelite") })
        assertEquals(b.practices.size + 1, p.items.size)
        assertEquals(listOf("open:rosary"), p.following(null).items.map { it.id })
        assertEquals(p, json.decodeFromString<CellaPlan>(Json.encodeToString(CellaPlan.serializer(), p)))
    }

    @Test fun switchesHideTheirRows() {
        val d = day("2027-01-10")
        val rule = PrayerRule(morning = listOf("morning", "office-laudes"))
        fun ids(p: CellaPlan) = CellaDay.items(d, p, rule, "therese", rite).map { it.id }
        val all = ids(CellaPlan())
        assertEquals(listOf("prayer:morning", "prayer:office-laudes", "saint:therese", "reading:daily", "reading:saint", "reading:year", "reading:imitation"), all)
        assertTrue("reading:psalm" in ids(CellaPlan().switched(CellaPlan.PSALM, true)))
        assertTrue("reading:homily" in ids(CellaPlan().switched(CellaPlan.HOMILY, true)))
        assertFalse("reading:imitation" in ids(CellaPlan().switched(CellaPlan.IMITATION, false)))
        assertFalse(ids(CellaPlan().switched(CellaPlan.DEVOTIONS, false)).any { it.startsWith("prayer:") })
    }

    // ---- The texts ----

    @Test fun everyRowOfEveryDayHasPages() {
        var p = CellaPlan(off = emptyList())
        for (s in ContentStore.spiritualities) for (x in s.devotions) p = p.added(x.id, x.at)
        for (d in ContentStore.devotions) p = p.added("devotion:${d.slug}", d.at)
        val homilies = mutableListOf<LocalDate>()
        var date = day("2027-01-01")
        while (date.year == 2027) {
            val items = CellaDay.items(date, p, PrayerRule(), null, rite)
            for (i in items) {
                val pages = CellaPages.of(listOf(i), date, p, rite)
                assertTrue("$date ${i.id}", pages.isNotEmpty() && pages.all { it.title.isNotBlank() && it.blocks.isNotEmpty() })
                assertTrue("$date ${i.id} title", i.title.isNotBlank())
            }
            for (r in listOf("reading:daily", "reading:saint", "reading:year", "reading:imitation", "reading:psalm")) {
                assertTrue("$date $r", items.any { it.id == r } || (r == "reading:year"))
            }
            if (items.any { it.id == "reading:homily" }) homilies += date
            date = date.plusDays(1)
        }
        assertTrue("every Sunday has a homily", generateSequence(day("2027-01-03")) { it.plusWeeks(1) }.takeWhile { it.year == 2027 }
            .filter { it.monthValue != 3 || it.dayOfMonth != 28 }.all { it in homilies })
    }

    @Test fun everyReferenceOfTheMissalIsFoundInTheBible() {
        val refs = (read<Map<String, MissalProperEntry>>("missal_tempora.json").values + read<Map<String, MissalProperEntry>>("missal_sanctoral.json").values)
            .flatMap { listOfNotNull(it.lectio?.ref, it.evangelium?.ref) }.filter { it.isNotBlank() } + DailyPsalm.verses.map { it.ref }
        assertTrue(refs.size > 600)
        val bad = refs.distinct().filter { r ->
            val b = Library.parse(r) ?: return@filter true
            val verses = Library.book(b.book)!!.lat[b.chapter - 1].size
            (b.verse ?: 1) > verses || (b.lastVerse ?: 1) > verses
        }
        // The Easter Vigil lists its lessons in one line; Neh 8 and the like are whole.
        assertEquals(emptyList<String>(), bad)
        assertEquals("St. Luke 21:25-33", CellaDay.displayRef("Luc 21:25-33", false))
        assertEquals("3 Kings 19:3-8", CellaDay.displayRef("3 Reg 19:3-8", false))
        assertEquals(BibleRef("JUD", 1, 17, 21), Library.parse("Jud 1:17-21"))
        assertEquals(BibleRef("SIR", 45, 1, 6), Library.parse("Eccli 45:1-6"))
    }

    @Test fun theWholeBibleIsThere() {
        assertEquals(73, Library.bible.size)
        for (b in Library.bible) {
            val t = Library.book(b.id)!!
            assertEquals(b.id, b.chapters, t.lat.size)
            assertEquals(b.id, t.lat.map { it.size }, t.eng.map { it.size })
        }
        assertEquals(150, Library.info("PSA")!!.chapters)
        assertEquals("Blessed are the poor in spirit: for theirs is the kingdom of heaven.", Library.book("MAT")!!.eng[4][2])
    }

    @Test fun theLibraryIsInTheReadersLanguage() {
        val latin = Library.book("MAT")!!.lat
        val year = Library.year
        val seen = VernacularLanguage.entries.map { l ->
            ContentStore.applyVernacular(l)
            assertEquals(latin, Library.book("MAT")!!.lat)
            assertEquals(year.map { it.id to it.key }, Library.year.map { it.id to it.key })
            val quote = DailyQuote.of(DailyQuote.Choice.IMITATION, "", day("2027-02-08"), rite)!!
            assertFalse("a speaker's name is not the quote: ${quote.eng}", quote.eng.startsWith("_"))
            val c = Library.imitation.books[2].chapters[0]
            listOf(Library.book("MAT")!!.eng[4][2], c.eng, c.e[1], Library.year[0].title, Library.yearText(Library.year[0])[1], quote.eng,
                DailyQuote.of(DailyQuote.Choice.GOSPEL, "", day("2027-02-08"), rite)!!.eng)
        }
        for (i in seen[0].indices) assertEquals("text $i: ${seen.map { it[i] }}", 3, seen.map { it[i] }.toSet().size)
        assertEquals("Bienheureux les pauvres en esprit, car le royaume des Cieux est à eux.", seen[2][0])
    }

    @Test fun everyLinkOfTheOrdersOpens() {
        val links = ContentStore.spiritualities.flatMap { s -> s.devotions.map { it.id } + s.practices.mapNotNull { it.link } + s.reading.map { it.link } + s.saints.map { "saint:$it" } }
        for (l in links) {
            val rest = l.substringAfter(":")
            when (l.substringBefore(":")) {
                "bible" -> assertNotNull(l, rest.split(":").let { Library.book(it[0])?.lat?.getOrNull(it[1].toInt() - 1) })
                "imitation" -> assertNotNull(l, rest.split("-").map { it.toInt() }.let { Library.imitation.books.getOrNull(it[0] - 1)?.chapters?.getOrNull(it[1] - 1) })
                "devotion" -> assertNotNull(l, ContentStore.devotion(rest))
                "open" -> assertNotNull(l, CellaDay.openTitle(rest))
                "saint" -> assertNotNull(l, ContentStore.saint(rest))
                "reference" -> assertNotNull(l, ContentStore.referenceEntry(rest))
                "prayer" -> assertTrue(l, if (rest.startsWith("office-")) ContentStore.hour(rest.removePrefix("office-")) != null else LinkTarget.parse(l) != null && ContentStore.prayer(rest) != null)
                else -> throw AssertionError(l)
            }
        }
    }

    // ---- The Liturgical Year ----

    @Test fun guerangerFollowsTheSeasons() {
        fun first(s: String) = GuerangerYear.chapters(day(s), Library.year).firstOrNull()?.key
        assertEquals("sun:advent:1", first("2026-11-29"))
        assertEquals("feast:christmas", first("2026-12-25"))
        assertEquals("feast:epiphany", first("2027-01-06"))
        assertEquals("feast:septuagesima", first("2027-01-24"))
        assertEquals("feast:ash-wednesday", first("2027-02-10"))
        assertEquals("wd:ash:thu", first("2027-02-11"))
        assertEquals("sun:lent:1", first("2027-02-14"))
        assertEquals("wd:lent:1:mon", first("2027-02-15"))
        assertEquals("sun:lent:5", first("2027-03-14"))
        assertEquals("feast:palm-sunday", first("2027-03-21"))
        assertEquals("feast:good-friday", first("2027-03-26"))
        assertEquals("feast:easter", first("2027-03-28"))
        assertEquals("feast:low-sunday", first("2027-04-04"))
        assertEquals("sun:easter:2", first("2027-04-11"))
        assertEquals("feast:ascension", first("2027-05-06"))
        assertEquals("feast:pentecost", first("2027-05-16"))
        assertEquals("feast:trinity", first("2027-05-23"))
        assertEquals("feast:corpus-christi", first("2027-05-27"))
        assertEquals("feast:sacred-heart", first("2027-06-04"))
        assertEquals("sun:pentecost:3", first("2027-06-06"))
        assertEquals("sun:pentecost:24", GuerangerYear.dayKey(day("2027-11-21")))
        // 1962's Mass of 14 November 2027 is that of the VI Sunday after the Epiphany
        assertEquals("sun:epiphany:6", GuerangerYear.dayKey(day("2027-11-14")))
        assertEquals("11-30", GuerangerYear.chapters(day("2027-11-30"), Library.year).last().key)
        val none = generateSequence(day("2027-01-01")) { it.plusDays(1) }.takeWhile { it.year == 2027 }
            .filter { GuerangerYear.chapters(it, Library.year).isEmpty() }.toList()
        assertTrue("days without a chapter: ${none.size} $none", none.size < 90)
        assertTrue(Library.year.all { Library.yearText(it).any(String::isNotBlank) })
    }

    @Test fun adventOpensOnTheFourthSundayBeforeChristmas() {
        for ((y, d) in listOf(2022 to 27, 2026 to 29, 2027 to 28, 2033 to 27)) assertEquals(LocalDate.of(y, 11, d), Computus.firstSundayOfAdvent(y))
        assertEquals(LocalDate.of(2028, 12, 3), Computus.firstSundayOfAdvent(2028))
        for (y in 2024..2050) assertEquals("adv1-0", ContentStore.ordoForDate(Computus.firstSundayOfAdvent(y), rite)!!.winnerKey)
        // The Ember days of 2033 have their own Masses.
        assertEquals("adv3-3", ContentStore.ordoForDate(day("2033-12-14"), rite)!!.winnerKey)
    }

    // ---- The home quote ----

    @Test fun everyChoiceOfQuoteHasWordsEveryDay() {
        for (lang in listOf(VernacularLanguage.ENGLISH, VernacularLanguage.FRENCH)) {
            ContentStore.applyVernacular(lang)
            var d = day("2027-01-01")
            while (d.year == 2027) {
                for (c in DailyQuote.Choice.entries) {
                    val q = DailyQuote.of(c, "Fiat", d, rite)
                    if (c == DailyQuote.Choice.NONE) { assertNull(q); continue }
                    assertNotNull("$d $c", q); assertTrue("$d $c", (q!!.eng + q.lat).isNotBlank())
                }
                d = d.plusDays(1)
            }
        }
        assertNull(DailyQuote.of(DailyQuote.Choice.OWN, "  ", day("2027-01-01"), rite))
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
        assertEquals("Heaven and earth shall pass away, but my words shall not pass away.", DailyQuote.of(DailyQuote.Choice.GOSPEL, "", day("2026-11-29"), rite)!!.eng)
    }

    // ---- Languages ----

    @Test fun theOtherLanguagesHaveTheSameSteps() {
        val en = read<List<Devotion>>("devotions.json")
        val orders = read<List<Spirituality>>("spiritualities.json")
        for (l in listOf("es", "fr")) {
            val t = read<List<Devotion>>("devotions_$l.json")
            assertEquals(l, en.map { d -> Triple(d.slug, d.kind, d.days.map { day -> day.steps.map { s -> Triple(s.times, s.n in listOf("I", "II", "III"), s.lines.map { it.lat }) } }) },
                t.map { d -> Triple(d.slug, d.kind, d.days.map { day -> day.steps.map { s -> Triple(s.times, s.n in listOf("I", "II", "III"), s.lines.map { it.lat }) } }) })
            val o = read<List<Spirituality>>("spiritualities_$l.json")
            assertEquals(l, orders.map { s -> listOf(s.id, s.devotions, s.practices.map { Triple(it.id, it.at, it.link) }, s.saints, s.reading.map { it.link }, s.feasts.map { it.md }) },
                o.map { s -> listOf(s.id, s.devotions, s.practices.map { Triple(it.id, it.at, it.link) }, s.saints, s.reading.map { it.link }, s.feasts.map { it.md }) })
        }
    }
}
