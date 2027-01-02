package com.lampstandhq.introibo.ui.cella

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.cella.CellaBlock
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.cella.CellaPage
import com.lampstandhq.introibo.data.cella.CellaPages
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.storage.settings.LanguageMode
import com.lampstandhq.introibo.storage.settings.SettingsRepository
import com.lampstandhq.introibo.ui.components.BilingualLine
import com.lampstandhq.introibo.ui.components.currentLanguageMode
import com.lampstandhq.introibo.ui.learn.Segments
import com.lampstandhq.introibo.ui.prayers.DropCapLine
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Prays or reads the given rows of a day one after another. A novena and a
 * chaplet go step by step; the last button of each row ticks it.
 * iOS mirror: Introibo/Screens/Cella/CellaReader.swift.
 */
@Composable
internal fun CellaReader(date: LocalDate, ids: List<String>, onClose: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val repo = rememberProgress()
    val scope = rememberCoroutineScope()
    val latin = latinOnly()
    // Read once: ticking a novena's day must not turn the page to the next day.
    val pages by produceState<List<CellaPage>?>(null, date, ids, latin) {
        value = withContext(Dispatchers.Default) {
            val plan = repo.cellaPlan.first()
            val rite = SettingsRepository(context).missalRite.first()
            val today = CellaDay.items(date, plan, repo.prayerRule.first(), repo.followedSaint.first(), rite, latin)
            CellaPages.of(ids.mapNotNull { id -> today.firstOrNull { it.id == id } ?: CellaDay.fromLibrary(id, date, latin) }, date, plan, rite, latin)
        }
    }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val list = pages ?: return Box(Modifier.fillMaxSize().background(IntroiboTheme.colors.pageBackground)) {}
    val page = list.getOrNull(at)
    if (page == null) { LaunchedEffect(Unit) { onClose() }; return }

    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val nextItem = (at + 1 until list.size).firstOrNull { list[it].item.id != page.item.id } ?: -1
    fun go(to: Int) { if (to < 0 || to >= list.size) onClose() else at = to }

    Column(Modifier.fillMaxSize().background(c.pageBackground)) {
        // What is being prayed stays over the page; a prayer of one page carries its name in the band.
        DarkBar(
            if (page.count > 1 || page.title != page.item.title) page.item.title else "", onClose, close = true,
            end = if (nextItem > 0) ({ TextLink(ui("skip", "Skip"), color = c.goldLeaf) { go(nextItem) } }) else null,
        )
        if (page.count > 1) Box(Modifier.fillMaxWidth().background(c.walnut).padding(top = 2.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
            Side { Segments(page.count, page.index, c.goldLeaf, c.ivory, c.goldLeaf.copy(alpha = 0.3f)) }
        }
        val scroll = rememberLazyListState()
        LaunchedEffect(at) { scroll.scrollToItem(0) }
        var latinShown by rememberSaveable(latin) { mutableStateOf(latin) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = scroll, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = BelowTheHead) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Band(page.title, page.sub, page.numeral)
                    if (page.blocks.any { it is CellaBlock.Text && it.eng.isNotEmpty() && it.lat.isNotEmpty() }) LanguageChoice(latinShown) { latinShown = it }
                    else Spacer(Modifier.height(10.dp))
                }
            }
            if (page.beads > 0) item(key = "beads$at") { Beads(page.beads) }
            page.blocks.forEachIndexed { i, b -> block(b, i == 0, latinShown, onOpen) }
            item { Box(Modifier.heightIn(min = 28.dp)) }
        }
        Hairline()
        Row(
            Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally).fillMaxWidth().padding(horizontal = SIDE, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (at > 0) {
                val back = ContentStore.uiString("common.back", "Back")
                Box(
                    Modifier.size(52.dp).border(0.5.dp, c.sanctuaryRed.copy(alpha = 0.4f)).clickable(role = Role.Button) { go(at - 1) }.semantics { contentDescription = back },
                    contentAlignment = Alignment.Center,
                ) { Text("‹", style = type.titleL, color = c.sanctuaryRed, modifier = Modifier.clearAndSetSemantics { }) }
            }
            val novena = page.item.novena
            RedButton(
                when {
                    !page.last -> ui("next", "Next")
                    novena != null && page.inDay -> ui("novena_done", "I have prayed this day")
                    else -> ui("done_button", "Done")
                },
                Modifier.weight(1f),
            ) {
                if (page.last && page.inDay && date <= LocalDate.now()) scope.launch { repo.tick(page.item, date, true); go(at + 1) }
                else go(at + 1)
            }
        }
    }
}

