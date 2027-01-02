package com.lampstandhq.introibo.ui.cella

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.cella.CellaPages
import com.lampstandhq.introibo.data.cella.CellaPlan
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.liturgical.VernacularDates
import com.lampstandhq.introibo.ui.components.BilingualLine
import com.lampstandhq.introibo.ui.components.SmallLabel
import com.lampstandhq.introibo.ui.prayers.PrayerRuleEditorSheet
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import java.time.LocalDate
import kotlinx.coroutines.launch

/** What Cella shows, how it is arranged, and what the reader has added. iOS mirror: CustomizeView.swift. */
@Composable
internal fun CustomizeScreen(onBack: () -> Unit, onDevotions: () -> Unit, onSpirituality: () -> Unit) {
    val repo = rememberProgress()
    val scope = rememberCoroutineScope()
    val kept = rememberKept(repo)
    var editRule by remember { mutableStateOf(false) }
    CellaPageFrame(ui("customize", "Customize"), onBack) {
        if (kept == null) return@CellaPageFrame
        val plan = kept.plan
        for ((id, name) in listOf(
            CellaPlan.DEVOTIONS to ui("devotions", "Devotions"),
            CellaPlan.PRACTICES to ui("practices", "Practices"),
            CellaPlan.DAILY to ui("daily", "Daily readings"),
            CellaPlan.SAINT to ui("saint", "Saint of the day"),
            CellaPlan.PSALM to ui("psalm", "Psalm of the day"),
            CellaPlan.YEAR to ui("year", "The Liturgical Year"),
            CellaPlan.IMITATION to ui("imitation", "The Imitation of Christ"),
            CellaPlan.HOMILY to ui("homily", "Homily from Matins"),
            CellaPlan.NOTES to ui("notes", "Notes"),
        )) item(key = id) { SwitchRow(name, plan.shows(id)) { on -> scope.launch { repo.updateCella { it.switched(id, on) } } } }

        item { SectionHead(ui("arrange", "Arrange by")) }
        item {
            Side {
                Choices(listOf("time" to ui("by_time", "Time of day"), "kind" to ui("by_kind", "Kind")), plan.arrange) { by ->
                    scope.launch { repo.updateCella { it.copy(arrange = by) } }
                }
            }
            Side { Hairline() }
        }
        item {
            ListRow(ui("spirituality", "Spirituality"), ContentStore.spirituality(plan.spirituality ?: "")?.name ?: ui("none_chosen", "None chosen"), trailing = { Chevron() }, onClick = onSpirituality)
        }
        item { ListRow(ui("add_devotions", "Add devotions"), ui("add_devotions_sub", "Novenas, chaplets, litanies"), trailing = { Chevron() }, onClick = onDevotions) }
        item { ListRow(ui("add_prayers", "Add prayers"), ui("add_prayers_sub", "Your rule for morning, midday and evening"), trailing = { Chevron() }) { editRule = true } }
    }
    if (editRule) PrayerRuleEditorSheet(progressRepo = repo, onDismiss = { editRule = false })
}

/** The name and second line of a devotion, whether or not it has been added. */
private fun naming(id: String, plan: CellaPlan, latin: Boolean): Pair<String, String>? {
    ContentStore.devotion(id.removePrefix("devotion:"))?.takeIf { id.startsWith("devotion:") }?.let { return it.title to it.sub }
    return CellaDay.item(id, "allday", plan, LocalDate.now(), latin)?.let { it.title to it.sub }
}

/** A devotion that can be added; once added, a line to choose its time. */
@Composable
internal fun DevotionRow(id: String, at: String, kept: Kept, onOpen: (String) -> Unit) {
    val repo = rememberProgress()
    val scope = rememberCoroutineScope()
    val latin = latinOnly()
    val (title, sub) = naming(id, kept.plan, latin) ?: return
    val time = kept.timeOf(id)
    val finished = ContentStore.devotion(id.removePrefix("devotion:"))?.let { it.isNovena && time != null && kept.plan.novenaDay(it, LocalDate.now()) == null } == true
    Column {
        ListRow(
            title, if (finished) ui("finished", "Finished") else sub,
            leading = { Tick(time != null, title) { scope.launch { if (time != null) repo.drop(id) else repo.keep(id, at) } } },
            onClick = { onOpen(id) },
        )
        if (time != null && !finished) Side {
            Choices(CellaPlan.TIMES.map { it to timeName(it) }, time) { t -> scope.launch { repo.keep(id, t) } }
        }
        if (finished) Side { TextLink(ui("again", "Begin again"), Modifier.offset(x = (-8).dp)) { scope.launch { repo.drop(id); repo.keep(id, time!!) } } }
        if (time != null) Side { Hairline() }
    }
}

