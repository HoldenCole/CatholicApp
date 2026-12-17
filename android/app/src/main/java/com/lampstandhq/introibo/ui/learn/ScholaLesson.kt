package com.lampstandhq.introibo.ui.learn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.model.ScholaCourse
import com.lampstandhq.introibo.data.model.ScholaLesson
import com.lampstandhq.introibo.data.model.ScholaPage
import com.lampstandhq.introibo.data.model.ScholaTable
import com.lampstandhq.introibo.data.schola.ScholaProgress
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp

/**
 * A lesson: its pages in order, then the check (one item at a time, scored),
 * then the seal (passed) or a "not yet" page. A passed lesson opens at its
 * first page again for re-reading; an unfinished one where it was left.
 */
@Composable
internal fun LessonScreen(
    course: ScholaCourse,
    lesson: ScholaLesson,
    progress: ScholaProgress,
    onReached: (Int) -> Unit,
    onCheckDone: (Int) -> Unit,
    onOpen: (String) -> Unit,
    onClose: () -> Unit,
) {
    val c = IntroiboTheme.colors
    val n = lesson.pages.size
    val start = remember(lesson.id) {
        val st = progress.state(lesson.id)
        if (st.passed) 0 else st.page.coerceIn(0, n)
    }
    var page by rememberSaveable(lesson.id) { mutableStateOf(start) }      // n = the check
    var checkIndex by rememberSaveable(lesson.id) { mutableStateOf(0) }
    var score by rememberSaveable(lesson.id) { mutableStateOf(0) }
    var attempt by rememberSaveable(lesson.id) { mutableStateOf(0) }
    var finished by rememberSaveable(lesson.id) { mutableStateOf(false) }
    var answered by rememberSaveable(lesson.id, page, checkIndex, attempt) { mutableStateOf(false) }

    if (finished) {
        val passed = score >= lesson.passMark
        val nextLesson = course.lessons.firstOrNull { it.num == lesson.num + 1 }
        if (passed) SealPage(lesson, score, nextLesson, onNext = { nextLesson?.let { onOpen(it.id) } }, onClose = onClose)
        else NotYetPage(
            lesson, score,
            onRetry = { finished = false; checkIndex = 0; score = 0; attempt += 1 },
            onReread = { finished = false; checkIndex = 0; score = 0; attempt += 1; page = 0 },
            onClose = onClose,
        )
        return
    }

    val inCheck = page >= n
    val item: ScholaPage? = if (inCheck) lesson.check.getOrNull(checkIndex) else lesson.pages[page]
    val needsAnswer = item?.isExercise == true || inCheck
    val scroll = rememberScrollState()
    LaunchedEffect(page, checkIndex, attempt) { scroll.scrollTo(0) }

    fun advance() {
        if (!inCheck) {
            page += 1
            onReached(page)
        } else if (checkIndex + 1 < lesson.check.size) {
            checkIndex += 1
        } else {
            onCheckDone(score)
            finished = true
        }
    }

    Column(Modifier.fillMaxSize().background(c.pageBackground)) {
        // Close, and the page segments (the last one is the check).
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = ui("schola.close", "Close lesson") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, contentDescription = null, tint = c.primaryText) }
            Segments(
                n + 1, page.coerceAtMost(n),
                done = c.sanctuaryRed, current = c.goldLeaf, rest = scholaColors().rule,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    .semantics { contentDescription = ui("schola.page_of", "Page {0} of {1}").replace("{0}", "${page.coerceAtMost(n) + 1}").replace("{1}", "${n + 1}") },
            )
            Spacer(Modifier.width(32.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 26.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (inCheck) {
                    Cap(
                        ui("schola.check", "Probatio · {0} of {1}").replace("{0}", "${checkIndex + 1}").replace("{1}", "${lesson.check.size}"),
                        c.sanctuaryRed, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    )
                }
                when {
                    item == null -> {}
                    item.isExercise || inCheck -> ExerciseView(item, key = "${lesson.id}:${if (inCheck) "c$checkIndex.$attempt" else "p$page"}") { right ->
                        answered = true
                        if (inCheck && right) score += 1
                    }
                    item.type == "reading" -> ReadingPage(lesson, item)
                    else -> TeachPage(lesson, item)
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 22.dp), contentAlignment = Alignment.Center) {
            val label = when {
                !inCheck && page == n - 1 -> ui("schola.to_check", "To the check")
                else -> ui("schola.next", "Continue")
            }
            PrimaryButton(label, enabled = !needsAnswer || answered, modifier = Modifier.widthIn(max = 560.dp)) { advance() }
        }
    }
}

