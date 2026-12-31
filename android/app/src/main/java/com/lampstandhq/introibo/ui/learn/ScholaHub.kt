package com.lampstandhq.introibo.ui.learn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.model.ScholaChapter
import com.lampstandhq.introibo.data.model.ScholaCourse
import com.lampstandhq.introibo.data.model.ScholaLesson
import com.lampstandhq.introibo.data.schola.ScholaProgress
import com.lampstandhq.introibo.ui.cella.TitleBar
import com.lampstandhq.introibo.ui.reference.LiberSection
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun ScholaHub(
    course: ScholaCourse,
    progress: ScholaProgress,
    onOpen: (String) -> Unit,
    onReview: () -> Unit,
    onVocabulary: () -> Unit,
) {
    val c = IntroiboTheme.colors
    val today = LocalDate.now()
    val next = progress.continueWith(course)
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(c.pageBackground)) {
        // Liber sits below the whole course, so the title bar has a way down to it.
        TitleBar("Schola Latina", trailing = "Liber", onTrailing = {
            scope.launch { list.animateScrollToItem(list.layoutInfo.totalItemsCount - 2) }   // Liber, then the bottom space
        })

        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { Spacer(Modifier.height(20.dp)) }
            item { Pad { ContinueCard(course, progress, next, onOpen) } }
            item { Spacer(Modifier.height(16.dp)) }
            if (progress.words.isNotEmpty()) {
                item { Pad { ReviewCard(course, progress, today, onReview) } }
                item { Spacer(Modifier.height(22.dp)) }
            }

            // Chapters: open when started (or holding the next lesson, or
            // opened by a tap); the others sit two to a row as small cards.
            val open = course.chapters.associate { ch ->
                ch.id to (ch.id in expanded || next?.chapter == ch.id ||
                    course.lessonsIn(ch.id).any { it.id in progress.lessons })
            }
            val groups = mutableListOf<List<ScholaChapter>>()
            for (ch in course.chapters) {
                val last = groups.lastOrNull()
                if (open[ch.id] == false && last != null && open[last.first().id] == false && last.size < 2) {
                    groups[groups.size - 1] = last + ch
                } else groups += listOf(ch)
            }
            for (g in groups) {
                if (open[g.first().id] == true) {
                    val ch = g.first()
                    item(key = ch.id) {
                        Pad { ChapterSection(ch, course.lessonsIn(ch.id), progress, next, onOpen) }
                    }
                } else {
                    item(key = g.joinToString { it.id }) {
                        Pad {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                for (ch in g) ChapterTile(ch, course.lessonsIn(ch.id).size, Modifier.weight(1f)) { expanded = expanded + ch.id }
                                if (g.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(22.dp)) }
            }

            if (course.words.isNotEmpty()) {
                item { Pad { WordOfTheDay(course, today) } }
                item { Spacer(Modifier.height(22.dp)) }
            }
            item { Pad { VocabularyLink(progress.knownWords(course).size, onVocabulary) } }
            item { LiberSection() }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

/** Side gutter and a readable width on tablets. */
@Composable
internal fun Pad(content: @Composable () -> Unit) {
    Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 20.dp)) { content() }
}

@Composable
private fun ContinueCard(course: ScholaCourse, progress: ScholaProgress, next: ScholaLesson?, onOpen: (String) -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val gold = Color(0xFFD9B97A)
    val light = Color(0xFFF7F1E5)
    val soft = Color(0xFFE6DAC2)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2E211C), Color(0xFF3B2A23))))
            .then(if (next != null) Modifier.clickable(role = Role.Button) { onOpen(next.id) } else Modifier)
            .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (next == null) {
            Cap(ui("schola.done_label", "Omnia sigillata"), gold)
            Text(ui("schola.done_title", "Every lesson is sealed"), style = type.titleL, color = light)
            Text(ui("schola.done_sub", "Keep the words fresh in Repetitio, and read the Mass in Latin."), style = type.bodyIt, color = soft)
            return@Column
        }
        val started = progress.lessons.isNotEmpty()
        val st = progress.state(next.id)
        Cap(if (started) ui("schola.continue", "Perge · Continue") else ui("schola.start", "Incipe · Begin"), gold)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(roman(next.num), style = type.pageTitle.copy(fontSize = scaledSp(40f), fontWeight = FontWeight.Normal), color = gold)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(next.title, style = type.titleL, color = light)
                Text(next.latin, style = type.bodyIt, color = soft)
            }
        }
        val total = next.pages.size + 1
        val page = st.page.coerceIn(0, next.pages.size)
        Segments(total, page, done = gold, current = gold.copy(alpha = 0.55f), rest = light.copy(alpha = 0.22f), modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                ui("schola.page_of", "Page {0} of {1}").replace("{0}", "${page + 1}").replace("{1}", "$total") + " · " + next.summary,
                style = type.bodySm.copy(fontStyle = FontStyle.Italic),
                color = soft,
                modifier = Modifier.weight(1f).padding(end = 10.dp),
            )
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFFF2E3BE))
                    .clickable(role = Role.Button) { onOpen(next.id) }.padding(horizontal = 22.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Cap(ui("schola.perge", "Perge"), Color(0xFF2E211C)) }
        }
    }
}

