package com.lampstandhq.introibo.data.content

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.model.MassProper
import com.lampstandhq.introibo.data.model.MissalSection
import com.lampstandhq.introibo.data.model.ProperReading
import com.lampstandhq.introibo.data.model.ProperText
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.VernacularLanguage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * AUDIT HARNESS (not a regression test): drives the real Android Mass
 * builders for every day of a liturgical year and dumps what a reader sees.
 *
 *  - "full": MissalScreenKt.buildFullMassItems (the share-as-text / PDF walk),
 *    called by reflection, unchanged.
 *  - "view": MissalScreenKt.interleavedMassItems (the on-screen LazyColumn),
 *    which renders MassPlan.steps,
 *    called by reflection with a recording LazyListScope; each item's key is
 *    recorded and the MissalSection / ProperText / ProperReading captured by
 *    its content lambda is read back by reflection (nothing is composed).
 *
 * Output: $MASS_AUDIT_OUT/<rite>/<date>.json (skipped when the env var is unset).
 */
class MassAuditDump {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }.first { it.isDirectory }
    }

    private val kt = Class.forName("com.lampstandhq.introibo.ui.missal.MissalScreenKt")

    private val buildFull = kt.declaredMethods.first { it.name == "buildFullMassItems" }.apply { isAccessible = true }
    private val interleaved = kt.declaredMethods.first { it.name == "interleavedMassItems" }.apply { isAccessible = true }

    private fun field(o: Any, name: String): Any? {
        var c: Class<*>? = o.javaClass
        while (c != null) {
            c.declaredFields.firstOrNull { it.name == name }?.let { it.isAccessible = true; return it.get(o) }
            c = c.superclass
        }
        return null
    }

    private fun describe(v: Any?): JsonObject? = when (v) {
        is MissalSection -> buildJsonObject {
            put("kind", "ordinary"); put("slug", v.slug); put("title", v.title)
            put("lat", JsonArray(v.body.map { JsonPrimitive(it.lat) }))
            put("eng", JsonArray(v.body.map { JsonPrimitive(it.eng) }))
        }
        is ProperText -> buildJsonObject { put("kind", "proper"); put("lat", v.lat); put("eng", v.eng) }
        is ProperReading -> buildJsonObject { put("kind", "reading"); put("ref", v.ref); put("lat", v.lat); put("eng", v.eng) }
        else -> null
    }

    /** Walks the captured variables of a Compose content lambda. */
    private fun captured(lambda: Any, depth: Int = 0): List<Any?> {
        if (depth > 3) return emptyList()
        val out = mutableListOf<Any?>()
        var c: Class<*>? = lambda.javaClass
        while (c != null && c != Any::class.java) {
            for (f in c.declaredFields) {
                if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
                f.isAccessible = true
                val v = f.get(lambda) ?: continue
                when (v) {
                    is MassStep.Ordinary -> out.add(v.section)
                    is MassStep.Proper -> out.add(v.text)
                    is MassStep.Reading -> out.add(v.reading)
                    is MassStep.Added -> out.add(v.prayer.text)
                    is MissalSection, is ProperText, is ProperReading, is String -> out.add(v)
                    is Function<*> -> out.addAll(captured(v, depth + 1))
                    else -> if (v.javaClass.name.contains("ComposableLambda")) out.addAll(captured(v, depth + 1))
                }
            }
            c = c.superclass
        }
        return out
    }

    private inner class Recorder : LazyListScope {
        val items = mutableListOf<JsonObject>()
        override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
            val caps = captured(content)
            val desc = caps.firstNotNullOfOrNull { describe(it) }
            val strings = caps.filterIsInstance<String>()
            items.add(buildJsonObject {
                put("key", key?.toString())
                put("strings", JsonArray(strings.map { JsonPrimitive(it) }))
                desc?.let { put("content", it) }
            })
        }
        override fun items(
            count: Int, key: ((Int) -> Any)?, contentType: (Int) -> Any?,
            itemContent: @Composable LazyItemScope.(Int) -> Unit,
        ) { items.add(buildJsonObject { put("key", "ITEMS($count)") }) }
        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
        override fun stickyHeader(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
            items.add(buildJsonObject { put("key", "STICKY") })
        }
    }

    private fun fullItem(o: Any): JsonObject {
        val n = o.javaClass.simpleName
        return if (n == "Ordinary") buildJsonObject {
            put("kind", "ordinary"); put("title", field(o, "title") as String)
            @Suppress("UNCHECKED_CAST") val pairs = field(o, "pairs") as List<Pair<String, String>>
            put("lat", JsonArray(pairs.map { JsonPrimitive(it.first) }))
            put("eng", JsonArray(pairs.map { JsonPrimitive(it.second) }))
        } else buildJsonObject {
            put("kind", "proper"); put("label", field(o, "label") as String)
            put("lat", field(o, "lat") as String); put("eng", field(o, "eng") as String)
            put("ref", field(o, "ref") as String?)
        }
    }

    @Test
    fun dump() {
        val outDir = System.getenv("MASS_AUDIT_OUT") ?: return
        ContentStore.initFromDirectory(assets)
        when (System.getenv("MASS_AUDIT_LANG")) {
            "es" -> ContentStore.applyVernacular(VernacularLanguage.SPANISH)
            "fr" -> ContentStore.applyVernacular(VernacularLanguage.FRENCH)
        }
        val start = LocalDate.parse(System.getenv("MASS_AUDIT_START") ?: "2026-11-29")
        val end = LocalDate.parse(System.getenv("MASS_AUDIT_END") ?: "2027-11-27")
        val rites = (System.getenv("MASS_AUDIT_RITES") ?: "1962").split(",")
        for (riteRaw in rites) {
            val rite = MissalRite.entries.first { it.rawValue == riteRaw }
            val dir = File(outDir, riteRaw).apply { mkdirs() }
            var d = start
            while (!d.isAfter(end)) {
                // Exactly MissalScreen's call path (lines 74-77).
                val ctx = LiturgicalContext.forDate(d, rite = rite)
                val proper: MassProper? = ContentStore.properForDate(ctx.date, rite)
                    ?: ctx.properSlug?.let { ContentStore.proper(it) }
                val ordo = ContentStore.ordoForDate(d, rite)
                val full = buildFull.invoke(null, proper, rite, ctx, true) as List<*>
                val view = if (proper != null) Recorder().also { interleaved.invoke(null, it, MassPlan.steps(proper, ctx, rite, showLeonine = true)) }.items else emptyList()
                val json = buildJsonObject {
                    put("date", d.toString())
                    put("season", ctx.season.key); put("isSunday", ctx.isSunday)
                    put("properSlug", ctx.properSlug); put("temporalKey", ctx.temporalKey)
                    put("ordo", (ordo?.let { o -> buildJsonObject {
                        put("winner", o.winner); put("winnerKey", o.winnerKey); put("rank", o.rank)
                        put("name", o.name); put("color", o.color); put("season", o.season)
                        put("commemoration", o.commemoration)
                    } } as JsonElement?) ?: JsonNull)
                    put("proper", (proper?.let { p -> buildJsonObject {
                        put("slug", p.slug); put("title", p.title); put("rank", p.rank); put("color", p.color)
                        put("preface", p.preface); put("glorOverride", p.glorOverride); put("credoOverride", p.credoOverride)
                        put("hasGradual", p.gradual != null); put("hasAlleluia", p.alleluia != null)
                        put("hasTract", p.tract != null); put("hasSequence", p.sequence != null)
                    } } as JsonElement?) ?: JsonNull)
                    put("full", buildJsonArray { full.forEach { add(fullItem(it!!)) } })
                    put("view", JsonArray(view))
                }
                File(dir, "$d.json").writeText(json.toString())
                d = d.plusDays(1)
            }
        }
    }
}
