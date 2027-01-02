package com.lampstandhq.introibo.data.content

import android.content.Context
import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.liturgical.LiturgicalSeason
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import com.lampstandhq.introibo.data.model.Ceremonies
import com.lampstandhq.introibo.data.model.ConfessionGuide
import com.lampstandhq.introibo.data.model.ScholaCourse
import com.lampstandhq.introibo.data.model.ExamenEntry
import com.lampstandhq.introibo.data.model.Hour
import com.lampstandhq.introibo.data.model.MarianAntiphonData
import com.lampstandhq.introibo.data.model.MartyrologyData
import com.lampstandhq.introibo.data.model.MassCommemorations
import com.lampstandhq.introibo.data.model.MassCommemorationsES
import com.lampstandhq.introibo.data.model.MassProper
import com.lampstandhq.introibo.data.model.MissalProperEntry
import com.lampstandhq.introibo.data.model.MissalSection
import com.lampstandhq.introibo.data.model.OrdoEntry
import com.lampstandhq.introibo.data.model.MysterySetData
import com.lampstandhq.introibo.data.model.Prayer
import com.lampstandhq.introibo.data.model.ProperText
import com.lampstandhq.introibo.data.model.ReferenceEntry
import com.lampstandhq.introibo.data.model.RosaryPrayer
import com.lampstandhq.introibo.data.model.Saint
import com.lampstandhq.introibo.data.model.Station
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Loads bundled JSON content from Android assets and keeps it in memory.
 * Port of Introibo/Data/ContentStore.swift.
 *
 * Call [init] once with an application [Context] (typically in Application.onCreate)
 * before accessing any collections.
 */
object ContentStore {

    // Lazy-init JSON parser -- lenient so trailing commas / unknown keys
    // in the asset files don't crash the app.
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private lateinit var appContext: Context

    // JVM test seam: when set, load() reads the SAME asset files from this
    // directory instead of Android assets, so unit tests can run the real
    // office pipeline (hourForDate and everything under it) without a
    // Context. Never used by the app.
    private var fileRoot: java.io.File? = null
    private var filesInitialized = false

    /** Initialise from a directory of asset files (JVM tests only). */
    internal fun initFromDirectory(dir: java.io.File) {
        if (::appContext.isInitialized || filesInitialized) return
        fileRoot = dir
        filesInitialized = true
        loadAll()
    }

    var prayers: List<Prayer> = emptyList()
        private set
    var reference: List<ReferenceEntry> = emptyList()
        private set
    var saints: List<Saint> = emptyList()
        private set
    /** The Schola Latina course in the applied vernacular (schola_<lang>.json, else schola.json). */
    var schola: ScholaCourse = ScholaCourse()
        private set
    /** The devotions prayed in steps and the schools of spirituality of the Cella tab; whole files per language. */
    var devotions: List<com.lampstandhq.introibo.data.model.Devotion> = emptyList()
        private set
    var spiritualities: List<com.lampstandhq.introibo.data.model.Spirituality> = emptyList()
        private set
    var missal: List<MissalSection> = emptyList()
        private set
    var mysterySets: List<MysterySetData> = emptyList()
        private set
    var rosaryPrayers: List<RosaryPrayer> = emptyList()
        private set
    var stations: List<Station> = emptyList()
        private set
    var hours: List<Hour> = emptyList()
        private set
    var marianAntiphons: List<MarianAntiphonData> = emptyList()
        private set
    var martyrology: MartyrologyData? = null
        private set

    /** Read the Martyrology in the second part of Prime (Settings; on by default). */
    @Volatile var primeMartyrology: Boolean = true

    /** Roman or Monastic Breviary for the Divine Office (Settings → Office). */
    @Volatile var officeForm: com.lampstandhq.introibo.storage.settings.OfficeForm =
        com.lampstandhq.introibo.storage.settings.OfficeForm.ROMAN

    /** The 1963 Monastic Breviary, as Divinum Officium prints it (MonasticOffice). */
    private val monasticOffice by lazy { MonasticOffice(::readAsset, json) }

    /** The Office of the Dead in each book, as Divinum Officium prints it (DeadOffice). */
    private val deadOffice by lazy { DeadOffice(::readAsset, json) }

    /** All Souls in each book, as Divinum Officium prints it (AllSoulsOffice). */
    private val allSoulsOffice by lazy { AllSoulsOffice(::readAsset, json) }
    var examen: List<ExamenEntry> = emptyList()
        private set
    var confessionGuides: List<ConfessionGuide> = emptyList()
        private set
    var propers: List<MassProper> = emptyList()
        private set

    // Canon variant data: { "communicantes": { "easter": { "lat": ..., "eng": ... }, ... }, "hanc_igitur": { ... } }
    private var canonVariants: Map<String, Map<String, Map<String, String>>> = emptyMap()

    private var missalTempora: Map<String, MissalProperEntry> = emptyMap()
    private var missalSanctoral: Map<String, MissalProperEntry> = emptyMap()
    internal var sanctoralPropers: Map<String, Map<String, Hour.Part>> = emptyMap()
    // Commune (common Office) parts + saint→commune map (see iOS ContentStore).
    internal var communeOffice: Map<String, Map<String, Hour.Part>> = emptyMap()
    private var saintCommune: Map<String, String> = emptyMap()
    // Feast->feast Office inheritance via `ex Sancti/MM-DD` (see iOS ContentStore).
    private var saintOfficeInherit: Map<String, String> = emptyMap()
    private var ordoData: Map<String, OrdoEntry> = emptyMap()
    private var ordoData1955: Map<String, OrdoEntry> = emptyMap()
    private var ordoDataPre1955: Map<String, OrdoEntry> = emptyMap()
    // Latin ordo `name` -> English translation (translate_ordo_names.py).
    private var ordoNamesEn: Map<String, String> = emptyMap()
    private lateinit var officeAssembler: OfficeAssembler