/** False for a devotion opened from the library without having been added: nothing is ticked. */
private val CellaPage.inDay: Boolean get() = item.at.isNotEmpty()

/** The beads of a repeated prayer: a tap anywhere on them counts the next. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Beads(count: Int) {
    val c = IntroiboTheme.colors
    var said by rememberSaveable { mutableIntStateOf(0) }
    val label = ui("beads", "{0} of {1}").replace("{0}", "$said").replace("{1}", "$count")
    Side {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { said = if (said == count) 0 else said + 1 }.padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) { contentDescription = label },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(count) { i ->
                    Box(Modifier.size(22.dp).clip(CircleShape).background(if (i < said) c.goldLeaf else Color.Transparent).border(1.2.dp, c.goldLeaf, CircleShape))
                }
            }
            Text(label, style = IntroiboType.current.captionSm, color = c.secondaryText)
        }
    }
}

/** The two languages a long text is read in, by name. */
internal fun languages() = listOf("eng" to ContentStore.currentVernacular.displayName, "lat" to ui("latin", "Latin"))

@Composable
internal fun LanguageChoice(latin: Boolean, onChange: (Boolean) -> Unit) {
    Side(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
        Choices(languages(), if (latin) "lat" else "eng") { onChange(it == "lat") }
    }
}

private fun LazyListScope.block(b: CellaBlock, first: Boolean, latin: Boolean, onOpen: (String) -> Unit) {
    when (b) {
        is CellaBlock.Heading -> item { SectionHead(b.text) }
        is CellaBlock.Note -> item {
            Side(Modifier.padding(top = 2.dp, bottom = 8.dp)) {
                Text(b.text, style = IntroiboType.current.captionSm, color = IntroiboTheme.colors.secondaryText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        is CellaBlock.Open -> item { TextLink(b.label, Modifier.padding(vertical = 6.dp)) { onOpen(b.link) } }
        is CellaBlock.Line -> item {
            Side(Modifier.padding(vertical = 6.dp)) {
                if (b.lat.isBlank()) Text(b.eng, style = IntroiboType.current.body, lineHeight = scaledSp(READ), color = IntroiboTheme.colors.primaryText)
                // A prayer opens with the red letter it has in the Oratio tab.
                else if (first && b.lat.firstOrNull()?.isLetter() == true && currentLanguageMode() != LanguageMode.VERNACULAR)
                    DropCapLine(b.lat, if (currentLanguageMode() == LanguageMode.LATIN_ONLY) "" else b.eng)
                else BilingualLine(b.lat, b.eng, sideBySide = true)
            }
        }
        is CellaBlock.Text -> paragraphs(if ((latin || b.eng.isEmpty()) && b.lat.isNotEmpty()) b.lat else b.eng)
    }
}

/** A long text. An empty paragraph marks a passage left out; one that begins with "_" names who speaks. */
internal fun LazyListScope.paragraphs(text: List<String>) {
    for (p in text) item {
        val type = IntroiboType.current
        val c = IntroiboTheme.colors
        Side(Modifier.padding(vertical = 6.dp)) {
            if (p.isBlank()) Text("[…]", style = type.body, color = c.tertiaryText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            else if (p.startsWith("_")) Text(p.drop(1), style = type.bodyIt, color = c.secondaryText, modifier = Modifier.padding(top = 6.dp))
            else Text(p, style = type.body, lineHeight = scaledSp(READ), color = c.primaryText)
        }
    }
}

/** The height of a line in a long text. */
internal const val READ = 24f
