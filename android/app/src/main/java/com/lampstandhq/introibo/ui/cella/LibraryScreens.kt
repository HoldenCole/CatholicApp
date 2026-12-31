package com.lampstandhq.introibo.ui.cella

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.cella.BibleRef
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.cella.CellaPages
import com.lampstandhq.introibo.data.cella.GuerangerYear
import com.lampstandhq.introibo.data.cella.Library
import com.lampstandhq.introibo.data.model.BibleBook
import com.lampstandhq.introibo.storage.settings.LanguageMode
import com.lampstandhq.introibo.ui.components.currentLanguageMode
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

// The Holy Bible, the Imitation of Christ and the Liturgical Year.
// iOS mirror: Introibo/Screens/Cella/LibraryViews.swift.

/** Before and after, at the foot of a chapter. */
@Composable
private fun Turn(before: (() -> Unit)?, after: (() -> Unit)?) {
    Hairline()
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = SIDE - 8.dp, vertical = 4.dp)) {
            if (before != null) TextLink(ui("before", "Previous"), onClick = before)
            Box(Modifier.weight(1f))
            if (after != null) TextLink(ui("next", "Next"), onClick = after)
        }
    }
}

// ---- The Holy Bible ----

@Composable
internal fun BibleScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val repo = rememberProgress()
    val last by remember { repo.bibleLast }.collectAsState(initial = null)
    var part by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = part ?: if (Library.info(last?.substringBefore(":") ?: "")?.nt == true) "nt" else "ot"
    CellaPageFrame(ui("bible", "The Holy Bible"), onBack) {
        if (last != null) item {
            ListRow(bibleSub(last), trailing = { Chevron() }) { onOpen("bible:$last") }
        }
        if (!Library.hasVernacular) item { Quiet(ui("latin_note", "The text is in Latin: the Clementine Vulgate."), Modifier.padding(top = 14.dp)) }
        item {
            Side(Modifier.padding(top = 6.dp)) {
                Choices(listOf("ot" to ui("old_testament", "Old Testament"), "nt" to ui("new_testament", "New Testament")), shown) { part = it }
            }
            Side { Hairline() }
        }
        for (b in Library.bible) if (b.nt == (shown == "nt")) item(key = b.id) {
            ListRow(Library.name(b), b.lat, trailing = { Chevron() }) { onOpen(if (b.chapters == 1) "bible:${b.id}:1" else "bible:${b.id}") }
        }
    }
}

