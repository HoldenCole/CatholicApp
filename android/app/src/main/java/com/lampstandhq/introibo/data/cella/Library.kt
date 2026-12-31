package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.model.BibleBook
import com.lampstandhq.introibo.data.model.BibleBookInfo
import com.lampstandhq.introibo.data.model.Imitation
import com.lampstandhq.introibo.data.model.YearChapter
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/** A place in the Bible: a book id of bible_index.json, a chapter and the verses named (1-based). */
data class BibleRef(val book: String, val chapter: Int, val verse: Int? = null, val lastVerse: Int? = null) {
    val link: String get() = "bible:$book:$chapter" + (verse?.let { ":$it" } ?: "")
}

/**
 * The books read from the Cella tab and the home page: the Vulgate and
 * Douay-Rheims Bible, the Imitation of Christ, and Dom Guéranger's Liturgical
 * Year. They are large, so each is read from the assets when first opened.
 * iOS mirror: Introibo/Data/Cella/Library.swift.
 */
object Library {
    private val json = Json { ignoreUnknownKeys = true }

    private inline fun <reified T> read(file: String): T? = try {
        ContentStore.readText(file)?.let { json.decodeFromString<T>(it) }
    } catch (e: Exception) {
        android.util.Log.e("Library", "Failed to load $file: ${e.message}")
        null
    }

    val bible: List<BibleBookInfo> by lazy { read<List<BibleBookInfo>>("bible_index.json") ?: emptyList() }
    val imitation: Imitation by lazy { read<Imitation>("imitation.json") ?: Imitation() }
    val year: List<YearChapter> by lazy { read<List<YearChapter>>("gueranger_index.json") ?: emptyList() }

    private var openBook: Pair<String, BibleBook>? = null
    private var openVolume: Pair<Int, Map<String, List<String>>>? = null

    /** The text of a book; the last one opened is kept. */
    @Synchronized
    fun book(id: String): BibleBook? {
        openBook?.let { if (it.first == id) return it.second }
        return read<BibleBook>("bible_${id.lowercase()}.json")?.also { openBook = id to it }
    }

    /** The paragraphs of a chapter of the Liturgical Year; an empty one marks a passage left out. */
    @Synchronized
    fun yearText(c: YearChapter): List<String> {
        val vol = openVolume?.takeIf { it.first == c.vol }?.second
            ?: (read<Map<String, List<String>>>("gueranger_%02d.json".format(c.vol)) ?: emptyMap()).also { openVolume = c.vol to it }
        return vol["${c.id}"] ?: emptyList()
    }

    fun info(id: String): BibleBookInfo? = bible.firstOrNull { it.id == id }

    /** The library's English texts are shown to English readers only; the others read the Latin. */
    val hasVernacular: Boolean get() = ContentStore.currentVernacular == VernacularLanguage.ENGLISH

    fun name(b: BibleBookInfo): String = when (ContentStore.currentVernacular) {
        VernacularLanguage.SPANISH -> b.es
        VernacularLanguage.FRENCH -> b.fr
        else -> b.eng
    }

    // Psalms 115 and 147 go on with the verses of the psalm before, as in the Vulgate: 10–19 and 12–20.
    private val RESUMED = mapOf(115 to 9, 147 to 11)

    /** The number printed at a verse ([verse] counts from 1 in the chapter). */
    fun verseNumber(book: String, chapter: Int, verse: Int): Int =
        verse + if (book == "PSA") RESUMED[chapter] ?: 0 else 0

    /** "Matthew 5" in the reader's language. */
    fun title(ref: BibleRef): String = (info(ref.book)?.let { name(it) } ?: ref.book) + " ${ref.chapter}"

    // The Missal's and the Office's own abbreviations, as Divinum Officium writes them.
    private val ABBREVIATIONS: Map<String, String> = """
        GEN gen; EXO ex exod; LEV lev; NUM num; DEU deut; JOS jos; JDG jud judic; RUT ruth; 1SA 1reg; 2SA 2reg;
        1KI 3reg; 2KI 4reg; 1CH 1par; 2CH 2par; EZR 1esdr; NEH neh 2esdr; TOB tob; JDT judith jdt; EST esth;
        JOB job; PSA ps; PRO prov; ECC eccl eccle; SNG cant; WIS sap; SIR eccli; ISA is isa isai; JER jer; LAM thren lam;
        BAR bar; EZK ezech; DAN dan; HOS osee os; JOL joel; AMO amos; OBA abd; JON jon jonae; MIC mich; NAM nah;
        HAB hab; ZEP soph; HAG agg; ZEC zach; MAL mal malach; 1MA 1mach; 2MA 2mach;
        MAT matt; MRK marc; LUK luc; JHN joann joannes joh ioannes; ACT act acts; ROM rom; 1CO 1cor; 2CO 2cor; GAL gal;
        EPH eph ephes; PHP phil philipp; COL col; 1TH 1thess; 2TH 2thess; 1TI 1tim; 2TI 2tim; TIT tit; PHM philem;
        HEB heb hebr; JAS jac jas jc; 1PE 1pet 1petri; 2PE 2pet 2petri; 1JN 1joann 1joannes 1joannnes 1ioannnes 1john;
        2JN 2joann; 3JN 3joann; JUD judae; REV apoc
    """.split(";").flatMap { row -> row.trim().split(" ").let { w -> w.drop(1).map { it to w[0] } } }.toMap()

    private val REF = Regex("""^((?:\d\.? ?)?\p{L}+)\.? ?(\d+)(?:[:,. ]+(\d+)(?:-(\d+))?)?""")

    /** The place a reference of the Missal names ("Luc 21:25-33", "1 Pet 3:8-15"), or null. */
    fun parse(ref: String): BibleRef? {
        val m = REF.find(ref.trim()) ?: return null
        val key = java.text.Normalizer.normalize(m.groupValues[1].lowercase().replace("æ", "ae"), java.text.Normalizer.Form.NFD)
            .filter { it.isLetterOrDigit() }
        val chapter = m.groupValues[2].toInt()
        // "Jud 1:17": St. Jude has one chapter; Judges is cited as "Judic".
        val id = if (key == "jud" && chapter == 1) "JUD" else ABBREVIATIONS[key] ?: return null
        val b = info(id) ?: return null
        if (chapter !in 1..b.chapters) return null
        fun verse(s: String) = s.toIntOrNull()?.let { v -> (v - (verseNumber(id, chapter, v) - v)).takeIf { it > 0 } ?: v }
        return BibleRef(id, chapter, verse(m.groupValues[3]), verse(m.groupValues[4]))
    }
}