@Composable
internal fun DevotionsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val kept = rememberKept(rememberProgress())
    CellaPageFrame(ui("add_devotions", "Add devotions"), onBack) {
        if (kept == null) return@CellaPageFrame
        item { ListHead("Devotiónes", ui("tick_to_add", "Tick a devotion to add it to Cella.")) }
        val all = ContentStore.devotions.map { "devotion:${it.slug}" to it.at } +
            listOf("open:rosary" to "evening", "open:stations" to "evening", "open:confession" to "evening") +
            ContentStore.spiritualities.flatMap { s -> s.devotions.map { it.id to it.at } } +
            kept.plan.items.filter { !it.id.startsWith("practice:") }.map { it.id to it.at }
        for ((id, at) in all.distinctBy { it.first }) item(key = id) { DevotionRow(id, at, kept, onOpen) }
    }
}

@Composable
internal fun SpiritualityListScreen(onBack: () -> Unit, onPick: (String) -> Unit) {
    val kept = rememberKept(rememberProgress())
    CellaPageFrame(ui("spirituality", "Spirituality"), onBack) { height ->
        item { ListHead("Vita spirituális", ui("spirituality_note", "Each recommends its own devotions and practices. This is optional, and can be changed at any time.")) }
        item { Side { Hairline() } }
        for (s in ContentStore.spiritualities) item(key = s.id) {
            // Few enough to share the whole page between them.
            ListRow(s.name, s.sub, height = ((height - 150.dp) / ContentStore.spiritualities.size).coerceIn(56.dp, 104.dp), trailing = {
                if (kept?.plan?.spirituality == s.id) SmallLabel(ui("following", "Following"), IntroiboTheme.colors.sanctuaryRed)
                else Chevron()
            }) { onPick(s.id) }
        }
    }
}

@Composable
internal fun SpiritualityScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val s = ContentStore.spirituality(id) ?: return
    val repo = rememberProgress()
    val scope = rememberCoroutineScope()
    val kept = rememberKept(repo)
    CellaPageFrame(ui("spirituality", "Spirituality"), onBack, dark = true) {
        if (kept == null) return@CellaPageFrame
        item { Band(s.name, s.sub) }
        item {
            val c = IntroiboTheme.colors
            val type = IntroiboType.current
            Side(Modifier.padding(top = 22.dp)) {
                Column {
                    BilingualLine(s.lat, s.eng)
                    Text(s.ref, style = type.captionSm, color = c.goldLeaf, modifier = Modifier.padding(top = 4.dp))
                    Text(s.about, style = type.body, color = c.primaryText, lineHeight = scaledSp(READ), modifier = Modifier.padding(top = 16.dp))
                }
            }
        }
        item {
            Side(Modifier.padding(top = 22.dp)) {
                if (kept.plan.spirituality == id) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Quiet(ui("you_follow", "You follow this spirituality. Its practices are in Cella."), align = TextAlign.Center)
                    TextLink(ui("stop", "Stop following"), color = IntroiboTheme.colors.secondaryText) { scope.launch { repo.updateCella { it.following(null) } } }
                } else RedButton(ui("follow", "Follow this spirituality"), quiet = true) { scope.launch { repo.updateCella { it.following(s) } } }
            }
        }
        item { SectionHead(ui("practices", "Practices")) }
        for (p in s.practices) item(key = "p:${p.id}") {
            ListRow(p.t, p.d, long = true, trailing = p.link?.let { { Chevron() } }, onClick = p.link?.let { l -> { onOpen(l) } })
        }
        item { SectionHead(ui("devotions", "Devotions")) }
        item { Quiet(ui("tick_to_add", "Tick a devotion to add it to Cella."), Modifier.padding(bottom = 6.dp), TextAlign.Center) }
        for (d in s.devotions) item(key = d.id) { DevotionRow(d.id, d.at, kept, onOpen) }
        item { SectionHead(ui("readings", "Readings")) }
        for (r in s.reading) item(key = "r:${r.link}") { ListRow(r.t, r.d.ifEmpty { CellaPages.linkTitle(r.link) }, trailing = { Chevron() }) { onOpen(r.link) } }
        val saints = s.saints.mapNotNull { ContentStore.saint(it) }
        if (saints.isNotEmpty()) item { SectionHead(ui("saints", "Saints")) }
        for (x in saints) item(key = "s:${x.slug}") { ListRow(x.name, x.title, trailing = { Chevron() }) { onOpen("saint:${x.slug}") } }
        if (s.feasts.isNotEmpty()) item { SectionHead(ui("feasts", "Feasts")) }
        for (f in s.feasts) item(key = "f:${f.md}") {
            ListRow(f.name, VernacularDates.longDayMonth(LocalDate.of(2028, f.md.take(2).toInt(), f.md.takeLast(2).toInt())))
        }
    }
}