@Composable
internal fun BibleBookScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val b = Library.info(id) ?: return
    CellaPageFrame(Library.name(b), onBack) {
        item { Quiet(b.lat, Modifier.padding(top = 14.dp, bottom = 6.dp), TextAlign.Center) }
        for (row in (1..b.chapters).chunked(6)) item(key = row.first()) {
            Side {
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 6) {
                        val n = row.getOrNull(i)
                        Box(
                            Modifier.weight(1f).heightIn(min = 50.dp).then(if (n != null) Modifier.clickable(role = Role.Button) { onOpen("bible:$id:$n") } else Modifier),
                            contentAlignment = Alignment.Center,
                        ) { if (n != null) Text("$n", style = IntroiboType.current.body.copy(fontSize = scaledSp(19f)), color = IntroiboTheme.colors.primaryText) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BibleChapterScreen(id: String, chapter: Int, verse: Int, onBack: () -> Unit) {
    val repo = rememberProgress()
    var book by rememberSaveable { mutableStateOf(id) }
    var ch by rememberSaveable { mutableIntStateOf(chapter) }
    val info = Library.info(book) ?: return
    val n = ch.coerceIn(1, info.chapters)
    val text by produceState<Pair<String, BibleBook>?>(null, book) { value = withContext(Dispatchers.IO) { Library.book(book)?.let { book to it } } }
    LaunchedEffect(book, n) { repo.setBibleLast(book, n) }

    val both = Library.hasVernacular
    val mode = currentLanguageMode()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val show = if (!both) "lat" else picked ?: when (mode) { LanguageMode.LATIN_ONLY -> "lat"; LanguageMode.VERNACULAR -> "eng"; else -> "both" }

    fun turn(by: Int) {
        if (n + by in 1..info.chapters) { ch = n + by; return }
        val next = Library.bible.getOrNull(Library.bible.indexOf(info) + by) ?: return
        ch = if (by > 0) 1 else next.chapters
        book = next.id
    }
    val state = rememberLazyListState()
    val opened = text?.takeIf { it.first == book }?.second
    var sought by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(opened != null, book, n) {
        if (opened == null) return@LaunchedEffect
        // The verse the link named, once; then every chapter from its beginning.
        state.scrollToItem(if (!sought && verse > 1) verse else 0)
        sought = true
    }
    val first = Library.bible.firstOrNull()?.id == book && n == 1
    val end = Library.bible.lastOrNull()?.id == book && n == info.chapters
    CellaPageFrame(
        Library.title(BibleRef(book, n)), onBack, state = state,
        footer = { Turn(if (first) null else ({ turn(-1) }), if (end) null else ({ turn(1) })) },
    ) {
        item {
            if (both) Side(Modifier.padding(top = 4.dp)) { Choices(listOf("eng" to "English", "lat" to "Latin", "both" to ui("both", "Both")), show) { picked = it } }
        }
        val lat = opened?.lat?.getOrNull(n - 1) ?: emptyList()
        val eng = opened?.eng?.getOrNull(n - 1) ?: emptyList()
        for (v in lat.indices) item {
            val c = IntroiboTheme.colors
            val type = IntroiboType.current
            Side(Modifier.padding(vertical = 5.dp)) {
                androidx.compose.foundation.layout.Column {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = c.sanctuaryRed, fontSize = scaledSp(13f))) { append("${Library.verseNumber(book, n, v + 1)}  ") }
                            append(if (show == "lat") lat[v] else eng.getOrElse(v) { lat[v] })
                        },
                        style = type.body.copy(fontSize = scaledSp(18f)), lineHeight = scaledSp(26f), color = c.primaryText,
                    )
                    if (show == "both") Text(lat[v], style = type.body.copy(fontStyle = FontStyle.Italic), color = c.secondaryText, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

// ---- The Imitation of Christ ----

private val imitationIds: List<String> by lazy {
    Library.imitation.books.flatMapIndexed { b, book -> book.chapters.indices.map { "${b + 1}-${it + 1}" } }
}

private fun imitationChapter(id: String) = Library.imitation.books.getOrNull(id.substringBefore("-").toInt() - 1)?.chapters?.getOrNull(id.substringAfter("-").toInt() - 1)

@Composable
internal fun ImitationScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val latin = latinOnly() || !Library.hasVernacular
    var book by rememberSaveable { mutableStateOf("1") }
    CellaPageFrame(ui("imitation", "The Imitation of Christ"), onBack) {
        if (!Library.hasVernacular) item { Quiet(ui("latin_only", "The text is in Latin."), Modifier.padding(top = 14.dp)) }
        item {
            Side(Modifier.padding(top = 6.dp)) { Choices((1..Library.imitation.books.size).map { "$it" to CellaDay.roman(it) }, book) { book = it } }
            Side { Hairline() }
        }
        val b = Library.imitation.books.getOrNull(book.toInt() - 1) ?: return@CellaPageFrame
        item { Quiet(if (latin) b.lat else b.eng, Modifier.padding(vertical = 12.dp), TextAlign.Center) }
        b.chapters.forEachIndexed { i, ch ->
            item(key = "$book-$i") { ListRow("${i + 1}. " + if (latin) ch.lat else ch.eng, trailing = { Chevron() }) { onOpen("imitation:$book-${i + 1}") } }
        }
    }
}

@Composable
internal fun ImitationChapterScreen(id: String, onBack: () -> Unit) {
    var at by rememberSaveable { mutableStateOf(id) }
    val ch = imitationChapter(at) ?: return
    val hidden = latinOnly()
    var latin by rememberSaveable(hidden) { mutableStateOf(hidden) }
    val shown = latin || !Library.hasVernacular
    val state = rememberLazyListState()
    LaunchedEffect(at) { state.scrollToItem(0) }
    val i = imitationIds.indexOf(at)
    CellaPageFrame(
        CellaPages.bookAndChapter(at), onBack, state = state,
        footer = { Turn(imitationIds.getOrNull(i - 1)?.let { { at = it } }, imitationIds.getOrNull(i + 1)?.let { { at = it } }) },
    ) {
        item { ChapterTitle(if (shown) ch.lat else ch.eng) }
        if (Library.hasVernacular) item { LanguageChoice(latin) { latin = it } }
        paragraphs(if (shown) ch.l else ch.e)
    }
}

@Composable
private fun ChapterTitle(text: String) {
    Side(Modifier.padding(top = 20.dp, bottom = 8.dp)) {
        Text(
            text, style = IntroiboType.current.titleL.copy(fontStyle = FontStyle.Italic), color = IntroiboTheme.colors.primaryText,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---- The Liturgical Year ----

@Composable
internal fun YearScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    var vol by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(vol != 0) { vol = 0 }
    val volumes = remember { Library.year.map { it.vol to it.volTitle }.distinct() }
    val title = volumes.firstOrNull { it.first == vol }?.second ?: ui("year", "The Liturgical Year")
    CellaPageFrame(title, { if (vol != 0) vol = 0 else onBack() }, state = androidx.compose.runtime.key(vol) { rememberLazyListState() }) {
        if (vol == 0) {
            val today = GuerangerYear.chapters(LocalDate.now(), Library.year)
            if (today.isNotEmpty()) item { SectionHead(ui("today_heading", "Today")) }
            for (c in today) item(key = "t${c.id}") { ListRow(c.title, c.volTitle, trailing = { Chevron() }) { onOpen("year:${c.id}") } }
            item { SectionHead(ui("volumes", "Volumes")) }
            for ((n, name) in volumes) item(key = "v$n") { ListRow(name, trailing = { Chevron() }) { vol = n } }
        } else for (c in Library.year) if (c.vol == vol) item(key = c.id) { ListRow(c.title, trailing = { Chevron() }) { onOpen("year:${c.id}") } }
    }
}

@Composable
internal fun YearChapterScreen(id: Int, onBack: () -> Unit) {
    var at by rememberSaveable { mutableIntStateOf(id) }
    val i = remember(at) { Library.year.indexOfFirst { it.id == at } }
    val ch = Library.year.getOrNull(i) ?: return
    val text by produceState<Pair<Int, List<String>>?>(null, at) { value = withContext(Dispatchers.IO) { at to Library.yearText(ch) } }
    val state = rememberLazyListState()
    LaunchedEffect(at) { state.scrollToItem(0) }
    CellaPageFrame(
        ch.volTitle, onBack, state = state,
        footer = { Turn(Library.year.getOrNull(i - 1)?.let { { at = it.id } }, Library.year.getOrNull(i + 1)?.let { { at = it.id } }) },
    ) {
        item { ChapterTitle(ch.title) }
        paragraphs(text?.takeIf { it.first == at }?.second ?: emptyList())
    }
}
