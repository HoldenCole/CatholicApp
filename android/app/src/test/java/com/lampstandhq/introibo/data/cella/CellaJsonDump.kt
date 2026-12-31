package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.storage.progress.PrayerRule
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * The Cella tab for every day of a range (the rows, the pages they open and
 * the quotes of the home page), to be compared with the iOS harness's
 * CELLA_JSON_DIR (scripts/office_qa/ios_parity): <dir>/<language>.jsonl, a
 * line for each day and rite. A long text goes by its length and opening.
 * Runs only when CELLA_JSON_DIR is set.
 */
class CellaJsonDump {
    @Test fun dump() {
        val dir = System.getenv("CELLA_JSON_DIR") ?: return
        ContentStore.initFromDirectory(File("src/main/assets"))
        for (l in VernacularLanguage.entries) File(dir, "${l.rawValue}.jsonl").bufferedWriter().use { w -> dump(l) { w.appendLine(it) } }
        ContentStore.applyVernacular(VernacularLanguage.ENGLISH)
    }

    private fun long(t: List<String>) = t.joinToString("¶").let { "${it.length} ${it.take(60)}" }

    private fun dump(language: VernacularLanguage, write: (String) -> Unit) {
        val start = LocalDate.parse(System.getenv("OFFICE_JSON_START") ?: "2025-11-30")
        val end = LocalDate.parse(System.getenv("OFFICE_JSON_END") ?: "2026-11-28")
        val rites = (System.getenv("OFFICE_JSON_RITES") ?: "1962,1955,pre1955").split(",").map { r -> MissalRite.entries.first { it.rawValue == r } }
        ContentStore.applyVernacular(language)

        var plan = CellaPlan()
        for (s in listOf(CellaPlan.PSALM, CellaPlan.HOMILY, CellaPlan.NOTES)) plan = plan.switched(s, true)
        for (s in ContentStore.spiritualities) { plan = plan.following(s); for (d in s.devotions) plan = plan.added(d.id, d.at) }
        for (d in ContentStore.devotions) plan = plan.added("devotion:${d.slug}", d.at)
        val rule = PrayerRule(listOf("morning", "office-prima"), listOf("angelus"), listOf("litaniaeSanctaeFaciei"))
        val novenas = ContentStore.devotions.filter { it.isNovena }
        var day = start
        while (day <= end) {
            for (rite in rites) {
                val latin = day.dayOfMonth % 7 == 0
                val items = CellaDay.items(day, plan, rule, "teresa", rite, latin)
                write(Json.encodeToString(mapOf(
                    "day" to listOf("$day ${rite.rawValue}"),
                    "items" to items.map { listOf(it.id, it.at, it.kind.name.lowercase(), it.title, it.sub).joinToString("|") },
                    "pages" to CellaPages.of(items, day, plan, rite, latin).map { p ->
                        (listOf(p.item.id, "${p.index}/${p.count}", p.title, p.sub, p.numeral, "${p.beads}") + p.blocks.map { b ->
                            when (b) {
                                is CellaBlock.Heading -> "h|" + b.text
                                is CellaBlock.Line -> "l|" + b.lat + "|" + b.eng
                                is CellaBlock.Text -> "t|" + long(b.eng) + "|" + long(b.lat)
                                is CellaBlock.Note -> "n|" + b.text
                                is CellaBlock.Open -> "o|" + b.link + "|" + b.label
                            }
                        }).joinToString("\n")
                    },
                    "quotes" to DailyQuote.Choice.entries.map { c ->
                        DailyQuote.of(c, " Own words. ", day, rite)?.let { q -> listOf(q.label, q.ref, q.lat, q.eng, q.link ?: "").joinToString("|") } ?: "-"
                    },
                )))
            }
            // A novena goes forward every other day.
            if (day.dayOfMonth % 2 == 0) for (d in novenas) plan = plan.prayedNovena(d.slug, day, true)
            if (day.dayOfMonth == 1) for (d in novenas) plan = plan.removed("devotion:${d.slug}").added("devotion:${d.slug}", d.at)
            day = day.plusDays(1)
        }
    }
}