@Composable
private fun ReviewCard(course: ScholaCourse, progress: ScholaProgress, today: LocalDate, onReview: () -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val due = progress.dueWords(course, today).size
    ScholaCard {
        Row(
            Modifier.fillMaxWidth()
                .then(if (due > 0) Modifier.clickable(role = Role.Button, onClick = onReview) else Modifier)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ReviewGlyph(c.sanctuaryRed)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Cap(ui("schola.review", "Repetitio · Review"), c.sanctuaryRed)
                val line = when {
                    due == 1 -> ui("schola.review_due_one", "1 word is ready to review")
                    due > 1 -> ui("schola.review_due", "{0} words are ready to review").replace("{0}", "$due")
                    else -> {
                        val nextDue = progress.words.values.minOfOrNull { it.due }?.let { LocalDate.parse(it) }
                        if (nextDue == null) ui("schola.review_none", "Nothing to review today")
                        else ui("schola.review_next", "Nothing due · next on {0}").replace(
                            "{0}", nextDue.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
                        )
                    }
                }
                Text(line, style = type.body, color = c.primaryText)
            }
            if (due > 0) {
                Box(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(20.dp))
                        .border(0.75.dp, c.sanctuaryRed, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) { Cap(ui("schola.review_begin", "Begin"), c.sanctuaryRed) }
            }
        }
    }
}

