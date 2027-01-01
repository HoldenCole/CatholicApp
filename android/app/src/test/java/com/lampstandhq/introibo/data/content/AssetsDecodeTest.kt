package com.lampstandhq.introibo.data.content

import com.lampstandhq.introibo.data.model.BibleBook
import com.lampstandhq.introibo.data.model.BibleBookInfo
import com.lampstandhq.introibo.data.model.ConfessionGuide
import com.lampstandhq.introibo.data.model.Devotion
import com.lampstandhq.introibo.data.model.Imitation
import com.lampstandhq.introibo.data.model.ImitationTranslation
import com.lampstandhq.introibo.data.model.Spirituality
import com.lampstandhq.introibo.data.model.YearChapter
import com.lampstandhq.introibo.data.model.MartyrologyData
import com.lampstandhq.introibo.data.model.ExamenEntry
import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.data.model.MarianAntiphonData
import com.lampstandhq.introibo.data.model.MassProper
import com.lampstandhq.introibo.data.model.MissalProperEntry
import com.lampstandhq.introibo.data.model.MissalSection
import com.lampstandhq.introibo.data.model.MysterySetData
import com.lampstandhq.introibo.data.model.OrdoEntry
import com.lampstandhq.introibo.data.model.Prayer
import com.lampstandhq.introibo.data.model.ReferenceEntry
import com.lampstandhq.introibo.data.model.RosaryPrayer
import com.lampstandhq.introibo.data.model.Saint
import com.lampstandhq.introibo.data.model.Station
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Decodes EVERY bundled JSON asset with the exact Json configuration and
 * target types ContentStore uses.
 *
 * ContentStore.load() swallows decode exceptions and returns null, so a
 * malformed asset does not crash the app — it silently empties a feature.
 * That happened twice with import-metadata keys (`officium`/`rank`) written
 * into the Office propers maps by import_do.py (see 2aab98a and
 * scripts/strip_propers_metadata.py). This test turns that silent failure
 * into a red build.
 */
class AssetsDecodeTest {

    // Spanish-overlay schemas, mirroring ContentStore's private decode types.
    @kotlinx.serialization.Serializable
    data class PrayerEsEntry(
        val title_es: String,
        val note_es: String? = null,
        val lines_es: List<String>,
    )

    @kotlinx.serialization.Serializable
    data class MarianEsEntry(val title_es: String, val body_es: String)

    @kotlinx.serialization.Serializable
    data class HourEsEntry(val name_es: String, val time_es: String, val intro_es: String)

    @kotlinx.serialization.Serializable
    data class MissalLineEsEntry(val eng_es: String, val rubric_es: String? = null)

    @kotlinx.serialization.Serializable
    data class MissalSectionEsEntry(
        val english_es: String? = null,
        val body_es: List<MissalLineEsEntry>,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val assetsDir: File by lazy {
        // Unit-test working dir is the module dir (android/app); fall back a
        // level in case the runner starts at the project root.
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }
            .firstOrNull { it.isDirectory }
            ?: error("cannot locate src/main/assets from ${File(".").absolutePath}")
    }

    private inline fun <reified T> decode(name: String): T {
        val f = File(assetsDir, name)
        assertTrue("$name missing from assets", f.isFile)
        return try {
            json.decodeFromString<T>(f.readText())
        } catch (e: Exception) {
            fail("$name failed to decode as ${T::class.simpleName}: ${e.message?.take(300)}")
            throw AssertionError() // unreachable
        }
    }