@Composable
private fun LessonCap(lesson: ScholaLesson) {
    Cap(
        ui("schola.lesson", "Lectio") + " " + roman(lesson.num) + " · " + lesson.title,
        IntroiboTheme.colors.sanctuaryRed, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeachPage(lesson: ScholaLesson, p: ScholaPage) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    LessonCap(lesson)
    p.title?.let {
        Text(
            scholaInline(it, emphasis = c.sanctuaryRed), style = type.titleXL, color = c.primaryText,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { heading() },
        )
    }
    p.body?.let { md ->
        scholaParagraphs(md).forEach { Text(it, style = type.body.copy(fontSize = scaledSp(18f), lineHeight = scaledSp(26f)), color = c.primaryText) }
    }
    p.example?.let { ex ->
        ScholaCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ex.gloss.isNotEmpty()) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ex.gloss.forEach { g ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(g.lat, style = type.titleL.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), color = if (g.mark) c.sanctuaryRed else c.primaryText)
                                if (g.mark) Box(Modifier.width(40.dp).height(1.5.dp).background(c.goldLeaf))
                                Text(g.eng, style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(scholaColors().rule))
                } else {
                    Text(ex.lat, style = type.titleL.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), color = c.primaryText, textAlign = TextAlign.Center)
                }
                Text(ex.eng, style = type.bodyIt, color = c.secondaryText, textAlign = TextAlign.Center)
            }
        }
    }
    p.table?.let { TableBlock(it) }
    p.note?.let { md ->
        scholaParagraphs(md).forEach { Text(it, style = type.bodyIt.copy(fontSize = scaledSp(15f)), color = c.secondaryText) }
    }
}

@Composable
private fun TableBlock(t: ScholaTable) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        t.caption?.let { Cap(it, c.sanctuaryRed) }
        Column {
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(c.goldLeaf))
            t.head?.let { head ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    head.forEach { Cap(it, c.tertiaryText, modifier = Modifier.weight(1f)) }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.rule))
            }
            t.rows.forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp, horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { i, cell ->
                        Text(
                            scholaInline(cell),
                            style = if (i == 0) type.body.copy(fontStyle = FontStyle.Italic, fontSize = scaledSp(18f)) else type.body,
                            color = if (i == 0) c.primaryText else c.secondaryText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.rule))
            }
        }
    }
}

@Composable
private fun ReadingPage(lesson: ScholaLesson, p: ScholaPage) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    LessonCap(lesson)
    p.title?.let { Text(it, style = type.titleXL, color = c.primaryText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { heading() }) }
    Column {
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(c.goldLeaf))
        p.lines.orEmpty().forEach { line ->
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(line.lat, style = type.titleM.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), color = c.primaryText)
                line.phon?.let { Text(it, style = type.captionSm.copy(fontStyle = FontStyle.Normal), color = c.tertiaryText) }
                Text(line.eng, style = type.body, color = c.secondaryText)
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.rule))
        }
    }
}

@Composable
private fun Seal(modifier: Modifier = Modifier) {
    val red = Color(0xFF68121A)
    val ribbon = Color(0xFF8C1B25)
    val gold = Color(0xFFC49E5C)
    Canvas(modifier.size(150.dp)) {
        val u = size.width / 150f
        fun P(vararg pts: Float) = Path().apply { moveTo(pts[0] * u, pts[1] * u); var i = 2; while (i < pts.size) { lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }; close() }
        drawPath(P(30f, 120f, 20f, 144f, 36f, 138f, 45f, 151f, 54f, 127f), ribbon)
        drawPath(P(120f, 120f, 130f, 144f, 114f, 138f, 105f, 151f, 96f, 127f), ribbon)
        drawCircle(red, radius = 70f * u)
        drawCircle(gold, radius = 61f * u, style = Stroke(1.2f * u))
        drawCircle(gold, radius = 56f * u, style = Stroke(0.6f * u, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2f * u, 4f * u))))
        val cream = Color(0xFFE9CF96)
        drawLine(cream, Offset(75f * u, 46f * u), Offset(75f * u, 104f * u), 5f * u, StrokeCap.Round)
        drawLine(cream, Offset(57f * u, 62f * u), Offset(93f * u, 62f * u), 5f * u, StrokeCap.Round)
    }
}