@Composable
private fun ReviewGlyph(color: Color) {
    Canvas(Modifier.size(34.dp)) {
        val u = size.width / 34f
        drawCircle(color, radius = 15.5f * u, style = Stroke(1f * u))
        val arc = Path().apply {
            // a 7-unit circle from the left round to the lower left, as in the mockup
            arcTo(androidx.compose.ui.geometry.Rect(10f * u, 10f * u, 24f * u, 24f * u), 180f, 300f, true)
        }
        drawPath(arc, color, style = Stroke(1.6f * u, cap = StrokeCap.Round))
        val head = Path().apply { moveTo(9f * u, 13f * u); lineTo(9f * u, 17.4f * u); lineTo(13.4f * u, 17.4f * u) }
        drawPath(head, color, style = Stroke(1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun ChapterHeader(ch: ScholaChapter) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp).semantics(mergeDescendants = true) { heading() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(roman(ch.num), style = type.pageTitle.copy(fontSize = scaledSp(28f), fontWeight = FontWeight.Normal), color = c.sanctuaryRed)
        Cap(ch.latin, c.sanctuaryRed, spacing = 0.25f)
        Text(ch.blurb, style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText, textAlign = TextAlign.Center)
        Ornament(Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ChapterSection(ch: ScholaChapter, lessons: List<ScholaLesson>, progress: ScholaProgress, next: ScholaLesson?, onOpen: (String) -> Unit) {
    val s = scholaColors()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChapterHeader(ch)
        ScholaCard {
            Column {
                lessons.forEachIndexed { i, l ->
                    LessonRow(l, progress, isNext = l.id == next?.id, onOpen = onOpen)
                    if (i < lessons.size - 1) Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.rule))
                }
            }
        }
    }
}

@Composable
private fun LessonRow(l: ScholaLesson, progress: ScholaProgress, isNext: Boolean, onOpen: (String) -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val st = progress.state(l.id)
    val inProgress = isNext && !st.passed && l.id in progress.lessons
    val total = l.pages.size + 1
    Column(
        Modifier.fillMaxWidth()
            .then(if (inProgress) Modifier.background(s.highlight) else Modifier)
            .clickable(role = Role.Button) { onOpen(l.id) }
            .padding(horizontal = 16.dp, vertical = if (inProgress) 14.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "${l.num}",
                style = type.titleM.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal),
                color = if (inProgress) c.sanctuaryRed else c.goldLeaf,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(30.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(l.title, style = type.body.copy(fontWeight = FontWeight.Medium), color = c.primaryText)
                Text(l.summary, style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText)
            }
            when {
                st.passed -> PassedSeal(Modifier.semantics { contentDescription = ui("schola.passed", "Passed") })
                inProgress -> Cap("${st.page.coerceAtMost(l.pages.size) + 1} / $total", c.sanctuaryRed)
            }
        }
        if (inProgress) {
            Box(Modifier.padding(start = 44.dp).fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(s.rule)) {
                Box(
                    Modifier.fillMaxWidth((st.page.toFloat() / total).coerceIn(0.02f, 1f)).height(2.dp)
                        .clip(RoundedCornerShape(1.dp)).background(c.goldLeaf)
                )
            }
        }
    }
}

@Composable
internal fun PassedSeal(modifier: Modifier = Modifier, size: Int = 26) {
    val gold = IntroiboTheme.colors.goldLeaf
    val paper = Color(0xFFF7F1E5)
    Canvas(modifier.size(size.dp)) {
        val u = this.size.width / 26f
        drawCircle(gold, radius = 12f * u)
        drawCircle(paper, radius = 9f * u, style = Stroke(0.8f * u))
        val tick = Path().apply { moveTo(8.5f * u, 13.2f * u); lineTo(11.5f * u, 16.2f * u); lineTo(17.5f * u, 9.8f * u) }
        drawPath(tick, paper, style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun ChapterTile(ch: ScholaChapter, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    ScholaCard(modifier) {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(roman(ch.num), style = type.pageTitle.copy(fontSize = scaledSp(24f), fontWeight = FontWeight.Normal), color = c.sanctuaryRed)
            Cap(ch.latin, c.sanctuaryRed, spacing = 0.22f)
            Text(
                ch.title + " · " + ui("schola.lessons_count", "{0} lessons").replace("{0}", "$count"),
                style = type.bodySm.copy(fontStyle = FontStyle.Italic),
                color = c.secondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WordOfTheDay(course: ScholaCourse, today: LocalDate) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val w = course.words[Math.floorMod(today.toEpochDay(), course.words.size.toLong()).toInt()]
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(c.goldLeaf))
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Cap(ui("schola.word_of_day", "Verbum Hodie"), c.goldLeaf)
            Text(w.lat, style = type.titleXL.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), color = c.primaryText, textAlign = TextAlign.Center)
            Text("[${w.phon}]", style = type.bodySm, color = c.secondaryText)
            Text(w.eng, style = type.bodyIt, color = c.primaryText, textAlign = TextAlign.Center)
        }
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(c.goldLeaf))
    }
}

@Composable
private fun VocabularyLink(known: Int, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    ScholaCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Cap(ui("schola.vocab", "Vocabularium"), c.sanctuaryRed)
                Text(
                    if (known == 0) ui("schola.vocab_none", "The words of each lesson gather here")
                    else ui("schola.vocab_count", "The {0} words you have met").replace("{0}", "$known"),
                    style = type.body, color = c.primaryText,
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.secondaryText)
        }
    }
}