    /**
     * Initialise the store by loading all bundled JSON from [context]'s assets.
     * Safe to call more than once (subsequent calls are no-ops).
     */
    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        if (filesInitialized) return
        loadAll()
    }

    private fun loadAll() {
        prayers          = load("prayers.json")            ?: emptyList()
        reference        = load("reference.json")          ?: emptyList()
        saints           = load("saints.json")             ?: emptyList()
        schola           = loadWhole("schola") ?: ScholaCourse()
        devotions        = loadWhole("devotions") ?: emptyList()
        spiritualities   = loadWhole("spiritualities") ?: emptyList()
        missal           = load("missal.json")             ?: emptyList()
        mysterySets      = load("mysteries.json")          ?: emptyList()
        rosaryPrayers    = load("rosary_prayers.json")     ?: emptyList()
        stations         = load("stations.json")           ?: emptyList()
        hours            = withOfficeOfTheDead(load("hours.json") ?: emptyList())
        marianAntiphons  = load("marian_antiphons.json")   ?: emptyList()
        martyrology      = load("martyrology.json")
        examen           = load("confession_examen.json")  ?: emptyList()
        confessionGuides = load("confession_guides.json")  ?: emptyList()
        propers          = load("propers.json")            ?: emptyList()
        missalTempora    = load("missal_tempora.json")    ?: emptyMap()
        missalSanctoral  = load("missal_sanctoral.json")  ?: emptyMap()
        sanctoralPropers = load("sanctoral_propers.json") ?: emptyMap()
        communeOffice    = load("commune_office.json")    ?: emptyMap()
        saintCommune     = load("saint_commune.json")     ?: emptyMap()
        saintOfficeInherit = load("saint_office_inherit.json") ?: emptyMap()
        ordoData         = load("ordo.json")              ?: emptyMap()
        ordoData1955     = load("ordo_1955.json")         ?: emptyMap()
        ordoDataPre1955  = load("ordo_pre1955.json")      ?: emptyMap()
        ordoNamesEn      = load("ordo_names_en.json")     ?: emptyMap()
        canonVariants    = load("canon_variants.json")    ?: emptyMap()

        psalterWeeklyData = load("psalter_weekly.json") ?: emptyMap()
        hymnsSeasonalData = load("hymns_seasonal.json") ?: emptyMap()
        temporalData = load("temporal_propers.json") ?: emptyMap()
        psalterTextData = load("psalter.json") ?: emptyMap()
        officeRulesData = load("office_rules.json") ?: emptyMap()
        officePsalteriumData = load("office_psalterium.json") ?: OfficePsalterium()
        OfficeFrame.conclusions = load<OfficeConclusions>("office_conclusions.json")?.collects ?: emptyMap()
        officeAntsData = load("office_ants.json") ?: emptyMap()
        officeCommuneData = load("office_commune.json") ?: emptyMap()

        rebuildOfficeAssembler()
    }

    // Retained so the office assembler can be rebuilt when the vernacular
    // overlay changes (the maps are shared by reference, not copied).
    internal var psalterWeeklyData: Map<String, Map<String, Hour.Part>> = emptyMap()
    internal var officeRulesData: Map<String, Map<String, OfficeRule>> = emptyMap()
    /** Spanish for the Office texts Divinum Officium's rubrics assemble, keyed by
     *  the normalised Latin (spanish-translation/office_texts_es.json); empty in English. */
    private var officeTextsES: Map<String, String> = emptyMap()
    /** English for the Office texts no source of the hours carries in
     *  English (office_texts_en.json, Latin -> English; scripts/fix_english.py),
     *  applied only where a part has no English or shows its Latin. */
    private var officeTextsEN: Map<String, String>? = null
    /** The Spanish form of the propers' [Name] values (office_names_es.json). */
    private var officeNamesES: Map<String, String> = emptyMap()
    internal var officePsalteriumData: OfficePsalterium = OfficePsalterium()
    internal var officeAntsData: Map<String, Map<String, List<PsalmiLine>>> = emptyMap()
    internal var officeCommuneData: Map<String, OfficePsalterium> = emptyMap()
    private val officePropersCache = HashMap<String, Map<String, OfficePsalterium>>()
    private fun officePropers(rite: MissalRite): Map<String, OfficePsalterium> =
        officePropersCache.getOrPut(rite.rawValue) { load("office_propers_${rite.rawValue}.json") ?: emptyMap() }
    private val officeOrdoCache = HashMap<String, Map<String, DoOrdoDay>>()
    private fun officeOrdo(rite: MissalRite): Map<String, DoOrdoDay> =
        officeOrdoCache.getOrPut(rite.rawValue) { load("office_ordo_${rite.rawValue}.json") ?: emptyMap() }
    private var officeRubrics: OfficeRubrics = OfficeRubrics(emptyMap(), OfficePsalterium(), emptyMap(), emptyMap(), { emptyMap() }, { _, _ -> null }, emptyMap(), emptyMap(), emptyMap(), emptyMap())
    /** Matins' lessons and responsories as Divinum Officium prints them, per
     *  rite and date (office_lessons.json), loaded on the first Matins. */
    private var officeLessonsData: OfficeLessons? = null
    internal fun officeLessons(): OfficeLessons =
        officeLessonsData ?: (load<OfficeLessons>("office_lessons.json") ?: OfficeLessons()).also { officeLessonsData = it }
    /** The hymns whose doxology may change and the doxologies themselves (office_doxologies.json). */
    private var officeDoxologiesData: OfficeDoxologies? = null
    private fun officeDoxologies(): OfficeDoxologies =
        officeDoxologiesData ?: (load<OfficeDoxologies>("office_doxologies.json") ?: OfficeDoxologies()).also { officeDoxologiesData = it }
    /** DO's Spanish for the same texts, aligned with [OfficeLessons.texts] (null where it has none). */
    private var officeLessonsESData: List<String?>? = null
    private fun officeLessonsES(): List<String?> =
        officeLessonsESData ?: (loadOverlay<List<String?>>("office_lessons") ?: emptyList()).also { officeLessonsESData = it }
    /** The Gospel of a Mass of the Missal by its key ("pent16-0", "02-22"), its heading on the first line. */
    internal fun massGospel(key: String): ProperText? = (missalTempora[key] ?: missalSanctoral[key])?.evangelium

    /** The commemorations and other second prayers of the Mass, loaded with the first Mass shown. */
    private var massCommemorationsData: MassCommemorations? = null
    internal fun massCommemorations(): MassCommemorations = massCommemorationsData ?: run {
        val base = load<MassCommemorations>("mass_commemorations.json") ?: MassCommemorations()
        val es = if (appliedVernacular == VernacularLanguage.ENGLISH) null else loadOverlay<MassCommemorationsES>("mass_commemorations")
        if (es == null) base else base.copy(
            conclusions = base.conclusions.mapValues { (k, v) -> v.copy(eng = es.conclusions[k] ?: v.eng) },
            prayers = base.prayers.mapValues { (k, v) ->
                val t = es.prayers[k] ?: return@mapValues v
                v.copy(
                    name = v.name.copy(eng = t["name"] ?: v.name.eng),
                    oratio = v.oratio.copy(eng = t["oratio"] ?: v.oratio.eng),
                    secreta = v.secreta.copy(eng = t["secreta"] ?: v.secreta.eng),
                    postcommunio = v.postcommunio.copy(eng = t["postcommunio"] ?: v.postcommunio.eng),
                )
            },
        )
    }.also { massCommemorationsData = it }

    /** The blessings and ceremonies of certain days, loaded with the first Mass that has any. */
    private var ceremoniesData: Ceremonies? = null
    internal fun ceremonies(): Ceremonies = ceremoniesData ?: run {
        val base = load<Ceremonies>("ceremonies.json") ?: Ceremonies()
        val es = if (appliedVernacular == VernacularLanguage.ENGLISH) null else loadOverlay<Map<String, MissalSectionES>>("ceremonies")
        if (es == null) base else base.copy(sections = base.sections.map { withVernacular(it, es[it.slug]) })
    }.also { ceremoniesData = it }

    /** A section of the Mass in Spanish or French; one whose lines don't match stays English. */
    private fun withVernacular(s: MissalSection, o: MissalSectionES?): MissalSection {
        if (o == null || o.body_es.size != s.body.size) return s
        return s.copy(
            english = o.english_es ?: s.english,
            contents = if (s.contents == null) null else o.contents_es ?: s.contents,
            body = s.body.mapIndexed { i, line ->
                line.copy(
                    eng = o.body_es[i].eng_es,
                    rubric = if (line.rubric != null) o.body_es[i].rubric_es ?: line.rubric else null,
                )
            },
        )
    }
    internal var hymnsSeasonalData: Map<String, Map<String, Hour.Part>> = emptyMap()
    internal var temporalData: Map<String, Map<String, Hour.Part>> = emptyMap()
    internal var psalterTextData: Map<String, Map<String, List<String>>> = emptyMap()

    private fun rebuildOfficeAssembler() {
        officeAssembler = OfficeAssembler(
            weeklyPsalter = psalterWeeklyData,
            seasonalHymns = hymnsSeasonalData,
            temporalPropers = temporalData,
            marianAntiphons = marianAntiphons,
            psalter = psalterTextData,
            martyrology = martyrology,
        )
        officeRubrics = OfficeRubrics(
            rules = officeRulesData,
            psalterium = officePsalteriumData,
            ants = officeAntsData,
            communes = officeCommuneData,
            propersFor = { rite -> officePropers(rite) },
            ordoFor = { rite, date -> officeOrdo(rite)["%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)] },
            temporalPropers = temporalData,
            sanctoralPropers = sanctoralPropers,
            saintCommune = saintCommune,
            saintOfficeInherit = saintOfficeInherit,
        )
        wireOfficeSpanish()
    }

    // ---- Vernacular (Spanish overlay) ----

    // Overlay schemas — spanish-translation/*.json, bundled as *_es.json.
    // Each keys the source file's slug to Spanish replacements; anything
    // absent (or misaligned) keeps the English, so partial coverage is safe.
    @kotlinx.serialization.Serializable
    private data class PrayerES(
        val title_es: String,
        val note_es: String? = null,
        val lines_es: List<String>,
    )

    @kotlinx.serialization.Serializable
    private data class MartyrologyDayES(val entries_es: List<String>)

    @kotlinx.serialization.Serializable
    private data class MartyrologyES(
        val days: Map<String, MartyrologyDayES>,
        val mobile: Map<String, String>,
    )

    @kotlinx.serialization.Serializable
    private data class MarianAntiphonES(
        val title_es: String,
        val body_es: String,
        val versicle_es: String? = null,
        val collect_es: String? = null,
        val versicle_es_christmas: String? = null,
        val collect_es_christmas: String? = null,
    )

    @kotlinx.serialization.Serializable
    private data class HourES(
        val name_es: String,
        val time_es: String,
        val intro_es: String,
    )

    @kotlinx.serialization.Serializable
    private data class PsalterES(
        val lines: List<String>,
    )

    @kotlinx.serialization.Serializable
    private data class HourPartES(
        val eng: String? = null,
        val engR: String? = null,
        val v1Eng: String? = null,
        val r1Eng: String? = null,
        val v2Eng: String? = null,
        val r2Eng: String? = null,
        val antiphonEng: String? = null,
        val verses: List<String?>? = null,
    )

    @kotlinx.serialization.Serializable
    private data class MysteryES(
        val eng_es: String,
        val body_es: String,
        val fruit_es: String,
    )

    @kotlinx.serialization.Serializable
    private data class MysterySetES(
        val english_es: String,
        val mysteries: List<MysteryES>,
    )

    @kotlinx.serialization.Serializable
    private data class ExamenES(
        val commandment_es: String,
        val questions_es: List<String>,
    )
    @Serializable
    private data class GuideStepES(
        val title_es: String,
        val body_es: String,
    )
    @Serializable
    private data class GuideES(
        val title_es: String,
        val steps_es: List<GuideStepES>,
        val prayer_es: GuidePrayerES? = null,
    )
    @Serializable
    private data class GuidePrayerES(
        val label_es: String,
        val text_es: String,
        val attribution_es: String? = null,
    )
    @Serializable
    private data class DailyPsalmES(
        val english_es: String,
    )

    /** Torres Amat text for the Today screen's rotating psalm verse, keyed by ref; empty when English. */
    var dailyPsalmES: Map<String, String> = emptyMap()
        private set

    @Serializable
    private data class RosaryPrayerES(
        val eng_es: String,
        val lines_es: List<String>,
    )

    @kotlinx.serialization.Serializable
    private data class ReferenceES(
        val title_es: String,
        val summary_es: String,
        val history_es: String? = null,
        val practice_es: String? = null,
        val notes_es: String? = null,
        val scripture_eng_es: String? = null,
    )

    @kotlinx.serialization.Serializable
    private data class SaintES(
        val name_es: String,
        val title_es: String,
        val quote_es: String,
        val penance_es: String? = null,
        val sections_es: List<SectionES>,
        val prayers_es: List<SaintPrayerES>? = null,
    ) {
        @kotlinx.serialization.Serializable
        data class SectionES(
            val eng_es: String,
            val practices_es: List<PracticeES>,
        )

        @kotlinx.serialization.Serializable
        data class PracticeES(
            val t_es: String,
            val d_es: String,
        )

        @kotlinx.serialization.Serializable
        data class SaintPrayerES(
            val title_es: String,
            val eng_es: String,
            val note_es: String? = null,
        )
    }

    // missal_es.json is PARTIAL by design — the Ordinary translates section
    // by section (the Canon first); uncovered sections keep their English.
    @kotlinx.serialization.Serializable
    private data class MissalLineES(
        val eng_es: String,
        val rubric_es: String? = null,
    )

    @kotlinx.serialization.Serializable
    private data class MissalSectionES(
        val english_es: String? = null,
        val contents_es: String? = null,
        val body_es: List<MissalLineES>,
    )

    private var appliedVernacular: VernacularLanguage = VernacularLanguage.ENGLISH

    // UI-chrome strings for the active vernacular; empty when English.
    // ONLY the English half of a dual "Latin · English" label ever goes
    // through here — the Latin half is a literal at the call site and is
    // identical in every vernacular. (Screens recompose on language change
    // via the key(vernacular) wrapper in MainActivity.)
    private var uiStringsES: Map<String, String> = emptyMap()

    /** The vernacular form of a piece of UI chrome; [en] when not covered. */
    fun uiString(key: String, en: String): String = uiStringsES[key] ?: en

    /**
     * True when a count of [n] takes the singular: 1 everywhere, and also 0
     * in French ("0 prière").
     */
    fun isSingularCount(n: Int): Boolean =
        n == 1 || (n == 0 && appliedVernacular == VernacularLanguage.FRENCH)

    /**
     * Count pattern for [n]: the `<key>.one` string when [n] takes the
     * singular, otherwise [key]. Placeholders are left for the caller.
     */
    fun uiPlural(key: String, n: Int, one: String, other: String): String =
        if (isSingularCount(n)) uiString("$key.one", one) else uiString(key, other)

    /** The vernacular whose overlay is currently applied to the store. */
    val currentVernacular: VernacularLanguage get() = appliedVernacular

    /**
     * Switches the vernacular side of prayers, Marian antiphons, and hour
     * metadata. Reloads the pristine sources first (so es→en restores the
     * English), rebuilds the office assembler (Compline's antiphon comes
     * from its copy), and drops the search/link caches built on the old
     * text. No-op when [lang] is already applied.
     */
    fun applyVernacular(lang: VernacularLanguage) {
        if (lang == appliedVernacular) return
        appliedVernacular = lang

        prayers = load("prayers.json") ?: emptyList()
        hours = load("hours.json") ?: emptyList()
        marianAntiphons = load("marian_antiphons.json") ?: emptyList()
        martyrology = load("martyrology.json")
        missal = load("missal.json") ?: emptyList()
        canonVariants = load("canon_variants.json") ?: emptyMap()
        ordoNamesEn = load("ordo_names_en.json") ?: emptyMap()
        missalTempora = load("missal_tempora.json") ?: emptyMap()
        missalSanctoral = load("missal_sanctoral.json") ?: emptyMap()
        stations = load("stations.json") ?: emptyList()
        saints = load("saints.json") ?: emptyList()
        reference = load("reference.json") ?: emptyList()
        schola = loadWhole("schola") ?: ScholaCourse()
        devotions = loadWhole("devotions") ?: emptyList()
        spiritualities = loadWhole("spiritualities") ?: emptyList()
        psalterTextData = load("psalter.json") ?: emptyMap()
        psalterWeeklyData = load("psalter_weekly.json") ?: emptyMap()
        communeOffice = load("commune_office.json") ?: emptyMap()
        temporalData = load("temporal_propers.json") ?: emptyMap()
        hymnsSeasonalData = load("hymns_seasonal.json") ?: emptyMap()
        sanctoralPropers = load("sanctoral_propers.json") ?: emptyMap()
        officePsalteriumData = load("office_psalterium.json") ?: OfficePsalterium()
        OfficeFrame.conclusions = load<OfficeConclusions>("office_conclusions.json")?.collects ?: emptyMap()
        officeAntsData = load("office_ants.json") ?: emptyMap()
        officeCommuneData = load("office_commune.json") ?: emptyMap()
        officePropersCache.clear()
        officeOrdoCache.clear()
        officeLessonsData = null
        officeLessonsESData = null
        officeDoxologiesData = null
        massCommemorationsData = null
        ceremoniesData = null
        mysterySets = load("mysteries.json") ?: emptyList()
        rosaryPrayers = load("rosary_prayers.json") ?: emptyList()

        uiStringsES = emptyMap()
        dailyPsalmES = emptyMap()
        officeTextsES = emptyMap()
        officeNamesES = emptyMap()

        if (lang != VernacularLanguage.ENGLISH) {
            // Feast names: Spanish wins, missing keys keep their English.
            loadOverlay<Map<String, String>>("ordo_names")?.let { es ->
                ordoNamesEn = ordoNamesEn + es
            }
            uiStringsES = (loadOverlay<Map<String, String>>("ui_strings") ?: emptyMap())
                .filterKeys { !it.startsWith("_") }
            officeTextsES = loadOverlay<Map<String, String>>("office_texts") ?: emptyMap()
            officeNamesES = loadOverlay<Map<String, String>>("office_names") ?: emptyMap()
            // Mass propers (tranche-based import from the DO Espanol tree):
            // per-field vernacular replacement; uncovered days and the
            // deferred scripture fields keep their English.
            loadOverlay<Map<String, Map<String, String>>>("missal_propers")?.let { es ->
                val overlay: (Map<String, MissalProperEntry>) -> Map<String, MissalProperEntry> = { map ->
                    map.mapValues { (key, entry) ->
                        val fields = es[key] ?: return@mapValues entry
                        entry.copy(
                            introitus = fields["introitus"]?.let { entry.introitus?.copy(eng = it) } ?: entry.introitus,
                            oratio = fields["oratio"]?.let { entry.oratio?.copy(eng = it) } ?: entry.oratio,
                            graduale = fields["graduale"]?.let { entry.graduale?.copy(eng = it) } ?: entry.graduale,
                            gradualeP = fields["gradualeP"]?.let { entry.gradualeP?.copy(eng = it) } ?: entry.gradualeP,
                            tractus = fields["tractus"]?.let { entry.tractus?.copy(eng = it) } ?: entry.tractus,
                            offertorium = fields["offertorium"]?.let { entry.offertorium?.copy(eng = it) } ?: entry.offertorium,
                            secreta = fields["secreta"]?.let { entry.secreta?.copy(eng = it) } ?: entry.secreta,
                            communio = fields["communio"]?.let { entry.communio?.copy(eng = it) } ?: entry.communio,
                            postcommunio = fields["postcommunio"]?.let { entry.postcommunio?.copy(eng = it) } ?: entry.postcommunio,
                            sequentia = fields["sequentia"]?.let { entry.sequentia?.copy(eng = it) } ?: entry.sequentia,
                            superpopulum = fields["superpopulum"]?.let { entry.superpopulum?.copy(eng = it) } ?: entry.superpopulum,
                            lessons = entry.lessons?.mapIndexed { i, l ->
                                l.copy(
                                    graduale = fields["lesson${i + 1}_graduale"]?.let { l.graduale?.copy(eng = it) } ?: l.graduale,
                                    oratio = fields["lesson${i + 1}_oratio"]?.let { l.oratio?.copy(eng = it) } ?: l.oratio,
                                )
                            },
                        )
                    }
                }
                missalTempora = overlay(missalTempora)
                missalSanctoral = overlay(missalSanctoral)
            }
            // Mass Scripture readings (Torres Amat, composed per pericope):
            // same per-field replacement, kept in its own file because the
            // corpus and its provenance differ from the propers.
            loadOverlay<Map<String, Map<String, String>>>("missal_readings")?.let { es ->
                val overlay: (Map<String, MissalProperEntry>) -> Map<String, MissalProperEntry> = { map ->
                    map.mapValues { (key, entry) ->
                        val fields = es[key] ?: return@mapValues entry
                        entry.copy(
                            lectio = fields["lectio"]?.let { entry.lectio?.copy(eng = it) } ?: entry.lectio,
                            evangelium = fields["evangelium"]?.let { entry.evangelium?.copy(eng = it) } ?: entry.evangelium,
                            lessons = entry.lessons?.mapIndexed { i, l ->
                                fields["lesson${i + 1}_lectio"]?.let { l.copy(lectio = l.lectio.copy(eng = it)) } ?: l
                            },
                        )
                    }
                }
                missalTempora = overlay(missalTempora)
                missalSanctoral = overlay(missalSanctoral)
            }
            // Stations of the Cross: title, meditation, and the received
            // Spanish Stabat Mater verse (Latin title and verse untouched).
            loadOverlay<Map<String, Map<String, String>>>("stations")?.let { es ->
                stations = stations.map { s ->
                    val o = es[s.station] ?: return@map s
                    s.copy(
                        title = o["title_es"] ?: s.title,
                        med = o["med_es"] ?: s.med,
                        stabatEng = o["stabat_es"] ?: s.stabatEng,
                    )
                }
            }
            // The Psalter (Torres Amat, translated from the Vulgate):
            // line-aligned replacement of each psalm's eng array, then the
            // same lines fan out to the weekly psalter (null keeps
            // English). The office assembler is rebuilt AFTER this
            // overlay, so the Spanish flows into every assembled hour.
            loadOverlay<Map<String, PsalterES>>("psalter")?.let { es ->
                psalterTextData = psalterTextData.mapValues { (name, entry) ->
                    val o = es[name] ?: return@mapValues entry
                    val eng = entry["eng"]
                    // aligned with the English, or with the Latin where the
                    // English joins verses the Latin divides (a few canticles)
                    if (eng != null && (eng.size == o.lines.size || entry["lat"]?.size == o.lines.size)) {
                        entry + ("eng" to o.lines)
                    } else {
                        entry
                    }
                }
            }
            loadOverlay<Map<String, Map<String, List<String?>>>>("psalter_weekly")?.let { es ->
                psalterWeeklyData = psalterWeeklyData.mapValues { (day, parts) ->
                    val dayEs = es[day] ?: return@mapValues parts
                    parts.mapValues { (key, part) ->
                        val lines = dayEs[key] ?: return@mapValues part
                        val verses = part.verses
                        if (verses != null && verses.size == lines.size) {
                            part.copy(
                                verses = verses.mapIndexed { i, vv ->
                                    lines[i]?.let { vv.copy(eng = it) } ?: vv
                                },
                            )
                        } else {
                            part
                        }
                    }
                }
            }
            // The ferial cursus of the weekly psalter (tranche O10):
            // part-level texts — antiphons, capitula, versicles, brief
            // responsories, and the weekday hymns — that the verse overlay
            // above cannot reach.
            loadOverlay<Map<String, Map<String, String>>>("psalter_weekly_parts")?.let { es ->
                psalterWeeklyData = psalterWeeklyData.mapValues { (day, parts) ->
                    val dayEs = es[day] ?: return@mapValues parts
                    parts.mapValues { (key, part) ->
                        dayEs[key]?.let { part.copy(eng = it) } ?: part
                    }
                }
            }
            // The Office commons (tranche O3): same per-part replacement
            // as the hours, keyed by commune code and field key.
            loadOverlay<Map<String, Map<String, HourPartES>>>("commune_office")?.let { es ->
                communeOffice = communeOffice.mapValues { (code, entry) ->
                    val fields = es[code] ?: return@mapValues entry
                    entry.mapValues { (fkey, part) ->
                        val o = fields[fkey] ?: return@mapValues part
                        part.copy(
                            eng = o.eng ?: part.eng,
                            engR = o.engR ?: part.engR,
                            v1Eng = o.v1Eng ?: part.v1Eng,
                            r1Eng = o.r1Eng ?: part.r1Eng,
                            v2Eng = o.v2Eng ?: part.v2Eng,
                            r2Eng = o.r2Eng ?: part.r2Eng,
                            antiphonEng = o.antiphonEng ?: part.antiphonEng,
                            verses = if (part.verses != null && o.verses != null &&
                                o.verses.size == part.verses.size
                            ) {
                                part.verses.mapIndexed { j, vv ->
                                    o.verses[j]?.let { vv.copy(eng = it) } ?: vv
                                }
                            } else {
                                part.verses
                            },
                        )
                    }
                }
            }
            // The temporal propers (tranche O4): non-lesson fields —
            // antiphons, responsories, collects, versicles, hymns.
            loadOverlay<Map<String, Map<String, HourPartES>>>("temporal_propers")?.let { es ->
                temporalData = temporalData.mapValues { (code, entry) ->
                    val fields = es[code] ?: return@mapValues entry
                    entry.mapValues { (fkey, part) ->
                        val o = fields[fkey] ?: return@mapValues part
                        part.copy(
                            eng = o.eng ?: part.eng,
                            engR = o.engR ?: part.engR,
                            v1Eng = o.v1Eng ?: part.v1Eng,
                            r1Eng = o.r1Eng ?: part.r1Eng,
                            v2Eng = o.v2Eng ?: part.v2Eng,
                            r2Eng = o.r2Eng ?: part.r2Eng,
                            antiphonEng = o.antiphonEng ?: part.antiphonEng,
                            verses = if (part.verses != null && o.verses != null &&
                                o.verses.size == part.verses.size
                            ) {
                                part.verses.mapIndexed { j, vv ->
                                    o.verses[j]?.let { vv.copy(eng = it) } ?: vv
                                }
                            } else {
                                part.verses
                            },
                        )
                    }
                }
            }
            // The sanctoral Office propers (tranche O7): same per-part
            // replacement as the temporal cycle.
            loadOverlay<Map<String, Map<String, HourPartES>>>("sanctoral_propers")?.let { es ->
                sanctoralPropers = sanctoralPropers.mapValues { (code, entry) ->
                    val fields = es[code] ?: return@mapValues entry
                    entry.mapValues { (fkey, part) ->
                        val o = fields[fkey] ?: return@mapValues part
                        part.copy(
                            eng = o.eng ?: part.eng,
                            engR = o.engR ?: part.engR,
                            v1Eng = o.v1Eng ?: part.v1Eng,
                            r1Eng = o.r1Eng ?: part.r1Eng,
                            v2Eng = o.v2Eng ?: part.v2Eng,
                            r2Eng = o.r2Eng ?: part.r2Eng,
                            antiphonEng = o.antiphonEng ?: part.antiphonEng,
                            verses = if (part.verses != null && o.verses != null &&
                                o.verses.size == part.verses.size
                            ) {
                                part.verses.mapIndexed { j, vv ->
                                    o.verses[j]?.let { vv.copy(eng = it) } ?: vv
                                }
                            } else {
                                part.verses
                            },
                        )
                    }
                }
            }
            // The seasonal hymns (tranche O6): traditional verse
            // translations, plus the Compline canticle antiphons.
            loadOverlay<Map<String, Map<String, HourPartES>>>("hymns_seasonal")?.let { es ->
                hymnsSeasonalData = hymnsSeasonalData.mapValues { (season, entry) ->
                    val fields = es[season] ?: return@mapValues entry
                    entry.mapValues { (fkey, part) ->
                        val o = fields[fkey] ?: return@mapValues part
                        part.copy(
                            eng = o.eng ?: part.eng,
                            antiphonEng = o.antiphonEng ?: part.antiphonEng,
                        )
                    }
                }
            }
            // The Rosary (tranche O8): mystery titles, meditations, and
            // fruits, plus the constituent prayers in their received
            // Spanish texts. Latin and scripture refs are untouched.
            loadOverlay<Map<String, MysterySetES>>("mysteries")?.let { es ->
                mysterySets = mysterySets.map { set ->
                    val o = es[set.slug] ?: return@map set
                    if (o.mysteries.size != set.mysteries.size) return@map set
                    set.copy(
                        english = o.english_es,
                        mysteries = set.mysteries.mapIndexed { i, m ->
                            m.copy(
                                eng = o.mysteries[i].eng_es,
                                body = o.mysteries[i].body_es,
                                fruit = o.mysteries[i].fruit_es,
                            )
                        },
                    )
                }
            }
            loadOverlay<Map<String, RosaryPrayerES>>("rosary_prayers")?.let { es ->
                rosaryPrayers = rosaryPrayers.map { pr ->
                    val o = es[pr.slug] ?: return@map pr
                    if (o.lines_es.size != pr.lines.size) return@map pr
                    pr.copy(
                        eng = o.eng_es,
                        lines = pr.lines.mapIndexed { i, ln -> ln.copy(eng = o.lines_es[i]) },
                    )
                }
            }
            // Confession (tranche U2): the examination of conscience and
            // the two guided paths. Roman numerals, Latin commandments and
            // the Latin phase names stay.
            loadOverlay<Map<String, ExamenES>>("confession_examen")?.let { es ->
                examen = examen.map { e ->
                    val o = es[e.num] ?: return@map e
                    if (o.questions_es.size != e.questions.size) return@map e
                    e.copy(commandment = o.commandment_es, questions = o.questions_es)
                }
            }
            loadOverlay<Map<String, GuideES>>("confession_guides")?.let { es ->
                confessionGuides = confessionGuides.map { g ->
                    val o = es[g.slug] ?: return@map g
                    if (o.steps_es.size != g.steps.size) return@map g
                    g.copy(
                        title = o.title_es,
                        steps = g.steps.mapIndexed { i, st ->
                            st.copy(title = o.steps_es[i].title_es, body = o.steps_es[i].body_es)
                        },
                        prayer = g.prayer?.let { p ->
                            o.prayer_es?.let { ConfessionGuide.GuidePrayer(it.label_es, it.text_es, it.attribution_es ?: p.attribution) } ?: p
                        },
                    )
                }
            }
            // The Today screen's rotating psalm verse: Torres Amat, keyed
            // by the verse ref the code carries.
            loadOverlay<Map<String, DailyPsalmES>>("daily_psalm")?.let { es ->
                dailyPsalmES = es.mapValues { it.value.english_es }
            }
            // Reference encyclopedia: English-side prose per slug (title,
            // summary, history, practice, notes, and the scripture quote's
            // English half; the Latin names, category labels, refs, and
            // Latin quotes stay).
            loadOverlay<Map<String, ReferenceES>>("reference")?.let { es ->
                reference = reference.map { e ->
                    val o = es[e.slug] ?: return@map e
                    e.copy(
                        title = o.title_es,
                        summary = o.summary_es,
                        history = if (e.history != null) o.history_es ?: e.history else e.history,
                        practice = if (e.practice != null) o.practice_es ?: e.practice else e.practice,
                        notes = if (e.notes != null) o.notes_es ?: e.notes else e.notes,
                        scripture = if (e.scripture != null && o.scripture_eng_es != null) {
                            e.scripture.copy(eng = o.scripture_eng_es)
                        } else {
                            e.scripture
                        },
                    )
                }
            }
            // Saints' devotional programs: English-side fields per slug,
            // aligned by section/practice/prayer index (the Latin section
            // labels and Latin prayer texts are untouched; a count mismatch
            // keeps English).
            loadOverlay<Map<String, SaintES>>("saints")?.let { es ->
                saints = saints.map { s ->
                    val o = es[s.slug] ?: return@map s
                    s.copy(
                        name = o.name_es,
                        title = o.title_es,
                        quote = o.quote_es,
                        penance = if (s.penance != null) o.penance_es ?: s.penance else s.penance,
                        sections = if (o.sections_es.size == s.sections.size) {
                            s.sections.mapIndexed { i, sec ->
                                val se = o.sections_es[i]
                                sec.copy(
                                    eng = se.eng_es,
                                    practices = if (se.practices_es.size == sec.practices.size) {
                                        sec.practices.mapIndexed { j, p ->
                                            p.copy(t = se.practices_es[j].t_es, d = se.practices_es[j].d_es)
                                        }
                                    } else {
                                        sec.practices
                                    },
                                )
                            }
                        } else {
                            s.sections
                        },
                        prayers = if (s.prayers != null && o.prayers_es != null &&
                            o.prayers_es.size == s.prayers.size
                        ) {
                            s.prayers.mapIndexed { i, p ->
                                val pe = o.prayers_es[i]
                                p.copy(
                                    title = pe.title_es,
                                    eng = pe.eng_es,
                                    note = if (p.note != null) pe.note_es ?: p.note else p.note,
                                )
                            }
                        } else {
                            s.prayers
                        },
                    )
                }
            }
            loadOverlay<Map<String, PrayerES>>("prayers")?.let { es ->
                prayers = prayers.map { p ->
                    val o = es[p.slug] ?: return@map p
                    p.copy(
                        eng = o.title_es,
                        note = if (p.note != null) o.note_es ?: p.note else p.note,
                        lines = if (o.lines_es.size == p.lines.size) {
                            p.lines.mapIndexed { i, line -> line.copy(eng = o.lines_es[i]) }
                        } else {
                            p.lines
                        },
                    )
                }
            }
            martyrology?.let { m ->
                loadOverlay<MartyrologyES>("martyrology")?.let { es ->
                    martyrology = m.copy(
                        days = m.days.mapValues { (key, day) ->
                            val o = es.days[key]
                            if (o != null && o.entries_es.size == day.entries.size)
                                day.copy(entries = day.entries.mapIndexed { i, e -> e.copy(eng = o.entries_es[i]) })
                            else day
                        },
                        mobile = m.mobile.mapValues { (key, e) -> es.mobile[key]?.let { e.copy(eng = it) } ?: e },
                        vernacular = lang.rawValue,
                    )
                }
            }
            loadOverlay<Map<String, MarianAntiphonES>>("marian_antiphons")?.let { es ->
                marianAntiphons = marianAntiphons.map { a ->
                    val o = es[a.slug] ?: return@map a
                    a.copy(
                        eng = o.title_es,
                        engBody = o.body_es,
                        versicleEng = o.versicle_es?.replace(" ℟. ", "\n℟. ") ?: a.versicleEng,
                        collectEng = o.collect_es ?: a.collectEng,
                        versicleEngChristmas = o.versicle_es_christmas?.replace(" ℟. ", "\n℟. ") ?: a.versicleEngChristmas,
                        collectEngChristmas = o.collect_es_christmas ?: a.collectEngChristmas,
                    )
                }
            }
            loadOverlay<Map<String, HourES>>("hours")?.let { es ->
                hours = hours.map { h ->
                    val o = es[h.slug] ?: return@map h
                    h.copy(eng = o.name_es, time = o.time_es, intro = o.intro_es)
                }
            }
            // The ordinary of the hours (Office tranche O2): per-part
            // English-side replacement, indexed by part position —
            // versicles, blessings, hymns, antiphons, readings,
            // responsories, collects, and the psalm/canticle verses
            // (null keeps English).
            loadOverlay<Map<String, Map<String, HourPartES>>>("hours_parts")?.let { es ->
                hours = hours.map { h ->
                    val hp = es[h.slug] ?: return@map h
                    h.copy(
                        parts = h.parts.mapIndexed { i, p ->
                            val o = hp[i.toString()] ?: return@mapIndexed p
                            p.copy(
                                eng = o.eng ?: p.eng,
                                engR = o.engR ?: p.engR,
                                v1Eng = o.v1Eng ?: p.v1Eng,
                                r1Eng = o.r1Eng ?: p.r1Eng,
                                v2Eng = o.v2Eng ?: p.v2Eng,
                                r2Eng = o.r2Eng ?: p.r2Eng,
                                antiphonEng = o.antiphonEng ?: p.antiphonEng,
                                verses = if (p.verses != null && o.verses != null &&
                                    o.verses.size == p.verses.size
                                ) {
                                    p.verses.mapIndexed { j, vv ->
                                        o.verses[j]?.let { vv.copy(eng = it) } ?: vv
                                    }
                                } else {
                                    p.verses
                                },
                            )
                        },
                    )
                }
            }
            loadOverlay<Map<String, MissalSectionES>>("missal")?.let { es ->
                missal = missal.map { withVernacular(it, es[it.slug]) }
            }
            loadOverlay<Map<String, Map<String, Map<String, String>>>>("canon_variants")?.let { es ->
                canonVariants = canonVariants.mapValues { (group, entries) ->
                    entries.mapValues { (key, entry) ->
                        val e = es[group]?.get(key)?.get("eng_es")
                        if (e != null) entry + ("eng" to e) else entry
                    }
                }
            }
        }

        hours = withOfficeOfTheDead(hours)
        rebuildOfficeAssembler()
        synchronized(this) {
            _searchIndex = null
            _linkGraph = null
            _allPropers = null
        }
    }

    // ---- Search index (Phase 1: index core) ----
    //
    // Built lazily on first access. Owned here so the whole app shares one
    // folded corpus. Mirror: iOS ContentStore.searchIndex. Cached in a
    // resettable holder (not `by lazy`) so a vernacular switch can drop the
    // corpus built on the old text; call prepareSearchIndex() on a background
    // thread at launch to avoid blocking the first reader.

    @Volatile
    private var _searchIndex: com.lampstandhq.introibo.data.search.SearchIndex? = null

    val searchIndex: com.lampstandhq.introibo.data.search.SearchIndex
        get() = _searchIndex ?: synchronized(this) {
            _searchIndex
                ?: com.lampstandhq.introibo.data.search.SearchIndex.build(this)
                    .also { _searchIndex = it }
        }

    /** Eagerly builds the search index off the main thread. Idempotent. */
    fun prepareSearchIndex() {
        Thread {
            try {
                searchIndex
            } catch (t: Throwable) {
                android.util.Log.e("INTROIBO_START", "search index build failed", t)
            }
        }.start()
    }

    // ---- Link graph (Phase 3: contextual-links reverse index) ----
    //
    // The bidirectional "Referenced By" reverse index. Built lazily on first
    // access, exactly like searchIndex. Owned here so the whole app shares one
    // graph. Mirror: iOS ContentStore.linkGraph.
    // `by lazy` is thread-safe (LazyThreadSafetyMode.SYNCHRONIZED) by default;
    // call prepareLinkGraph() on a background thread at launch to avoid blocking
    // the first reader.

    @Volatile
    private var _linkGraph: com.lampstandhq.introibo.data.links.LinkGraph? = null

    val linkGraph: com.lampstandhq.introibo.data.links.LinkGraph
        get() = _linkGraph ?: synchronized(this) {
            _linkGraph
                ?: com.lampstandhq.introibo.data.links.LinkGraph.build(this)
                    .also { _linkGraph = it }
        }

    /** Eagerly builds the link graph off the main thread. Idempotent. */
    fun prepareLinkGraph() {
        Thread {
            try {
                linkGraph
            } catch (t: Throwable) {
                android.util.Log.e("INTROIBO_START", "link graph build failed", t)
            }
        }.start()
    }

    // ---- Convenience lookups ----

    fun proper(slug: String): MassProper? =
        propers.firstOrNull { it.slug == slug }

    // Resettable cache (not `by lazy`): a vernacular switch overlays
    // missalTempora and must rebuild the derived propers.
    @Volatile
    private var _allPropers: List<MassProper>? = null

    val allPropers: List<MassProper>
        get() = _allPropers ?: synchronized(this) {
            _allPropers ?: buildAllPropers().also { _allPropers = it }
        }

    private fun buildAllPropers(): List<MassProper> {
        val combined = mutableMapOf<String, MassProper>()
        for ((key, entry) in missalTempora) {
            entry.toMassProper(key)?.let { combined[key] = it }
        }
        for ((key, entry) in missalSanctoral) {
            entry.toMassProper(key)?.let { combined[key] = it }
        }
        val doKeys = combined.keys.toSet()
        for (p in propers) {
            if (p.slug in doKeys) continue
            if (hasDOEquivalent(p.slug, doKeys)) continue
            combined[p.slug] = p
        }
        return combined.values.sortedBy { it.slug }
    }

    private fun hasDOEquivalent(slug: String, doKeys: Set<String>): Boolean {
        if (slug.startsWith("sancti-")) return slug.removePrefix("sancti-") in doKeys
        val mappings = listOf(
            "easter-" to "pasc", "advent-" to "adv", "lent-" to "quad",
            "christmas-" to "nat", "pentecost-" to "pent", "epiphany-" to "epi",
            "quinquagesima-" to "quadp3-",
        )
        for ((prefix, doPrefix) in mappings) {
            if (slug.startsWith(prefix)) {
                return "$doPrefix${slug.removePrefix(prefix)}" in doKeys
            }
        }
        return false
    }

    /** English translation of a Latin ordo `name`, or null if none is bundled. */
    fun ordoNameEnglish(latin: String): String? = ordoNamesEn[latin]

    fun ordoForDate(date: java.time.LocalDate, rite: MissalRite = MissalRite.RITE_1962): OrdoEntry? {
        val key = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)
        return when (rite) {
            MissalRite.RITE_1955 -> ordoData1955[key]
            MissalRite.PRE_1955 -> ordoDataPre1955[key]
            else -> ordoData[key]
        }
    }

    /**
     * Inclusive [min, max] year span actually covered by the bundled ordo for
     * [rite]. The liturgical calendar uses this to bound month navigation so a
     * user can never page into a year with no ordo data. Computed from the table
     * keys ("yyyy-MM-dd") so it self-corrects if the data range changes.
     * Mirrors iOS `ContentStore.ordoYearRange(rite:)`.
     */
    fun ordoYearRange(rite: MissalRite = MissalRite.RITE_1962): IntRange {
        val data = when (rite) {
            MissalRite.RITE_1955 -> ordoData1955
            MissalRite.PRE_1955 -> ordoDataPre1955
            else -> ordoData
        }
        val years = data.keys.mapNotNull { it.take(4).toIntOrNull() }
        val lo = years.minOrNull() ?: return 2024..2030
        val hi = years.maxOrNull() ?: return 2024..2030
        return lo..hi
    }

    fun properForDate(date: java.time.LocalDate, rite: MissalRite = MissalRite.RITE_1962): MassProper? {
        val entry = ordoForDate(date, rite) ?: return null
        var proper = resolveProper(date, entry, rite) ?: return null
        // 1955 and 1960: the January ferias (2–5, 7–12) repeat a feast's Mass
        // without its Credo (Cum nostra hac ætate, nn. 14–15).
        if (rite != MissalRite.PRE_1955 && entry.name.startsWith("Die ") && entry.name.contains("Januarii")) {
            proper = proper.copy(credoOverride = false)
        }
        return withResumedSundayChants(proper, date)
    }

    private fun resolveProper(date: java.time.LocalDate, entry: OrdoEntry, rite: MissalRite): MassProper? {
        val key = entry.winnerKey
        if (entry.winner == "sanctoral") {
            // Our Lady's Saturday takes the season's form of the Mass (DO's C10 suffix).
            if (key.startsWith("bvm-sab")) {
                val stub = missalSanctoral[key]
                val form = bvmSaturdayForm(date, entry)
                missalSanctoral[form]?.toMassProper(form, entry, rite, stubRule = stub?.rule)?.let { return it }
            }
            // A martyr in Paschaltide: the Paschal Common (Protexísti), kept
            // beside the entry as "<key>p".
            if (entry.season == "easter") {
                missalSanctoral["${key}p"]?.toMassProper("${key}p", entry, rite)?.let { return it }
            }
            // A feast whose chants the 1960 Missal changed (6 March): its
            // earlier Mass, kept beside the entry as "<key>old".
            if (rite != MissalRite.RITE_1962) {
                missalSanctoral["${key}old"]?.toMassProper("${key}old", entry, rite)?.let { return it }
            }
            // The rite's own formulary where two share a date (DO's "r"
            // files: 1960's St Joseph the Worker on 1 May, the Vigil of
            // Ss Peter and Paul on 28 June): the one the ordo names.
            val rKey = "${key}r"
            val base = missalSanctoral[key]
            val alt = missalSanctoral[rKey]
            if (alt != null && nameScore(entry.name, alt.officium) > nameScore(entry.name, base?.officium)) {
                alt.toMassProper(rKey, entry, rite)?.let { return it }
            }
            base?.toMassProper(key, entry, rite)?.let { return it }
            if (key == "12-25") {
                missalSanctoral["12-25m3"]?.toMassProper("12-25m3", entry, rite)?.let { return it }
            }
            if (key == "11-02") {
                missalSanctoral["11-02m1"]?.toMassProper("11-02m1", entry, rite)?.let { return it }
            }
            // 1960 and 1955 (no octave of the Epiphany): the ferias after the
            // Sunday within the octave take the Mass "In excélso throno".
            if (rite != MissalRite.PRE_1955 && entry.name.startsWith("Die ") &&
                entry.name.contains("Januarii") && entry.temporal?.startsWith("epi1-") == true
            ) {
                missalTempora["epi1-0a"]?.toMassProper("epi1-0a", entry, rite)?.let { return it }
            }
        }
        // A feria on a day another rite gives to a feast (1960: the Friday of
        // the Seven Sorrows; 1955 and 1960: the Wednesday of the Patronage of
        // St Joseph) has its own Mass, else the Sunday's, not the feast's.
        if (entry.winner == "temporal" && isFerialName(entry.name)) {
            val own = missalTempora[key]
            if (own?.introitus != null && nameScore(entry.name, own.officium) == 0) {
                missalTempora["${key}feria"]?.toMassProper("${key}feria", entry, rite)?.let { return it }
                precedingSundayKey(entry)?.let { sunday ->
                    missalTempora[sunday]?.toMassProper(sunday, entry, rite, ferialRepeat = true)?.let { return it }
                }
            }
        }
        // 1955 and 1960: the ferias of Ascensiontide repeat the Mass of the
        // Ascension without its Credo (Cum nostra hac ætate, n. 17; before,
        // the octave and then the Sunday after it).
        if (rite != MissalRite.PRE_1955 && entry.winner == "temporal" && isFerialName(entry.name) &&
            (key == "pasc5-5" || key == "pasc5-6" || (key.startsWith("pasc6-") && key != "pasc6-0" && key != "pasc6-6"))
        ) {
            missalTempora["pasc5-4"]?.toMassProper("pasc5-4", entry, rite)?.let { return it.copy(credoOverride = false) }
        }
        // Pre-1955 rite: prefer the "r" suffixed temporal variant if present
        // (mirrors DO's Pasc7-6r.txt / Quad6-4r.txt convention for
        // pre-1955-specific formularies).
        if (rite == MissalRite.PRE_1955) {
            val rKey = "${key}r"
            missalTempora[rKey]?.toMassProper(rKey, entry, rite)?.let { return it }
        }
        missalTempora[key]?.toMassProper(key, entry, rite)?.let { return it }
        missalSanctoral[key]?.toMassProper(key, entry, rite)?.let { return it }
        resolveCommuneRedirect(key, entry, rite)?.let { return it }
        inheritedTemporalKey(key, rite)?.let { parent ->
            missalTempora[parent]?.toMassProper(parent, entry, rite)?.let { return it }
        }
        propers.firstOrNull { it.slug == key }?.let { return it }

        // Last resort: ferial days use the preceding Sunday's formulary.
        // Extract the temporal key (e.g. "pent03-4") and replace the day suffix
        // with "-0" to get the Sunday of that week (e.g. "pent03-0").
        precedingSundayKey(entry)?.let { sundayKey ->
            // The feria's own Gradual, where it has one (Septuagesima: the
            // Sunday's without its Tract), over the Sunday's.
            val ownGradual = missalTempora[key]?.graduale
            val repeat = isFerialName(entry.name)
            missalTempora[sundayKey]?.toMassProper(sundayKey, entry, rite, ferialRepeat = repeat)?.let {
                return if (ownGradual != null && repeat) it.copy(gradual = ownGradual) else it
            }
            // The Sunday itself may be a stub with a commune redirect (e.g.
            // pent27-0 → epi5-0 for "resumed" Sundays after Epiphany).
            // Use a synthetic ordo entry with a non-ferial name to avoid
            // the ferial-suppression heuristic blocking the redirect.
            val sundayOrdo = OrdoEntry(
                temporal = sundayKey,
                sanctoral = entry.sanctoral,
                winner = "temporal",
                winnerKey = sundayKey,
                rank = entry.rank,
                name = missalTempora[sundayKey]?.officium ?: entry.name,
                color = entry.color,
                season = entry.season,
                commemoration = entry.commemoration,
            )
            resolveCommuneRedirect(sundayKey, sundayOrdo, rite, ferialRepeat = repeat)?.let { return it }
        }

        // Ferias whose temporal key has no weekday form (the early-January
        // "nat08".."nat11" days) repeat the preceding Sunday's Mass — find
        // that Sunday by DATE and resolve its own formulary. One hop only:
        // the recursive call lands on a Sunday and never reaches this branch.
        if (date.dayOfWeek != java.time.DayOfWeek.SUNDAY) {
            val sunday = date.minusDays((date.dayOfWeek.value % 7).toLong())
            val sundayEntry = ordoForDate(sunday, rite) ?: return null
            return resolveProper(sunday, sundayEntry, rite)
        }

        return null
    }

    /** A feria's name ("Feria IV …", "Sabbato …"), not a day within an octave. */
    private fun isFerialName(name: String): Boolean {
        val n = name.lowercase()
        return (n.startsWith("feria ") || n.startsWith("sabbato ")) && !n.contains("infra octav")
    }

    /** A Sunday formulary of the temporal cycle ("pent03-0", "epi4-0", "pent03-0r"). */
    private fun isSundayKey(key: String): Boolean = Regex("""^[a-z]+\d+-0r?$""").matches(key.lowercase())

    /**
     * Our Lady's Saturday in the season's form, as DO chooses it: Advent
     * (C10a), January (C10b), the weeks after Epiphany and Septuagesima
     * (C10c), Paschaltide (C10Pasc), otherwise C10.
     */
    private fun bvmSaturdayForm(date: java.time.LocalDate, entry: OrdoEntry): String {
        val t = entry.temporal ?: ""
        val form = when {
            t.startsWith("adv") -> "C10a"
            date.monthValue == 1 || (date.monthValue == 2 && date.dayOfMonth == 1) -> "C10b"
            t.startsWith("epi") || t.startsWith("quad") -> "C10c"
            t.startsWith("pasc") -> "C10Pasc"
            else -> "C10"
        }
        return if (missalSanctoral.containsKey(form)) form else "C10"
    }

    /** How many significant words of [officium] the ordo's day name shares. */
    private fun nameScore(name: String, officium: String?): Int {
        if (officium.isNullOrEmpty()) return -1
        val a = significantTokens(name)
        val b = significantTokens(officium)
        return a.count { x -> b.any { y -> commonPrefixLength(x, y) >= 5 } }
    }

    /**
     * The Sundays after Epiphany resumed after Pentecost keep their collect,
     * lessons and orations, but take the Introit, Gradual, Offertory and
     * Communion of the 23rd Sunday after Pentecost.
     */
    private fun withResumedSundayChants(p: MassProper, date: java.time.LocalDate): MassProper {
        // Resumed after Pentecost: an Epiphany Sunday's Mass in autumn.
        if (!p.slug.startsWith("epi") || date.monthValue < 9) return p
        val src = missalTempora["pent23-0"] ?: return p
        return p.copy(
            introit = src.introitus ?: p.introit,
            gradual = src.graduale ?: p.gradual,
            offertory = src.offertorium ?: p.offertory,
            communion = src.communio ?: p.communion,
        )
    }

    /**
     * Derives the preceding Sunday's temporal key from an ordo entry.
     * Given a temporal key like "pent03-4", "adv1-3", "quad2-6", "epi1-2",
     * replaces the trailing "-D" day suffix with "-0" (the Sunday).
     * Returns null if the entry has no temporal key, is already a Sunday, or
     * does not match the expected format.
     */
    private fun precedingSundayKey(entry: OrdoEntry): String? {
        val temporal = entry.temporal ?: return null
        val dashIdx = temporal.lastIndexOf('-')
        if (dashIdx < 0) return null
        val daySuffix = temporal.substring(dashIdx + 1)
        // Must be a single non-zero digit (weekday); "0" is already Sunday
        if (daySuffix.length != 1) return null
        val dayNum = daySuffix.toIntOrNull() ?: return null
        if (dayNum < 1 || dayNum > 6) return null
        // Trinity Sunday and the Holy Family stand over a Sunday whose own
        // Mass the ferias repeat: the 1st after Pentecost, the one within
        // the octave of the Epiphany.
        return when (val sunday = temporal.substring(0, dashIdx + 1) + "0") {
            "pent01-0", "epi1-0" -> "${sunday}a"
            else -> sunday
        }
    }

    /**
     * Resolves a `rule.commune` redirect on a stub entry. Mirrors the iOS
     * implementation (Introibo/Data/ContentStore.swift). See that file for
     * the full doc-comment, including the suppression rule that blocks
     * abolished-octave bleed-through (e.g., 1962 ferias inside the former
     * Sacred Heart octave must NOT inherit Sacred Heart Mass propers).
     */
    private fun resolveCommuneRedirect(
        key: String,
        ordo: OrdoEntry,
        rite: MissalRite = MissalRite.RITE_1962,
        ferialRepeat: Boolean = false,
        depth: Int = 0,
    ): MassProper? {
        if (depth >= 4) return null
        val stub = missalTempora[key] ?: missalSanctoral[key]
        val target = stub?.rule?.commune
        if (target.isNullOrEmpty()) return null

        val parts = target.split('/', limit = 2)
        val section = if (parts.size == 2) parts[0] else ""
        val bareKey = if (parts.size == 2) parts[1] else target

        if (section.isEmpty() && bareKey.startsWith("C") && bareKey.getOrNull(1)?.isDigit() == true) {
            return null
        }

        val lowerKey = bareKey.lowercase()

        // Helper: take a resolved target's Mass propers but suppress the inheritance
        // if the ordo says the day is a ferial whose liturgical name has no lexical
        // overlap with the target's officium (i.e., the redirect points at a feast
        // that this rite does not observe on this date).
        fun gated(targetKey: String, entry: MissalProperEntry?): MassProper? {
            if (entry == null) return null
            if (redirectShouldBeSuppressed(ordo.name, entry.officium)) return null
            // The stub's own Glória, Credo and preface stand (Our Lady's
            // Saturday: the Glória and her preface over the Commune's none).
            // A feria sent to its Sunday repeats that Mass as a feria.
            val repeat = ferialRepeat || (isFerialName(ordo.name) && isSundayKey(targetKey))
            return entry.toMassProper(targetKey, ordo, rite, stubRule = stub?.rule, ferialRepeat = repeat)
        }

        when (section) {
            "Sancti" -> {
                gated(bareKey, missalSanctoral[bareKey])?.let { return it }
                resolveCommuneRedirect(bareKey, ordo, rite, ferialRepeat, depth + 1)?.let { return it }
            }
            "Tempora" -> {
                gated(lowerKey, missalTempora[lowerKey])?.let { return it }
                resolveCommuneRedirect(lowerKey, ordo, rite, ferialRepeat, depth + 1)?.let { return it }
            }
            else -> {
                gated(lowerKey, missalTempora[lowerKey])?.let { return it }
                gated(bareKey, missalSanctoral[bareKey])?.let { return it }
                resolveCommuneRedirect(lowerKey, ordo, rite, ferialRepeat, depth + 1)?.let { return it }
                resolveCommuneRedirect(bareKey, ordo, rite, ferialRepeat, depth + 1)?.let { return it }
            }
        }
        return null
    }

    // ---- Commune-redirect suppression heuristic ----

    /**
     * Returns true iff the ordo's day-name has a ferial shape AND it shares no
     * significant lexical signal with the redirect target's officium. In that
     * case the redirect is deemed inapplicable for this rite-date and should be
     * suppressed (caller will fall through to the next resolution step,
     * eventually returning null if no other Mass is available).
     */
    private fun redirectShouldBeSuppressed(ordoName: String, targetOfficium: String?): Boolean {
        if (targetOfficium.isNullOrEmpty()) return false
        val lowerName = ordoName.lowercase()
        val isFerial = lowerName.startsWith("feria ") || lowerName.startsWith("sabbato ")
        if (!isFerial) return false
        val nameTokens = significantTokens(ordoName)
        val targetTokens = significantTokens(targetOfficium)
        if (nameTokens.isEmpty() || targetTokens.isEmpty()) return false
        // Latin inflection tolerance: treat tokens as matching when their
        // longest common prefix is >= 5 chars (e.g. "septuagesima" ~ "septuagesimæ",
        // "epiphaniam" ~ "epiphaniæ").
        for (n in nameTokens) {
            for (t in targetTokens) {
                if (commonPrefixLength(n, t) >= 5) return false
            }
        }
        return true
    }

    private fun commonPrefixLength(a: String, b: String): Int {
        val limit = minOf(a.length, b.length)
        var i = 0
        while (i < limit && a[i] == b[i]) i++
        return i
    }

    private fun significantTokens(s: String): List<String> {
        val lower = s.lowercase()
        val out = mutableListOf<String>()
        val current = StringBuilder()
        for (ch in lower) {
            if (ch.isLetter()) {
                current.append(ch)
            } else {
                if (current.isNotEmpty()) { out.add(current.toString()); current.setLength(0) }
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        val romanRegex = Regex("^[ivxlcdm]+$")
        return out.filter { tok ->
            when {
                tok.length < 4 -> false
                tok in redirectSignalStopWords -> false
                romanRegex.matches(tok) -> false
                else -> true
            }
        }
    }

    /**
     * Words that are too generic to count as a liturgical "signal" when
     * comparing the ordo's day-name to a redirect target's officium. These
     * are calendar / structural words ("Feria", "Hebdomadam", …) that would
     * match across unrelated formularies and produce false positives.
     */
    private val redirectSignalStopWords: Set<String> = setOf(
        "feria", "sabbato", "dominica", "die", "dies", "infra", "post",
        "hebdomadam", "hebdomadæ", "hebdomadae", "octava", "octavam",
        "octavæ", "octavae", "festo", "festum", "commemoratio", "in",
        "ad", "ac", "et", "de", "sub", "sancti", "sanctae", "sanctæ"
    )

    private fun inheritedTemporalKey(key: String, rite: MissalRite): String? {
        // Ascension octave (Pasc5-5 through Pasc6-4) inherits from Pasc5-4.
        // The octave exists only in the pre-1955 books; 1955/1962 ferias in
        // that range keep their own (per-annum) formulary.
        if (rite != MissalRite.PRE_1955) return null
        val ascensionOctave = setOf(
            "pasc5-5", "pasc5-6", "pasc6-0", "pasc6-1",
            "pasc6-2", "pasc6-3", "pasc6-4"
        )
        if (key in ascensionOctave) return "pasc5-4"
        return null
    }

    fun hour(slug: String): Hour? =
        hours.firstOrNull { it.slug == slug }

    /**
     * [list] with the Office of the Dead's template filled with the 1962 book
     * in the applied vernacular — what search, the link graph and anchored
     * links index. The reader is shown the book of their Office form
     * ([officeOfTheDead]); [DeadOffice.anchor] carries an anchor across.
     */
    private fun withOfficeOfTheDead(list: List<Hour>): List<Hour> = list.map { h ->
        if (h.slug != DeadOffice.SLUG) h
        else deadOffice.hour(h, MissalRite.RITE_1962.rawValue, appliedVernacular, java.time.LocalDate.now()) ?: h
    }

    /** The Office of the Dead of the book the reader prays (the Monastic Breviary's, else the Roman book of [rite]) on [date]. */
    fun officeOfTheDead(rite: MissalRite = MissalRite.RITE_1962, date: java.time.LocalDate = java.time.LocalDate.now()): Hour? {
        val template = hour(DeadOffice.SLUG) ?: return null
        return deadOffice.hour(template, DeadOffice.book(rite, officeForm), appliedVernacular, date)
    }

    fun hourForToday(slug: String, rite: MissalRite = MissalRite.RITE_1962): Hour? {
        return try {
            val today = java.time.LocalDate.now()
            // A votive office outside the daily cursus: the same text every day.
            if (slug == DeadOffice.SLUG) return officeOfTheDead(rite, today)
            // The Monastic Breviary for the dates its table covers; the Roman
            // Office (under the Missal rite) outside them.
            if (officeForm == com.lampstandhq.introibo.storage.settings.OfficeForm.MONASTIC_1963) {
                monasticHourForDate(slug, today)?.let { return it }
            }
            hourForDate(slug, today, rite)
        } catch (t: Throwable) {
            // Log but don't crash — mirrors load()'s philosophy. A data edge
            // case in one day's Office must not take down the whole app.
            android.util.Log.e("INTROIBO_OFFICE", "hourForToday failed for slug=$slug", t)
            null
        }
    }

    /** The 1963 Monastic Breviary's hour for [date] in the current vernacular, or null outside its table. */
    internal fun monasticHourForDate(slug: String, date: java.time.LocalDate): Hour? {
        allSoulsHourForDate(slug, date, "monastic")?.let { return it }
        val template = hour(slug) ?: return null
        return monasticOffice.hour(template, date, appliedVernacular)
    }

    /**
     * DO's page for [slug] on [date] in [book] where it is an hour of All Souls
     * (or the Compline of the Dead on its eve), in the current vernacular; null
     * on every other day and hour, which are assembled.
     */
    internal fun allSoulsHourForDate(slug: String, date: java.time.LocalDate, book: String): Hour? {
        val template = hour(slug) ?: return null
        return allSoulsOffice.hour(template, book, date, appliedVernacular)
    }

    /** Whether the Monastic Breviary's table covers [date]. */
    fun monasticCovers(date: java.time.LocalDate): Boolean = monasticOffice.covers(date)

    /**
     * The full office pipeline for any [date] (assembly + proper layers +
     * commemoration). Throws on data edge cases — hourForToday catches; the
     * QA sweep wants the exception.
     */
    internal fun hourForDate(slug: String, date: java.time.LocalDate, rite: MissalRite = MissalRite.RITE_1962): Hour? {
        if (slug == DeadOffice.SLUG) return officeOfTheDead(rite, date)
        // All Souls: DO's own page (AllSoulsOffice)
        allSoulsHourForDate(slug, date, rite.rawValue)?.let { return it }
        val template = hour(slug) ?: return null
        // Build the context with the caller's rite — ctx.properSlug feeds the
        // Preces Feriales gate in OfficeAssembler (iOS reads the rite here too).
        val ctx = LiturgicalContext.forDate(date, rite = rite)
        val ordo = ordoForDate(ctx.date, rite)
        // Divinum Officium's rubrics: the variable parts, the Matins
        // structure, the preces, and (at Vespers/Compline) the concurrence
        // with the following day's office.
        val tomorrowOrdo = ordoForDate(date.plusDays(1), rite)
        val resolution = officeRubrics.resolve(slug, date, ctx.dayOfWeek, ordo, tomorrowOrdo, rite)
        val vespersOfFollowing = resolution != null && resolution.vespera == 1
        val layerOrdo = if (vespersOfFollowing) tomorrowOrdo else ordo
        val effectiveDate = if (vespersOfFollowing) date.plusDays(1) else date
        // Festal (Sunday) psalm scheme at Lauds & Vespers belongs to I/II
        // class feasts only (rank >= 5). Since Divino Afflatu (1911) — and in
        // the 1962 books — III class feasts and ferias pray the psalms of the
        // occurring weekday. The old rank >= 2.0 gate wrongly gave most
        // weekdays the Sunday psalms.
        // 1955/pre-1955 keep the Divino Afflatu rule: every double and
        // semidouble (rank >= 3) prays the festal scheme; 1962 restricts it
        // to I/II class (rank >= 5).
        // Privileged ferias (Ash Wednesday, Ember days, the January ferias)
        // carry HIGH ranks so the calendar wins precedence with them — but
        // their OFFICE is still ferial: weekday psalms, one nocturn, ferial
        // preces. Detect them by name, not rank. The Triduum is excepted:
        // its Matins (Tenebrae) keeps three nocturns.
        val isTriduum = ctx.temporalKey in setOf("quad6-4", "quad6-5", "quad6-6")
        val ferialOffice = ordo == null || (
            ordo.winner == "temporal" && !isTriduum &&
                (ordo.name.startsWith("Feria") || ordo.name.startsWith("Sabbato") ||
                    ordo.name.startsWith("Die "))
            )

        val festalThreshold = if (rite == MissalRite.RITE_1962) 5.0 else 3.0
        val isFestal = !ferialOffice && (ordo?.rank?.let { it >= festalThreshold } ?: false)
        // Compline keeps the Sunday psalms only on Sundays and I/II-class
        // feasts (rank >= 5); III class and below use the ferial Compline.
        val festalCompline = ctx.isSunday ||
            (!ferialOffice && (ordo?.rank?.let { it >= 5.0 } ?: false))
        // The Little Hours keep the Sunday psalms (Ps 118) only on Sundays
        // and I-class feasts (rank >= 6); all else uses the ferial psalms.
        val festalLittleHours = ctx.isSunday ||
            (!ferialOffice && (ordo?.rank?.let { it >= 6.0 } ?: false))

        // Matins (1960 rubrics): 3 nocturns / 9 lessons only for I- and II-class
        // feasts (sanctoral rank >= 5, or a temporal I-class feast on a weekday
        // such as Corpus Christi). All Sundays, III-class feasts, and ferias use
        // a single nocturn of 9 psalms and 3 lessons.
        val isClassIorII = when {
            ordo == null -> false
            // A ferial office is one nocturn no matter how privileged the
            // feria's precedence rank is (Ash Wednesday, Ember days).
            ferialOffice -> false
            // Pre-1960 rubrics: all doubles/semidoubles (rank >= 3) and all
            // Sundays have 3 nocturns / 9 lessons; only ferias and simples
            // use the single nocturn.
            rite != MissalRite.RITE_1962 && (ordo.rank >= 3.0 || ctx.isSunday) -> true
            ordo.winner == "sanctoral" && ordo.rank >= 5.0 -> true
            ordo.rank >= 6.0 && !ctx.isSunday -> true
            else -> false
        }
        val matinsNocturns = if (isClassIorII) 3 else 1
        val matinsTeDeum = computeMatinsTeDeum(ctx, ordo, rite)

        // Last-resort day collect: the day's Mass collect via the Missal
        // pipeline, whose resolution (preceding Sunday, stub redirects,
        // resumed Sundays, early-January ferias) is the app's single source
        // of truth for "the collect of the day".
        val fallbackCollect = properForDate(effectiveDate, rite)?.collect?.let { c ->
            Hour.Part(type = "collect", label = uiString("missal.part.collect", "Collect"), lat = c.lat, eng = c.eng, variationKey = "oratio")
        }

        OfficeFrame.paterAveCredo = hours.firstOrNull { it.slug == "laudes" }?.parts?.firstOrNull { it.type == "pater" }
        // The frame's own texts (Glória Patri, the collects' conclusions, Deo grátias) in the
        // reader's vernacular where the overlay has them; null in English.
        OfficeFrame.vernacular = if (officeTextsES.isEmpty()) null else { lat -> officeVernacularLine(lat) }
        var assembled = officeAssembler.assemble(template, ctx, isFestal, festalCompline, festalLittleHours, matinsNocturns, matinsTeDeum, rite, fallbackCollect, ferialOffice, primeMartyrology, resolution, if (vespersOfFollowing) tomorrowOrdo?.temporal else null)
        val matinsNocturnsEff = resolution?.nocturns ?: matinsNocturns
        // The first nocturn's lessons and responsories as the assembler laid
        // them (the Scripture of the day, or the Sunday's own), before the
        // saint's layers: the 1960 contractions below draw on them.
        val baseLessons: Map<String, Hour.Part> = if (template.slug == "matutinum") {
            assembled.parts.filter { Regex("^(lectio|responsory)[1-3]$").matches(it.variationKey ?: "") }.associateBy { it.variationKey!! }
        } else emptyMap()

        // Every layered dict goes through the hour-aware semantic remap
        // (canticle antiphons vs. nocturn slots, psalm-antiphon lists,
        // versicle numbering, spelling aliases) — the raw DO keys collide
        // with the template's variationKeys and would otherwise silently
        // miss (or worse, land on the wrong slot).
        fun layer(overrides: Map<String, Hour.Part>) {
            val remapped = OfficeAssembler
                .remapProperOverrides(overrides, template.slug)
                .toMutableMap()
            if (resolution != null) {
                remapped.keys.filter { OfficeRubrics.ownedKey(it) }.forEach { remapped.remove(it) }
                if ("oratio" in resolution.overrides) remapped.remove("oratio")
            }
            // 1960 rubrics: a III-class feast's Matins has ONE nocturn — two
            // Scripture lessons of the feria and the saint's contracted
            // legend as the third. DO ships the contraction as Lectio94 /
            // Lectio93; failing that, join the legend lessons 4-6. Without
            // this, the saint's lessons target the lectio4-9 slots that the
            // 1-nocturn structure no longer has.
            if (template.slug == "matutinum" && matinsNocturnsEff == 1 &&
                "lectio3" !in remapped
            ) {
                contractedLesson(remapped)?.let { remapped["lectio3"] = it }
            }
            assembled = applyProperOverrides(assembled, remapped)
        }

        // Matins: the lessons follow the office Divinum Officium's precedence
        // chose (its psalms, antiphons and collect already do) whenever the
        // app's data carries that office; the app's own calendar otherwise.
        // The two differ on the days the older books transfer or keep a
        // feast the app's calendar does not (St Andrew on Dec 1 2025 in the
        // pre-1955 books, a semidouble on an Advent feria).
        val doPick = resolution?.takeIf { it.fromDO && template.slug == "matutinum" }?.office?.let { o ->
            val k = o.key.lowercase()
            when {
                o.sanctoral && o.key in sanctoralPropers -> LayerPick(true, o.key, null)
                o.sanctoral && o.key.take(5) in sanctoralPropers -> LayerPick(true, o.key.take(5), null)
                !o.sanctoral && k in officeAssembler.temporalPropers -> LayerPick(false, k, k)
                else -> null
            }
        }
        val pick = doPick ?: layerOrdo?.let { LayerPick(it.winner == "sanctoral", it.winnerKey, it.temporal) }
        if (pick != null) {
            if (pick.sanctoral) {
                // Office layering (each later layer wins): commune fallback,
                // then a borrowed feast's Office (`ex Sancti/...`), then the
                // saint's own proper on top.
                val key = pick.key
                val code = saintCommune[key] ?: saintCommune[key.take(5)]
                if (code != null) {
                    // A Common's variant (C5-1, C4b, C2a-1) carries only what
                    // differs from its Common; the Common itself (its
                    // responsories, its homily) layers first.
                    val baseCode = Regex("^C\\d+").find(code)?.value
                    if (baseCode != null && baseCode != code) communeOffice[baseCode]?.let { layer(it) }
                    communeOffice[code]?.let { layer(it) }
                }
                val inheritSource = saintOfficeInherit[key] ?: saintOfficeInherit[key.take(5)]
                val inherited = inheritSource?.let { sanctoralPropers[it] }
                if (inherited != null) {
                    layer(inherited)
                }
                val saint = sanctoralPropers[key]
                if (saint != null) {
                    layer(saint)
                }
                // Pre-1955 old-rite variant of the saint's Office ("<key>o"),
                // e.g. the festive Epiphany-octave lessons the 1960 books
                // reduced to ferial commemorations.
                if (rite == MissalRite.PRE_1955) {
                    val oSaint = sanctoralPropers[key + "o"]
                    if (oSaint != null) {
                        layer(oSaint)
                    }
                }
            } else {
                val temporalKey = pick.temporal
                if (temporalKey != null) {
                    var tempOverrides = officeAssembler.temporalPropers[temporalKey]
                    // August to November: the month-week Scripture keeps the
                    // first nocturn (a resumed Sunday after Epiphany carries
                    // its January lessons, which must not come back here).
                    if (tempOverrides != null && template.slug == "matutinum") {
                        OfficeAssembler.monthdayKey(ctx.date, rite)?.let { officeAssembler.temporalPropers[it] }?.let { md ->
                            tempOverrides = OfficeAssembler.withMonthdayScripture(tempOverrides!!, md)
                        }
                    }
                    if (tempOverrides != null) {
                        layer(tempOverrides)
                    }
                }
            }
        }

        // Pre-1955 old-rite Office variants: DO ships "<key>o" overlays (extra
        // Matins lessons etc. for the octaves the later books suppressed).
        // Layer them over the base temporal content.
        if (rite == MissalRite.PRE_1955) {
            val oKey = ctx.temporalKey?.let { it + "o" }
            val oOverrides = oKey?.let { officeAssembler.temporalPropers[it] }
            if (oOverrides != null) {
                layer(oOverrides)
            }
        }

        // 1960 rubrics, one-nocturn Matins: DO's choice of lessons and responsories.
        if (template.slug == "matutinum" && matinsNocturnsEff == 1 && resolution != null && rite == MissalRite.RITE_1962) {
            lessons1960(resolution.office, baseLessons)?.let { assembled = applyProperOverrides(assembled, it) }
        }
        // The lessons and responsories Divinum Officium itself prints for the
        // day, wherever the table carries the date: the Scripture occurrens,
        // the Commons' homilies, contracted and transferred lessons, the
        // ninth lesson of a commemorated office are DO's choice, not a rule
        // re-derived here. The layering above remains for other dates.
        if (template.slug == "matutinum") {
            val key = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)
            officeLessons().days[rite.rawValue]?.get(key)?.let { assembled = applyDoLessons(assembled, it) }
        }
        // The Te Deum stands in place of the last responsory: DO adds no
        // responsory to the lesson the Te Deum follows (any book, 1 or 3 nocturns).
        if (template.slug == "matutinum") {
            val td = assembled.parts.indexOfFirst { it.type == "canticle" && (it.label ?: "").contains("Te Deum") }
            if (td > 0 && assembled.parts[td - 1].type == "responsory") {
                assembled = assembled.copy(parts = assembled.parts.filterIndexed { i, _ -> i != td - 1 })
            }
        }

        // Dec 17-23 ("O Antiphon" days): override the Little Hours antiphons
        // with date-specific ones (these change daily, unlike the per-week
        // Advent antiphons applied by the temporal key above).
        if (ctx.season == LiturgicalSeason.ADVENT &&
            ctx.date.monthValue == 12 && ctx.date.dayOfMonth in 17..23) {
            val dateOverrides = officeAssembler.temporalPropers["adv-12-${ctx.date.dayOfMonth}"]
            if (dateOverrides != null) {
                layer(dateOverrides)
            }
        }

        // Commemoration of the concurring office: its antiphon, versicle and
        // collect follow the collect of the day at Lauds (all rites) and at
        // Vespers in the pre-1960 rites, which kept most Vespers
        // commemorations. This is how a suppressed feria, a commemorated
        // saint, or an octave day stays present in the day's office.
        val commemKey = ordo?.commemoration
        if (resolution != null && resolution.fromDO && (template.slug == "laudes" || template.slug == "vesperae")) {
            // Divinum Officium's commemorations for the hour, in its order
            // (the concurrent office, the Sundays, then by rank).
            for (data in officeRubrics.commemorationsFor(template.slug, date, rite, resolution).reversed()) {
                assembled = insertCommemoration(assembled, data, template.slug)
            }
        } else if (!commemKey.isNullOrEmpty() &&
            (template.slug == "laudes" ||
                (template.slug == "vesperae" && rite != MissalRite.RITE_1962))
        ) {
            val commemData = sanctoralPropers[commemKey]
                ?: officeAssembler.temporalPropers[commemKey]
            if (commemData != null) {
                // A commemorated temporal feria (e.g. the Advent feria on a
                // III-class feast) has no collect of its own — it repeats
                // the Sunday's, like the feria's office would.
                val effective = if ("oratio" in commemData) {
                    commemData
                } else {
                    val sundayOratio = OfficeAssembler.precedingSundayKey(commemKey)
                        ?.let { officeAssembler.temporalPropers[it]?.get("oratio") }
                    if (sundayOratio != null) commemData + ("oratio" to sundayOratio) else commemData
                }
                assembled = insertCommemoration(assembled, effective, template.slug)
            }
        }

        // Vespers in concurrence: the commemoration of the office that yielded
        // (its Magnificat antiphon, versicle and collect after the collect).
        val concurrent = resolution?.commemoration
        if (concurrent != null && template.slug == "vesperae" && !resolution.fromDO) {
            val data = HashMap<String, Hour.Part>(officeRubrics.commemorationData(
                "${if (concurrent.sanctoral) "sancti" else "tempora"}:${concurrent.key}", template.slug, date, rite,
                if (resolution.commemorationVespera == 1) 1 else 3))
            if ("oratio" !in data && !concurrent.sanctoral) {
                OfficeAssembler.precedingSundayKey(concurrent.key)
                    ?.let { officeAssembler.temporalPropers[it]?.get("oratio") }
                    ?.let { data["oratio"] = it }
            }
            if ("oratio" !in data) {
                properForDate(concurrent.date, rite)?.collect?.let { c ->
                    data["oratio"] = Hour.Part(type = "collect", label = "Oratio", lat = c.lat, eng = c.eng, variationKey = "oratio")
                }
            }
            assembled = insertCommemoration(assembled, data, template.slug)
        }

        // The fixed frame DO prints around the texts (Glória Patri, Orémus and
        // the conclusions, the Pater of the older books, the ends of the hours)
        // — after the commemorations and every other layer, before the Spanish.
        assembled = assembled.copy(parts = OfficeFrame.apply(assembled.parts, OfficeFrame.Ctx(template.slug, rite, ctx.dayOfWeek, resolution?.office,
            resolution?.lessons ?: 3, resolution?.nocturns ?: 1, resolution?.special != null, template)))
        val finished = stripNameMarks(applyDoxology(applyOfficeSpanish(applyOfficeEnglishGaps(assembled)), resolution, date, ctx.dayOfWeek, rite))
        return finished.copy(parts = OfficeFinish.apply(finished.parts, template.slug, rite, resolution?.office, appliedVernacular.rawValue))
    }

    /** The rubrics engine's Spanish lookups: the templated collects and
     *  antiphons (the "N." still in them) and the saints' Spanish names. */
    private fun wireOfficeSpanish() {
        officeRubrics.spanishText = if (officeTextsES.isEmpty()) null else { lat -> officeTextsES[officeNorm(lat)] }
        officeRubrics.spanishName = if (officeNamesES.isEmpty()) null else { lat -> officeNamesES[lat.trim()] }
    }

    /** The key of office_texts_es.json: NFC, <br>/~ as spaces, whitespace collapsed. */
    private fun officeNorm(t: String): String =
        java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFC)
            .replace(Regex("<br\\s*/?>"), " ").replace("~", " ").replace('\u00a0', ' ')
            .replace(Regex("\\s+"), " ").trim()

    /** English where an hour's part has none, or only its Latin. */
    private fun applyOfficeEnglishGaps(hour: Hour): Hour {
        val texts = officeTextsEN
            ?: (try { load<Map<String, String>>("office_texts_en.json") } catch (_: Exception) { null } ?: emptyMap())
                .also { officeTextsEN = it }
        if (texts.isEmpty()) return hour
        fun missing(lat: String?, eng: String?): Boolean =
            !lat.isNullOrBlank() && (eng.isNullOrBlank() || officeNorm(eng) == officeNorm(lat))
        fun en(lat: String?): String? = lat?.let { texts[officeNorm(it)] }
        return hour.copy(parts = hour.parts.map { p ->
            val e = if (missing(p.lat, p.eng)) en(p.lat) else null
            val eR = if (missing(p.latR, p.engR)) en(p.latR) else null
            val eA = if (missing(p.antiphonLat, p.antiphonEng)) en(p.antiphonLat) else null
            val vs = p.verses?.let { list ->
                var hit = false
                val out = list.map { v -> (if (missing(v.lat, v.eng)) en(v.lat) else null)?.let { hit = true; v.copy(eng = it) } ?: v }
                if (hit) out else null
            }
            if (e == null && eR == null && eA == null && vs == null) p
            else p.copy(eng = e ?: p.eng, engR = eR ?: p.engR, antiphonEng = eA ?: p.antiphonEng, verses = vs ?: p.verses)
        })
    }

    /** The Spanish of every Latin text of the hour that the overlay knows
     *  (the parts the rubrics assemble carry English from Divinum Officium). */
    /** The overlay's vernacular for one Latin line, its ℣./℟. mark kept; the asterisk optional. */
    private fun officeVernacularLine(lat: String): String? {
        val mark = Regex("^(℟\\.br\\.|℟\\.|℣\\.)\\s*")
        fun look(l: String): String? {
            officeTextsES[officeNorm(l)]?.let { return it }
            val m = mark.find(l.trim()) ?: return null
            val e = officeTextsES[officeNorm(l.trim().substring(m.range.last + 1))] ?: return null
            return m.groupValues[1] + " " + mark.replace(e, "")
        }
        return look(lat) ?: look(lat.replace(Regex("\\s*\\*\\s*"), " "))
    }

    private fun applyOfficeSpanish(hour: Hour): Hour {
        if (officeTextsES.isEmpty()) return hour
        val mark = Regex("^(℟\\.br\\.|℟\\.|℣\\.|Ant\\.)\\s*")
        val alleluia = Regex("(?:,?\\s*[Aa]llel[úu][ij]a\\.?)+\\s*$")
        fun bare(l: String): String? {
            officeTextsES[officeNorm(l)]?.let { return it }
            // the rubrics prefix ℣./℟. at render time: look the bare line up
            val m = mark.find(l.trim()) ?: return null
            val e = officeTextsES[officeNorm(l.trim().substring(m.range.last + 1))] ?: return null
            return m.groupValues[1] + " " + mark.replace(e, "")
        }
        fun one(l: String): String? {
            bare(l)?.let { return it }
            // Paschaltide appends ", allelúja" to versicles and antiphons
            val m = alleluia.find(l) ?: return null
            if (m.range.first == 0) return null
            val n = Regex("[Aa]llel").findAll(m.value).count()
            val head = l.substring(0, m.range.first).trimEnd(' ', ',', '.', ';', ':')
            val e = bare(head) ?: bare("$head.") ?: return null
            val word = if (appliedVernacular == VernacularLanguage.FRENCH) "alléluia" else "aleluya"
            return e.trimEnd(' ', ',', '.', ';', ':') + ", " + List(n) { word }.joinToString(", ") + "."
        }
        fun es(lat: String?): String? {
            if (lat == null) return null
            one(lat)?.let { return it }
            // seasonal recombinations (an Advent versicle in the ordinary
            // responsory): every line on its own, or nothing
            val lines = lat.split("\n")
            if (lines.size < 2) return null
            val out = ArrayList<String>(lines.size)
            for (l in lines) {
                if (l.isBlank()) { out.add(""); continue }
                out.add(one(l) ?: return null)
            }
            return out.joinToString("\n")
        }
        return hour.copy(parts = hour.parts.map { p ->
            val e = es(p.lat); val eR = es(p.latR); val eA = es(p.antiphonLat)
            // the preces and litanies keep their versicles as verses
            val vs = p.verses?.let { list ->
                var hit = false
                val out = list.map { v -> es(v.lat)?.let { hit = true; v.copy(eng = it) } ?: v }
                if (hit) out else null
            }
            if (e == null && eR == null && eA == null && vs == null) p
            else p.copy(eng = e ?: p.eng, engR = eR ?: p.engR, antiphonEng = eA ?: p.antiphonEng, verses = vs ?: p.verses)
        })
    }

    /**
     * Whether the Te Deum is said at Matins (1960 rubrics). Said on Sundays
     * (per-annum and Septuagesima), on all feasts (III class and above), and on
     * days of the Christmas/Easter/Pentecost seasons and their octaves; omitted
     * on ordinary ferias and on all Advent and Lent/Passion days -- except
     * feasts, which keep it even in penitential seasons.
     */
    private fun computeMatinsTeDeum(ctx: LiturgicalContext, ordo: OrdoEntry?, rite: MissalRite = MissalRite.RITE_1962): Boolean {
        // Pre-1960 rubrics: octave days and other festive temporal winners
        // (rank >= 3) also say the Te Deum, not just sanctoral feasts.
        val isFeast = (ordo?.winner == "sanctoral" && (ordo.rank) >= 3.0) ||
            (rite != MissalRite.RITE_1962 && (ordo?.rank ?: 0.0) >= 3.0)
        // Pre-Lent (Septuagesima) counts as penitential for the Te Deum:
        // it is omitted on those Sundays through Lent, kept on feasts.
        val penitential = ctx.season == LiturgicalSeason.ADVENT ||
            ctx.season == LiturgicalSeason.LENT ||
            ctx.season == LiturgicalSeason.PASSION ||
            ctx.temporalKey?.startsWith("quadp") == true
        if (penitential) return isFeast
        if (ctx.isSunday) return true
        if (isFeast) return true
        if (ctx.season == LiturgicalSeason.EASTER || ctx.season == LiturgicalSeason.CHRISTMAS) return true
        return false
    }

    private fun applyProperOverrides(hour: Hour, overrides: Map<String, Hour.Part>): Hour {
        val updatedParts = hour.parts.map { part ->
            val key = part.variationKey
            // Base part: a direct full-part override (rekeyed onto the
            // template's slot so later layers can still address it), else
            // the existing part. (The Triduum supplies both a replacement
            // psalm and its proper antiphon, so apply the antiphon on top of
            // the replacement.)
            val base = if (key != null) {
                (overrides[key] ?: part).copy(variationKey = key)
            } else {
                part
            }
            // Proper per-psalm antiphons: set antiphonLat/antiphonEng on the
            // psalm part without discarding the psalm text/ref. Mapping
            // shared with OfficeAssembler.
            if (key != null) {
                val antKey = OfficeAssembler.PSALM_TO_ANTIPHON_KEY[key]
                val antPart = if (antKey != null) overrides[antKey] else null
                if (antPart != null) {
                    return@map base.copy(antiphonLat = antPart.lat, antiphonEng = antPart.eng)
                }
            }
            if (key != null && overrides.containsKey(key)) return@map base
            // The Little Chapter is shared across Lauds, Terce, and Vespers;
            // inherit capitulum_laudes when those slots have no explicit override.
            if ((key == "vesperae.capitulum" || key == "tertia.capitulum") &&
                overrides.containsKey("capitulum_laudes")) {
                return@map overrides["capitulum_laudes"]!!
            }
            // Prime and Compline collects are invariable: never let a
            // type-keyed "collect" override reach them.
            if (part.type == "collect" && overrides.containsKey("collect") &&
                !OfficeAssembler.isInvariableCollectKey(key)) {
                return@map overrides["collect"]!!
            }
            part
        }
        return hour.copy(parts = updatedParts)
    }

    /** QA seam: the collect texts the saint's layers could supply (proper +
     *  pre-1955 "o" variant), or null when the entry carries no collect. */
    internal fun sanctoralOratioForQA(winnerKey: String, rite: MissalRite): List<String>? {
        val texts = listOfNotNull(
            sanctoralPropers[winnerKey]?.get("oratio")?.lat,
            if (rite == MissalRite.PRE_1955) {
                sanctoralPropers[winnerKey + "o"]?.get("oratio")?.lat
            } else {
                null
            },
        )
        return texts.ifEmpty { null }
    }

    /** QA seam: whether commemoration data exists with a resolvable collect. */
    internal fun commemorationHasOratioForQA(key: String): Boolean {
        val data = sanctoralPropers[key] ?: officeAssembler.temporalPropers[key] ?: return false
        if ("oratio" in data) return true
        return OfficeAssembler.precedingSundayKey(key)
            ?.let { officeAssembler.temporalPropers[it]?.containsKey("oratio") } == true
    }

    /** A hymn as office_doxologies.json keys it: its first two lines, lowercase, no accents or punctuation. */
    private fun hymnKey(hymn: String): String {
        val two = hymn.split("\n").filter { it.isNotBlank() }.take(2).joinToString(" ")
        val s = java.text.Normalizer.normalize(two.lowercase(), java.text.Normalizer.Form.NFD)
            .filter { it.code !in 0x0300..0x036F }.replace("æ", "ae").replace("œ", "oe")
        return s.replace(Regex("[^a-z ]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    /**
     * The older books change the last stanza of certain hymns with the
     * feast or season (Christmastide, Paschaltide, feasts of Our Lady...):
     * DO marks those hymns, and its doxology routine names the stanza.
     * Applied after the Spanish overlay, which finds a hymn by its whole
     * Latin text; the vernacular stanza is the doxology's own Spanish.
     */
    private fun applyDoxology(hour: Hour, res: OfficeRubrics.Resolution?, date: java.time.LocalDate, dow: Int, rite: MissalRite): Hour {
        if (res == null || rite == MissalRite.RITE_1962 || hour.parts.none { it.type == "hymn" }) return hour
        val (name, special) = officeRubrics.doxology(res, date, dow, rite)
        val table = officeDoxologies()
        val overlay = appliedVernacular != VernacularLanguage.ENGLISH
        val lat: String; val ver: String
        if (special != null) {
            lat = special.lat?.removePrefix("*")?.trim() ?: return hour
            ver = (if (overlay) officeTextsES[officeNorm(lat)] else null) ?: special.eng?.removePrefix("*")?.trim() ?: lat
        } else {
            val d = table.doxologies[name ?: return hour] ?: return hour
            lat = d.lat
            ver = when (appliedVernacular) {
                VernacularLanguage.SPANISH -> d.es
                VernacularLanguage.FRENCH -> d.fr ?: d.eng
                else -> d.eng
            }
        }
        fun swap(text: String, dox: String, stanzas: Int = 1): String {
            var i = text.length
            repeat(stanzas) { i = text.lastIndexOf("\n\n", i - 1).takeIf { it >= 0 } ?: return text }
            return text.substring(0, i + 2) + dox
        }
        return hour.copy(parts = hour.parts.map { p ->
            val l = p.lat
            if (p.type != "hymn" || l == null || hymnKey(l) !in table.starred) p
            else {
                // a translation that gives the doxology two stanzas (DO's English of Beáta nobis gáudia) loses both
                val extra = maxOf(0, (p.eng?.split("\n\n")?.size ?: 0) - l.split("\n\n").size)
                p.copy(lat = swap(l, lat), eng = p.eng?.let { swap(it, ver, 1 + extra) })
            }
        })
    }

    private val NAME_MARK = Regex("!?(\\s)r\\. N\\.")

    /**
     * Divinum Officium writes a name to be supplied as "r. N." (its marker
     * for a red N.); the hours print it as plain "N." ("Pontífice nostro
     * N.", "blessed N. and all the Saints"), and it brackets a vowel elided
     * in singing ("Cum Patr[e], et almo Spíritu"), which the hymns print
     * plain. Last of all, so the Spanish overlay still finds the texts by
     * their Latin as DO has it.
     */
    private fun stripNameMarks(hour: Hour): Hour {
        fun f(t: String?): String? = if (t != null && t.contains("r. N.")) NAME_MARK.replace(t, "$1N.") else t
        fun elided(p: Hour.Part) = p.type == "hymn" && p.lat?.contains('[') == true
        if (hour.parts.none { p -> elided(p) || listOf(p.lat, p.eng, p.latR, p.engR).any { it?.contains("r. N.") == true } }) return hour
        return hour.copy(parts = hour.parts.map { p ->
            val lat = if (elided(p)) ELISION.replace(p.lat!!, "$1") else p.lat
            p.copy(lat = f(lat), eng = f(p.eng), latR = f(p.latR), engR = f(p.engR))
        })
    }
    private val ELISION = Regex("\\[(\\p{L}{1,2})\\]")

    private val LESSON_SLOT = Regex("^(lectio|responsory)([1-9])$")

    /**
     * Sets every lesson and responsory slot of Matins from [row] (one
     * `[lesson, responsory]` pair of indexes into the lesson texts per
     * lesson, as DO numbers them). A responsory DO does not print (-1: the
     * Te Deum follows) is dropped; one it prints where the hour has no slot
     * (Tenebrae, whose template keeps only each nocturn's last) is added
     * after its lesson; a slot DO has no lesson for is left as the layering
     * made it. In Spanish the vernacular side is DO's Spanish
     * where it has one (the Spanish overlay still overrides by Latin key).
     */
    private fun applyDoLessons(hour: Hour, row: List<List<Int>>): Hour {
        val texts = officeLessons().texts
        val es = if (appliedVernacular != VernacularLanguage.ENGLISH) officeLessonsES() else null
        fun ver(i: Int): String = es?.getOrNull(i) ?: texts[i].eng
        val parts = hour.parts.mapNotNull { p ->
            val m = p.variationKey?.let { LESSON_SLOT.matchEntire(it) } ?: return@mapNotNull p
            val pair = row.getOrNull(m.groupValues[2].toInt() - 1) ?: return@mapNotNull p
            val lesson = m.groupValues[1] == "lectio"
            val i = if (lesson) pair[0] else pair[1]
            // -1: DO prints no responsory here (dropped), or has no text for the lesson (kept as layered)
            if (i < 0) return@mapNotNull if (lesson) p else null
            val t = texts.getOrNull(i) ?: return@mapNotNull p
            p.copy(
                lat = t.lat, eng = ver(i), ref = t.ref,
                latR = null, engR = null, v1Lat = null, v1Eng = null, r1Lat = null, r1Eng = null,
                v2Lat = null, v2Eng = null, r2Lat = null, r2Eng = null, verses = null,
            )
        }.toMutableList()
        val label = parts.firstOrNull { it.type == "responsory" }?.label ?: "Responsorium"
        for ((k, pair) in row.withIndex()) {
            val i = pair.getOrNull(1) ?: continue
            val t = texts.getOrNull(i) ?: continue
            if (parts.any { it.variationKey == "responsory${k + 1}" }) continue
            var at = parts.indexOfFirst { it.variationKey == "lectio${k + 1}" }
            if (at < 0) continue
            if (parts.getOrNull(at + 1)?.let { it.type == "vr" && (it.lat ?: "").contains("Tu autem") } == true) at++
            parts.add(at + 1, Hour.Part(type = "responsory", label = label, variationKey = "responsory${k + 1}", lat = t.lat, eng = ver(i)))
        }
        return hour.copy(parts = parts)
    }

    /** The office whose propers layer the hour: a saint (key of sanctoral_propers) or a temporal key. */
    private class LayerPick(val sanctoral: Boolean, val key: String, val temporal: String?)

    /**
     * DO's lessons of a one-nocturn Matins under the 1960 rubrics
     * (specmatins.pl: lectio, contract_scripture, gettype1960):
     *  - a Sunday (type 2) reads its first lesson, its second and third as
     *    one, and the Gospel homily (Lectio7) as the third, with its first
     *    and third responsories and — in Advent, Lent and Septuagesima,
     *    where the Te Deum is not said — its ninth;
     *  - a III-class feast (type 3) reads the Scripture of the day, its
     *    second and third lessons as one, with the Scripture's first and
     *    third responsories, and the saint's contracted legend as the third
     *    lesson; a saint's office with first-nocturn lessons of its own reads
     *    those, contracted the same way.
     * The Te Deum stands in place of the last responsory (hourForDate).
     * `base` holds the first nocturn as the assembler laid it.
     */
    private fun lessons1960(o: OfficeRubrics.Office, base: Map<String, Hour.Part>): Map<String, Hour.Part>? {
        fun joined(a: Hour.Part?, b: Hour.Part?, vk: String): Hour.Part? {
            if (a == null) return b?.copy(variationKey = vk)
            if (b == null) return a.copy(variationKey = vk)
            val engs = listOfNotNull(a.eng, b.eng)
            return a.copy(
                variationKey = vk,
                lat = listOfNotNull(a.lat, b.lat).joinToString("\n"),
                eng = if (engs.isEmpty()) null else engs.joinToString("\n"),
            )
        }
        val out = LinkedHashMap<String, Hour.Part>()
        when (officeRubrics.type1960(o, MissalRite.RITE_1962)) {
            2 -> {
                val file = officeAssembler.temporalPropers[o.key.lowercase()] ?: emptyMap()
                joined(base["lectio2"], base["lectio3"], "lectio2")?.let { out["lectio2"] = it }
                file["lectio7"]?.let { out["lectio3"] = it.copy(variationKey = "lectio3") }
                base["responsory3"]?.let { out["responsory2"] = it.copy(variationKey = "responsory2") }
                if (o.dayName.startsWith("Adv") || o.dayName.startsWith("Quad")) {
                    file["responsory9"]?.let { out["responsory3"] = it.copy(variationKey = "responsory3") }
                }
            }
            3 -> {
                val own = sanctoralPropers[o.key]
                val src = if (own?.containsKey("lectio1") == true) own else base
                src["lectio1"]?.let { out["lectio1"] = it.copy(variationKey = "lectio1") }
                joined(src["lectio2"], src["lectio3"], "lectio2")?.let { out["lectio2"] = it }
                src["responsory1"]?.let { out["responsory1"] = it.copy(variationKey = "responsory1") }
                (src["responsory3"] ?: src["responsory2"])?.let { out["responsory2"] = it.copy(variationKey = "responsory2") }
            }
            else -> return null
        }
        return out.ifEmpty { null }
    }

    /**
     * DO's contracted single legend lesson for 1-nocturn feast Matins:
     * Lectio94, else Lectio93, else the legend lessons 4-6 joined.
     */
    private fun contractedLesson(overrides: Map<String, Hour.Part>): Hour.Part? {
        (overrides["lectio94"] ?: overrides["lectio93"])?.let {
            return it.copy(variationKey = "lectio3")
        }
        val legend = listOf("lectio4", "lectio5", "lectio6").mapNotNull { overrides[it] }
        if (legend.isEmpty()) return null
        val engs = legend.mapNotNull { it.eng }
        return legend[0].copy(
            variationKey = "lectio3",
            lat = legend.mapNotNull { it.lat }.joinToString("\n\n"),
            eng = if (engs.isEmpty()) null else engs.joinToString("\n\n"),
        )
    }

    /**
     * Builds and inserts the commemoration block (antiphon -> versicle ->
     * collect) after the day's collect. Pieces the data lacks are omitted;
     * without a collect there is no commemoration to make.
     */
    private fun insertCommemoration(hour: Hour, data: Map<String, Hour.Part>, hourSlug: String): Hour {
        val oratio = data["oratio"] ?: return hour
        val collectIdx = hour.parts.indexOfLast {
            it.variationKey == "oratio" && it.type == "collect"
        }
        if (collectIdx == -1) return hour

        val block = mutableListOf<Hour.Part>()
        block.add(Hour.Part(type = "heading", label = "Commemoratio", title = data["name"]?.lat?.takeIf { it.isNotBlank() }))

        // The commemorated office's own canticle antiphon: Benedictus at
        // Lauds (DO Ant 2), Magnificat at Vespers (Ant 3, else Ant 1). The
        // curated communes keep single-line canticle antiphons under
        // ant_laudes / ant_vespera.
        fun singleLine(part: Hour.Part?): Hour.Part? {
            val lat = part?.lat ?: return null
            return if ("\n" in lat) null else part
        }
        val ant = if (hourSlug == "laudes") {
            data["ant_2"] ?: singleLine(data["ant_laudes"])
        } else {
            data["ant_3"] ?: data["ant_1"] ?: singleLine(data["ant_vespera"])
        }
        if (ant != null) {
            block.add(ant.copy(variationKey = null, label = uiString("office.antiphon", "Antiphon")))
        }

        val versum = if (hourSlug == "laudes") {
            data["versum_2"] ?: data["versum_1"]
        } else {
            data["versum_3"] ?: data["versum_1"]
        }
        if (versum != null) {
            block.add(versum.copy(variationKey = null))
        }

        block.add(oratio.copy(variationKey = null, label = "Oratio"))

        val parts = hour.parts.toMutableList()
        parts.addAll(collectIdx + 1, block)
        return hour.copy(parts = parts)
    }

    fun mysterySet(slug: String): MysterySetData? =
        mysterySets.firstOrNull { it.slug == slug }

    fun prayer(slug: String): Prayer? =
        prayers.firstOrNull { it.slug == slug }

    /** Looks up a saint by slug (used by deep-link navigation). */
    fun saint(slug: String): Saint? =
        saints.firstOrNull { it.slug == slug }

    fun devotion(slug: String) = devotions.firstOrNull { it.slug == slug }

    fun spirituality(id: String?) = spiritualities.firstOrNull { it.id == id }

    /** Looks up a reference (or calendar) entry by slug (used by deep-link navigation). */
    fun referenceEntry(slug: String): ReferenceEntry? =
        reference.firstOrNull { it.slug == slug }

    /**
     * Looks up a Mass proper by slug across the full combined corpus, which is
     * what the search index targets ([allPropers]). Falls back to the legacy-only
     * [proper] set. Mirrors iOS ContentStore.anyProper(slug:).
     */
    fun anyProper(slug: String): MassProper? =
        allPropers.firstOrNull { it.slug == slug } ?: proper(slug)

    fun prayers(category: String): List<Prayer> =
        prayers.filter { it.category == category }

    // ---- Canon variant accessor ----

    /**
     * Returns the Latin/English pair for a Canon variant insertion.
     * [type] is "communicantes" or "hanc_igitur"; [key] is the feast key
     * (e.g. "easter", "pentecost", "christmas", "epiphany", "ascension").
     */
    fun canonVariant(type: String, key: String): Pair<String, String>? {
        val group = canonVariants[type] ?: return null
        val entry = group[key] ?: return null
        val lat = entry["lat"] ?: return null
        val eng = entry["eng"] ?: return null
        return lat to eng
    }

    /**
     * Returns prayers grouped by category, preserving the order in which
     * categories first appear in the source file (liturgically meaningful).
     */
    fun prayersByCategory(): List<Pair<String, List<Prayer>>> {
        val seen = mutableListOf<String>()
        val buckets = mutableMapOf<String, MutableList<Prayer>>()
        for (p in prayers) {
            if (p.category !in buckets) {
                seen.add(p.category)
                buckets[p.category] = mutableListOf()
            }
            buckets[p.category]!!.add(p)
        }
        return seen.map { it to (buckets[it] ?: emptyList()) }
    }

    // ---- Generic asset loader ----

    private fun readAsset(filename: String): String? {
        val root = fileRoot
        return try {
            if (root != null) {
                java.io.File(root, filename).takeIf { it.exists() }?.readText()
            } else {
                appContext.assets.open(filename).bufferedReader().use { it.readText() }
            }
        } catch (e: java.io.IOException) {
            null
        }
    }

    /** [tree] with [from] turned into [to] at the end of every object key, or before a further "_part". */
    private fun renameKeySuffix(tree: JsonElement, from: String, to: String): JsonElement = when (tree) {
        is JsonObject -> JsonObject(tree.entries.associate { (k, v) ->
            // "title_fr" → "title_es", "versicle_fr_christmas" → "versicle_es_christmas"
            (if (k.endsWith(from)) k.dropLast(from.length) + to else k.replace(from + "_", to + "_")) to renameKeySuffix(v, from, to)
        })
        is JsonArray -> JsonArray(tree.map { renameKeySuffix(it, from, to) })
        else -> tree
    }

    /**
     * The applied vernacular's overlay of [base] ("prayers" → prayers_es.json,
     * prayers_fr.json); null when that language ships none, which leaves the
     * English in place. The overlay schemas name their fields "*_es"; another
     * language's file names them by its own code ("title_fr") and is read
     * through the same schema.
     */
    private inline fun <reified T> loadOverlay(base: String): T? {
        val code = appliedVernacular.rawValue
        val filename = "${base}_$code.json"
        val text = readAsset(filename) ?: return null
        return try {
            if (code == "es") json.decodeFromString<T>(text)
            else json.decodeFromJsonElement<T>(renameKeySuffix(json.parseToJsonElement(text), "_$code", "_es"))
        } catch (e: Exception) {
            android.util.Log.e("ContentStore", "Failed to load $filename: ${e.message}")
            null
        }
    }

    /** A file kept whole per language (schola_es.json), not as an overlay; English is the fallback. */
    private inline fun <reified T> loadWhole(base: String): T? {
        val code = appliedVernacular.rawValue
        if (code != "en") readAsset("${base}_$code.json")?.let { text ->
            try { return json.decodeFromString<T>(text) } catch (e: Exception) {
                android.util.Log.e("ContentStore", "Failed to load ${base}_$code.json: ${e.message}")
            }
        }
        return load("$base.json")
    }

    /** The text of an asset, for the books [com.lampstandhq.introibo.data.cella.Library] opens on demand. */
    internal fun readText(filename: String): String? = readAsset(filename)

    private inline fun <reified T> load(filename: String): T? {
        return try {
            val root = fileRoot
            val text = if (root != null) {
                java.io.File(root, filename).readText()
            } else {
                appContext.assets.open(filename).bufferedReader().use { it.readText() }
            }
            json.decodeFromString<T>(text)
        } catch (e: Exception) {
            // Log but don't crash -- mirrors the iOS assertionFailure behaviour
            // which only fires in debug builds.
            android.util.Log.e("ContentStore", "Failed to load $filename: ${e.message}")
            null
        }
    }
}

// Model types now live in data.model.* — no more placeholders needed.

/** One lesson or responsory of Matins as Divinum Officium prints it (office_lessons.json). */
@Serializable
data class OfficeLessonText(val lat: String, val eng: String, val ref: String? = null)

/**
 * DO's Matins lessons: per rite and date, one `[lesson, responsory]` pair of
 * indexes into [texts] for each lesson (responsory -1: none is said).
 * Built by scripts/office_qa/build_office_lessons.py.
 */
@Serializable
data class OfficeLessons(
    val texts: List<OfficeLessonText> = emptyList(),
    val days: Map<String, Map<String, List<List<Int>>>> = emptyMap(),
)

/** One doxology of Psalterium/Doxologies.txt in each language. */
@Serializable
data class OfficeDoxology(val lat: String, val eng: String, val es: String, val fr: String? = null)

/**
 * The hymns whose last stanza the older books change (by first line, as
 * ContentStore.hymnKey writes it) and the doxologies by DO's names.
 * Built by scripts/office_qa/build_office_doxologies.py.
 */
@Serializable
data class OfficeDoxologies(
    val starred: Set<String> = emptySet(),
    val doxologies: Map<String, OfficeDoxology> = emptyMap(),
)