    @Test
    fun everyAssetDecodesWithContentStoreTypes() {
        val covered = mutableSetOf<String>()
        fun <T> check(name: String, body: () -> T, nonEmpty: (T) -> Boolean) {
            covered += name
            val v = body()
            assertTrue("$name decoded but is EMPTY — silent data loss", nonEmpty(v))
        }

        check("prayers.json", { decode<List<Prayer>>("prayers.json") }) { it.isNotEmpty() }
        check("reference.json", { decode<List<ReferenceEntry>>("reference.json") }) { it.isNotEmpty() }
        check("saints.json", { decode<List<Saint>>("saints.json") }) { it.isNotEmpty() }
        check("schola.json", { decode<com.lampstandhq.introibo.data.model.ScholaCourse>("schola.json") }) { it.lessons.size == 16 }
        for (name in listOf("schola_es.json", "schola_fr.json")) {
            check(name, { decode<com.lampstandhq.introibo.data.model.ScholaCourse>(name) }) { it.lessons.size == 16 }
        }
        check("missal.json", { decode<List<MissalSection>>("missal.json") }) { it.isNotEmpty() }
        check("mysteries.json", { decode<List<MysterySetData>>("mysteries.json") }) { it.isNotEmpty() }
        check("rosary_prayers.json", { decode<List<RosaryPrayer>>("rosary_prayers.json") }) { it.isNotEmpty() }
        check("stations.json", { decode<List<Station>>("stations.json") }) { it.isNotEmpty() }
        check("hours.json", { decode<List<Hour>>("hours.json") }) { it.isNotEmpty() }
        check("marian_antiphons.json", { decode<List<MarianAntiphonData>>("marian_antiphons.json") }) { it.isNotEmpty() }
        check("martyrology.json", { decode<MartyrologyData>("martyrology.json") }) { it.days.size == 366 && it.mobile.isNotEmpty() }
        check("confession_examen.json", { decode<List<ExamenEntry>>("confession_examen.json") }) { it.isNotEmpty() }
        check("confession_guides.json", { decode<List<ConfessionGuide>>("confession_guides.json") }) { it.isNotEmpty() }
        // propers.json is intentionally [] — the bulk DO import (23bfadf) moved
        // all Mass propers into missal_tempora/missal_sanctoral; allPropers
        // derives from those. It must still DECODE, but empty is expected.
        check("propers.json", { decode<List<MassProper>>("propers.json") }) { true }
        check("missal_tempora.json", { decode<Map<String, MissalProperEntry>>("missal_tempora.json") }) { it.isNotEmpty() }
        check("missal_sanctoral.json", { decode<Map<String, MissalProperEntry>>("missal_sanctoral.json") }) { it.isNotEmpty() }
        check("sanctoral_propers.json", { decode<Map<String, Map<String, Hour.Part>>>("sanctoral_propers.json") }) { it.isNotEmpty() }
        check("commune_office.json", { decode<Map<String, Map<String, Hour.Part>>>("commune_office.json") }) { it.isNotEmpty() }
        check("saint_commune.json", { decode<Map<String, String>>("saint_commune.json") }) { it.isNotEmpty() }
        check("saint_office_inherit.json", { decode<Map<String, String>>("saint_office_inherit.json") }) { it.isNotEmpty() }
        check("ordo.json", { decode<Map<String, OrdoEntry>>("ordo.json") }) { it.isNotEmpty() }
        check("ordo_1955.json", { decode<Map<String, OrdoEntry>>("ordo_1955.json") }) { it.isNotEmpty() }
        check("ordo_pre1955.json", { decode<Map<String, OrdoEntry>>("ordo_pre1955.json") }) { it.isNotEmpty() }
        check("office_texts_es.json", { decode<Map<String, String>>("office_texts_es.json") }) { it.isNotEmpty() }
        check("office_texts_en.json", { decode<Map<String, String>>("office_texts_en.json") }) { it.isNotEmpty() }
        check("office_names_es.json", { decode<Map<String, String>>("office_names_es.json") }) { it.isNotEmpty() }
        check("office_conclusions.json", { decode<OfficeConclusions>("office_conclusions.json") }) { it.collects.size > 400 }
        check("office_doxologies.json", { decode<OfficeDoxologies>("office_doxologies.json") }) {
            it.starred.size > 40 && it.doxologies.keys.containsAll(listOf("Nat", "Epi", "Pasch", "Asc", "Pent", "Corp", "Heart"))
        }
        val lessons = decode<OfficeLessons>("office_lessons.json")
        check("office_lessons.json", { lessons }) { l ->
            l.texts.size > 4000 && l.days.keys == setOf("1962", "1955", "pre1955") && l.days.values.all { it.size >= 2557 }
        }
        // DO's Spanish (or the hand fixes) for every lesson text, index for index.
        check("office_lessons_es.json", { decode<List<String?>>("office_lessons_es.json") }) {
            it.size == lessons.texts.size && it.none { s -> s.isNullOrBlank() }
        }
        // The French overlay (scripts/import_french.py, build_office_spanish.py --lang fr):
        // the same shapes as the Spanish files, a lesson DO has no French for left null.
        check("office_lessons_fr.json", { decode<List<String?>>("office_lessons_fr.json") }) {
            it.size == lessons.texts.size && it.count { s -> !s.isNullOrBlank() } > 4600
        }
        check("office_texts_fr.json", { decode<Map<String, String>>("office_texts_fr.json") }) { it.size > 9000 }
        // The 1963 Monastic Breviary as DO prints it (build_office_monastic.py): every date
        // of the table has its eight hours, every part and hour index points inside the
        // tables, and the Spanish and French columns run index for index with the texts.
        val monastic = decode<MonasticOffice.Bundle>("office_monastic.json")
        check("office_monastic.json", { monastic }) { m ->
            // every day from late November 2026 to the end of 2030 (the end of the Roman tables)
            m.days.keys.minOrNull()!! <= "2026-11-30" && m.days.keys.maxOrNull() == "2030-12-31" && m.days.keys.sorted().let { d ->
                java.time.LocalDate.parse(d.first()).plusDays((d.size - 1).toLong()) == java.time.LocalDate.parse(d.last())
            } &&
                m.days.values.all { row -> row.size == 8 && row.all { it in m.hours.indices } } &&
                m.hours.all { h -> h.isNotEmpty() && h.all { it in m.parts.indices } } &&
                m.parts.all { p -> listOfNotNull(p.l, p.x, p.r, p.ti, p.f).plus(p.v.orEmpty()).all { it in m.texts.indices } }
        }
        check("office_monastic_es.json", { decode<List<String?>>("office_monastic_es.json") }) {
            it.size == monastic.texts.size
        }
        check("office_monastic_fr.json", { decode<List<String?>>("office_monastic_fr.json") }) {
            it.size == monastic.texts.size
        }
        // The Office of the Dead as DO prints it in each book (build_office_dead.py): Vespers,
        // Matins and Lauds for every book, the 1955 nocturn of each weekday, every index inside
        // the tables, and the Spanish and French columns index for index with the texts.
        val dead = decode<DeadOffice.Bundle>("office_dead.json")
        check("office_dead.json", { dead }) { d ->
            d.books.keys == DeadOffice.BOOKS.toSet() &&
                d.books.values.all { row -> row.size == 3 && row.all { it in d.hours.indices } } &&
                d.nocturns.values.all { row -> row.size == 3 && row.all { it in d.hours.indices } } &&
                d.hours.all { h -> h.isNotEmpty() && h.all { it in d.parts.indices } } &&
                d.parts.all { p -> listOfNotNull(p.l, p.x, p.r, p.ti, p.f).plus(p.v.orEmpty()).all { it in d.texts.indices } }
        }
        check("office_dead_es.json", { decode<List<String?>>("office_dead_es.json") }) { it.size == dead.texts.size }
        check("office_dead_fr.json", { decode<List<String?>>("office_dead_fr.json") }) { it.size == dead.texts.size }
        // All Souls as DO prints it (build_office_allsouls.py): every book has its day each year,
        // every index inside the tables, the columns index for index with the texts.
        val souls = decode<AllSoulsOffice.Bundle>("office_allsouls.json")
        check("office_allsouls.json", { souls }) { a ->
            a.days.keys == DeadOffice.BOOKS.toSet() &&
                a.days.values.all { byDate -> byDate.size >= 11 && byDate.values.all { row -> row.isNotEmpty() && row.values.all { it in a.hours.indices } } } &&
                a.hours.all { h -> h.isNotEmpty() && h.all { it in a.parts.indices } } &&
                a.parts.all { p -> listOfNotNull(p.l, p.x, p.r, p.ti, p.f).plus(p.v.orEmpty()).all { it in a.texts.indices } }
        }
        check("office_allsouls_es.json", { decode<List<String?>>("office_allsouls_es.json") }) { it.size == souls.texts.size }
        check("office_allsouls_fr.json", { decode<List<String?>>("office_allsouls_fr.json") }) { it.size == souls.texts.size }
        check("ui_strings_fr.json", { decode<Map<String, String>>("ui_strings_fr.json") }) { it.size > 700 }
        check("office_names_fr.json", { decode<Map<String, String>>("office_names_fr.json") }) { it.isNotEmpty() }
        check("ordo_names_fr.json", { decode<Map<String, String>>("ordo_names_fr.json") }) { it.size > 900 }
        check("psalter_fr.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("psalter_fr.json") }) { it.size > 150 }
        val seconds = decode<com.lampstandhq.introibo.data.model.MassCommemorations>("mass_commemorations.json")
        check("mass_commemorations.json", { seconds }) { it.prayers.size > 400 && it.days.size == 3 }
        for (code in listOf("es", "fr")) check("mass_commemorations_$code.json", {
            decode<com.lampstandhq.introibo.data.model.MassCommemorationsES>("mass_commemorations_$code.json")
        }) { it.prayers.keys == seconds.prayers.keys }
        check("missal_propers_fr.json", { decode<Map<String, Map<String, String>>>("missal_propers_fr.json") }) { it.size > 500 }
        check("missal_readings_fr.json", { decode<Map<String, Map<String, String>>>("missal_readings_fr.json") }) { it.size > 500 }
        val ceremonies = decode<com.lampstandhq.introibo.data.model.Ceremonies>("ceremonies.json")
        check("ceremonies.json", { ceremonies }) { it.sections.isNotEmpty() && it.plan.size == 3 }
        for (code in listOf("es", "fr")) check("ceremonies_$code.json", {
            decode<Map<String, kotlinx.serialization.json.JsonObject>>("ceremonies_$code.json")
        }) { it.keys == ceremonies.sections.map { s -> s.slug }.toSet() }
        check("missal_fr.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("missal_fr.json") }) {
            it.keys == decode<List<com.lampstandhq.introibo.data.model.MissalSection>>("missal.json").map { s -> s.slug }.toSet()
        }
        check("canon_variants_fr.json", { decode<Map<String, Map<String, Map<String, String>>>>("canon_variants_fr.json") }) { it.isNotEmpty() }
        for (name in listOf("hours_parts_fr.json", "reference_fr.json", "saints_fr.json", "martyrology_fr.json", "prayers_fr.json", "rosary_prayers_fr.json", "mysteries_fr.json", "stations_fr.json", "confession_examen_fr.json",
            "confession_guides_fr.json", "daily_psalm_fr.json", "hours_fr.json")) {
            check(name, { decode<Map<String, kotlinx.serialization.json.JsonObject>>(name) }) { it.isNotEmpty() }
        }
        check("marian_antiphons_fr.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("marian_antiphons_fr.json") }) { it.size == 4 }
        // Divinum Officium's rubrics data (scripts/office_qa/build_office_psalterium.py).
        check("office_rules.json", { decode<Map<String, Map<String, OfficeRule>>>("office_rules.json") }) { it.keys.containsAll(listOf("1962", "1955", "pre1955")) && it.values.all { m -> m.isNotEmpty() } }
        check("office_psalterium.json", { decode<OfficePsalterium>("office_psalterium.json") }) { it.parts.isNotEmpty() && it.psalmi.isNotEmpty() }
        check("office_ants.json", { decode<Map<String, Map<String, List<PsalmiLine>>>>("office_ants.json") }) { it.isNotEmpty() }
        check("office_commune.json", { decode<Map<String, OfficePsalterium>>("office_commune.json") }) { it.isNotEmpty() }
        for (rite in listOf("1962", "1955", "pre1955")) {
            check("office_propers_$rite.json", { decode<Map<String, OfficePsalterium>>("office_propers_$rite.json") }) { it.isNotEmpty() }
            check("office_ordo_$rite.json", { decode<Map<String, DoOrdoDay>>("office_ordo_$rite.json") }) { it.size >= 364 && it.values.all { d -> d.l != null } }
        }
        check("ordo_names_en.json", { decode<Map<String, String>>("ordo_names_en.json") }) { it.isNotEmpty() }
        check("canon_variants.json", { decode<Map<String, Map<String, Map<String, String>>>>("canon_variants.json") }) { it.isNotEmpty() }
        check("psalter_weekly.json", { decode<Map<String, Map<String, Hour.Part>>>("psalter_weekly.json") }) { it.isNotEmpty() }
        check("hymns_seasonal.json", { decode<Map<String, Map<String, Hour.Part>>>("hymns_seasonal.json") }) { it.isNotEmpty() }
        check("temporal_propers.json", { decode<Map<String, Map<String, Hour.Part>>>("temporal_propers.json") }) { it.isNotEmpty() }
        check("psalter.json", { decode<Map<String, Map<String, List<String>>>>("psalter.json") }) { it.isNotEmpty() }
        // Spanish vernacular overlay (ContentStore.applyVernacular).
        check("prayers_es.json", { decode<Map<String, PrayerEsEntry>>("prayers_es.json") }) { it.isNotEmpty() }
        check("marian_antiphons_es.json", { decode<Map<String, MarianEsEntry>>("marian_antiphons_es.json") }) { it.isNotEmpty() }
        check("hours_es.json", { decode<Map<String, HourEsEntry>>("hours_es.json") }) { it.isNotEmpty() }
        check("missal_es.json", { decode<Map<String, MissalSectionEsEntry>>("missal_es.json") }) { it.isNotEmpty() }
        check("canon_variants_es.json", { decode<Map<String, Map<String, Map<String, String>>>>("canon_variants_es.json") }) { it.isNotEmpty() }
        check("ordo_names_es.json", { decode<Map<String, String>>("ordo_names_es.json") }) { it.isNotEmpty() }
        check("ui_strings_es.json", { decode<Map<String, String>>("ui_strings_es.json") }) { it.isNotEmpty() }
        check("missal_propers_es.json", { decode<Map<String, Map<String, String>>>("missal_propers_es.json") }) { it.isNotEmpty() }
        check("missal_readings_es.json", { decode<Map<String, Map<String, String>>>("missal_readings_es.json") }) { it.isNotEmpty() }
        check("stations_es.json", { decode<Map<String, Map<String, String>>>("stations_es.json") }) { it.size == 14 }
        check("saints_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("saints_es.json") }) { it.size == 11 }
        check("reference_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("reference_es.json") }) { it.size == 42 }
        check("psalter_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("psalter_es.json") }) { it.isNotEmpty() }
        check("psalter_weekly_es.json", { decode<Map<String, Map<String, List<String?>>>>("psalter_weekly_es.json") }) { it.isNotEmpty() }
        check("psalter_weekly_parts_es.json", { decode<Map<String, Map<String, String>>>("psalter_weekly_parts_es.json") }) { it.size == 6 }
        check("hours_parts_es.json", { decode<Map<String, Map<String, kotlinx.serialization.json.JsonObject>>>("hours_parts_es.json") }) { it.isNotEmpty() }
        check("commune_office_es.json", { decode<Map<String, Map<String, kotlinx.serialization.json.JsonObject>>>("commune_office_es.json") }) { it.isNotEmpty() }
        check("temporal_propers_es.json", { decode<Map<String, Map<String, kotlinx.serialization.json.JsonObject>>>("temporal_propers_es.json") }) { it.isNotEmpty() }
        check("hymns_seasonal_es.json", { decode<Map<String, Map<String, kotlinx.serialization.json.JsonObject>>>("hymns_seasonal_es.json") }) { it.isNotEmpty() }
        check("sanctoral_propers_es.json", { decode<Map<String, Map<String, kotlinx.serialization.json.JsonObject>>>("sanctoral_propers_es.json") }) { it.isNotEmpty() }
        check("mysteries_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("mysteries_es.json") }) { it.size == 3 }
        check("rosary_prayers_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("rosary_prayers_es.json") }) { it.size == 7 }
        check("martyrology_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("martyrology_es.json") }) { it["days"]?.size == 366 && it["mobile"]?.isNotEmpty() == true }
        check("daily_psalm_es.json", { decode<Map<String, Map<String, String>>>("daily_psalm_es.json") }) { it.size == 44 && it.values.all { v -> !v["english_es"].isNullOrBlank() } }
        check("confession_examen_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("confession_examen_es.json") }) { it.size == 10 }
        check("confession_guides_es.json", { decode<Map<String, kotlinx.serialization.json.JsonObject>>("confession_guides_es.json") }) { it.size == 2 }

        // The Cella tab and its library (scripts/library): a novena has nine days, every
        // school of spirituality links to its own devotions, and every book of the Bible has
        // the chapters its index gives, verse for verse in Latin, English, Spanish and French.
        for (l in listOf("", "_es", "_fr")) {
            check("devotions$l.json", { decode<List<Devotion>>("devotions$l.json") }) { d ->
                d.isNotEmpty() && d.all { it.days.size == (if (it.isNovena) 9 else 1) && it.days.all { day -> day.steps.isNotEmpty() } }
            }
            check("spiritualities$l.json", { decode<List<Spirituality>>("spiritualities$l.json") }) { it.size == 6 && it.all { s -> s.practices.isNotEmpty() } }
        }
        val bible = decode<List<BibleBookInfo>>("bible_index.json")
        check("bible_index.json", { bible }) { it.size == 73 && it.count { b -> b.nt } == 27 }
        for (b in bible) check("bible_${b.id.lowercase()}.json", { decode<BibleBook>("bible_${b.id.lowercase()}.json") }) {
            it.lat.size == b.chapters && it.lat.map { c -> c.size } == it.eng.map { c -> c.size } && it.lat.all { c -> c.isNotEmpty() }
        }
        for (l in listOf("_es", "_fr")) for (b in bible) {
            val name = "bible_${b.id.lowercase()}"
            check("$name$l.json", { decode<List<List<String>>>("$name$l.json") }) {
                it.map { c -> c.size } == decode<BibleBook>("$name.json").lat.map { c -> c.size } && it.all { c -> c.none(String::isBlank) }
            }
        }
        val chapters = listOf(25, 12, 59, 18)
        check("imitation.json", { decode<Imitation>("imitation.json") }) {
            it.books.map { b -> b.chapters.size } == chapters && it.books.all { b -> b.chapters.all { c -> c.e.isNotEmpty() && c.l.isNotEmpty() } }
        }
        for (l in listOf("_es", "_fr")) check("imitation$l.json", { decode<List<ImitationTranslation>>("imitation$l.json") }) {
            it.map { b -> b.chapters.size } == chapters && it.all { b -> b.chapters.all { c -> c.title.isNotBlank() && c.text.isNotEmpty() } }
        }
        val year = decode<List<YearChapter>>("gueranger_index.json")
        check("gueranger_index.json", { year }) { it.size == 350 && it.map { c -> c.vol }.toSet().size == 15 && it.none { c -> listOf(c.title, c.es, c.fr, c.volTitle, c.volEs, c.volFr).any(String::isBlank) } }
        for ((vol, chapters) in year.groupBy { it.vol }) {
            val name = "gueranger_%02d.json".format(vol)
            check(name, { decode<Map<String, List<String>>>(name) }) { text -> chapters.all { !text["${it.id}"].isNullOrEmpty() } }
            // The translations have every paragraph, and leave out the same passages.
            val shape = decode<Map<String, List<String>>>(name).mapValues { it.value.map(String::isEmpty) }
            for (l in listOf("_es", "_fr")) {
                val translated = name.replace(".json", "$l.json")
                check(translated, { decode<Map<String, List<String>>>(translated) }) { text -> text.mapValues { it.value.map(String::isEmpty) } == shape }
            }
        }

        // Any asset shipped but not covered above would dodge this net —
        // force the list to stay in sync with the assets directory.
        val shipped = assetsDir.listFiles { f -> f.name.endsWith(".json") }!!.map { it.name }.toSet()
        val uncovered = shipped - covered
        assertTrue("assets not covered by this test: $uncovered", uncovered.isEmpty())
    }

    /** The Office propers maps must never contain scalar import metadata. */
    @Test
    fun propersMapsCarryNoScalarMetadata() {
        for (name in listOf("temporal_propers.json", "sanctoral_propers.json")) {
            val root = json.parseToJsonElement(File(assetsDir, name).readText())
            root.let { el ->
                val obj = el as kotlinx.serialization.json.JsonObject
                for ((day, entry) in obj) {
                    val e = entry as? kotlinx.serialization.json.JsonObject ?: continue
                    for ((k, v) in e) {
                        assertTrue(
                            "$name[$day].$k is a scalar (${v::class.simpleName}) — " +
                                "run scripts/strip_propers_metadata.py after re-importing",
                            v is kotlinx.serialization.json.JsonObject,
                        )
                    }
                }
            }
        }
    }
}