@Composable
private fun ResultFrame(content: @Composable () -> Unit, buttons: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(IntroiboTheme.colors.pageBackground).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, top = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) { content() }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 28.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    }
}

@Composable
private fun SealPage(lesson: ScholaLesson, score: Int, next: ScholaLesson?, onNext: () -> Unit, onClose: () -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    ResultFrame(
        content = {
            Seal(Modifier.semantics { contentDescription = ui("schola.sealed_a11y", "Lesson sealed") })
            Cap(ui("schola.lesson", "Lectio") + " " + roman(lesson.num) + " · " + ui("schola.sealed", "sigillata"), c.sanctuaryRed)
            Text(lesson.title, style = type.titleXL.copy(fontWeight = FontWeight.Bold), color = c.primaryText, textAlign = TextAlign.Center)
            Text(
                ui("schola.passed_score", "You passed the check, {0} of {1}.").replace("{0}", "$score").replace("{1}", "${lesson.check.size}"),
                style = type.bodyIt.copy(fontSize = scaledSp(18f)), color = c.secondaryText, textAlign = TextAlign.Center,
            )
            Ornament()
            ScholaCard {
                Column {
                    ResultRow(ui("schola.you_learned", "You learned"), lesson.summary)
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.rule))
                    ResultRow(
                        ui("schola.added_review", "Added to Repetitio"),
                        ui("schola.n_words", "{0} words").replace("{0}", "${lesson.words.size}"),
                    )
                }
            }
        },
        buttons = {
            if (next != null) PrimaryButton(ui("schola.next_lesson", "Next · {0}").replace("{0}", next.title), onClick = onNext)
            QuietButton(ui("schola.back", "Back to Schola"), onClick = onClose)
        },
    )
}

@Composable
private fun ResultRow(label: String, value: String) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = type.body, color = c.primaryText, modifier = Modifier.padding(end = 12.dp))
        Text(value, style = type.bodyIt, color = c.secondaryText, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun NotYetPage(lesson: ScholaLesson, score: Int, onRetry: () -> Unit, onReread: () -> Unit, onClose: () -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    ResultFrame(
        content = {
            Box(Modifier.size(96.dp).clip(CircleShape).border(1.dp, c.goldLeaf, CircleShape), contentAlignment = Alignment.Center) {
                Text(roman(lesson.num), style = type.pageTitle.copy(fontWeight = FontWeight.Normal), color = c.sanctuaryRed)
            }
            Cap(ui("schola.not_yet", "Nondum · Not yet"), c.sanctuaryRed)
            Text(lesson.title, style = type.titleXL.copy(fontWeight = FontWeight.Bold), color = c.primaryText, textAlign = TextAlign.Center)
            Text(
                ui("schola.not_yet_score", "{0} of {1} right. The seal needs {2}.")
                    .replace("{0}", "$score").replace("{1}", "${lesson.check.size}").replace("{2}", "${lesson.passMark}"),
                style = type.bodyIt.copy(fontSize = scaledSp(18f)), color = c.secondaryText, textAlign = TextAlign.Center,
            )
            Ornament()
            Text(ui("schola.not_yet_sub", "Look over the pages again, or try the check once more. Nothing is lost."), style = type.body, color = c.secondaryText, textAlign = TextAlign.Center)
        },
        buttons = {
            PrimaryButton(ui("schola.retry", "Try the check again"), onClick = onRetry)
            QuietButton(ui("schola.reread", "Read the lesson again"), onClick = onReread)
            QuietButton(ui("schola.back", "Back to Schola"), onClick = onClose)
        },
    )
}
