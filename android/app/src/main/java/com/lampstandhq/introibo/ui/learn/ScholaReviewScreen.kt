package com.lampstandhq.introibo.ui.learn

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.model.ScholaCourse
import com.lampstandhq.introibo.data.schola.ScholaProgress
import com.lampstandhq.introibo.data.schola.ScholaReview
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import java.time.LocalDate

/**
 * Repetitio: the words that are due, one question each. The set is drawn
 * once when the screen opens, so answering (which moves words out of
 * "due") does not reshuffle it.
 */
@Composable
internal fun ReviewScreen(
    course: ScholaCourse,
    progress: ScholaProgress,
    onAnswer: (String, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val seed = rememberSaveable { System.nanoTime() }
    val questions = remember {
        ScholaReview.questions(progress.dueWords(course, LocalDate.now()), progress.knownWords(course), seed = seed)
    }
    var index by rememberSaveable { mutableStateOf(0) }
    var picked by rememberSaveable { mutableStateOf(-1) }
    var right by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().background(c.pageBackground)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = ui("schola.close_review", "Close review") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, contentDescription = null, tint = c.primaryText) }
            if (questions.isNotEmpty()) {
                Segments(questions.size, index, done = c.sanctuaryRed, current = c.goldLeaf, rest = s.rule, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            } else Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(32.dp))
        }

        if (index >= questions.size) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Cap(ui("schola.review", "Repetitio · Review"), c.sanctuaryRed)
                Text(
                    if (questions.isEmpty()) ui("schola.review_none", "Nothing to review today")
                    else ui("schola.review_done", "{0} of {1} right").replace("{0}", "$right").replace("{1}", "${questions.size}"),
                    style = type.titleXL, color = c.primaryText, textAlign = TextAlign.Center,
                )
                Ornament()
                if (questions.isNotEmpty()) Text(
                    ui("schola.review_done_sub", "The words you knew come back later; the ones you missed, tomorrow."),
                    style = type.bodyIt, color = c.secondaryText, textAlign = TextAlign.Center,
                )
            }
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 22.dp), contentAlignment = Alignment.Center) {
                PrimaryButton(ui("schola.back", "Back to Schola"), modifier = Modifier.widthIn(max = 560.dp), onClick = onClose)
            }
            return@Column
        }

        val q = questions[index]
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 26.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Cap(
                    if (q.reverse) ui("schola.review_q_latin", "Which is the Latin?") else ui("schola.review_q_meaning", "What does it mean?"),
                    c.sanctuaryRed,
                )
                Spacer(Modifier.height(6.dp))
                if (q.reverse) {
                    Text(q.word.eng, style = type.titleXL.copy(fontWeight = FontWeight.Medium), color = c.primaryText, textAlign = TextAlign.Center)
                } else {
                    Text(q.word.lat, style = type.pageTitle.copy(fontSize = scaledSp(36f), fontWeight = FontWeight.Normal), color = c.primaryText, textAlign = TextAlign.Center)
                    Text("[${q.word.phon}]", style = type.bodySm, color = c.secondaryText)
                }
                Spacer(Modifier.height(10.dp))
                q.options.forEachIndexed { i, opt ->
                    val state = when {
                        picked < 0 -> 0
                        i == q.answer -> 1
                        i == picked -> 2
                        else -> 3
                    }
                    val (bg, line, fg) = when (state) {
                        1 -> Triple(s.rightBg, s.right, s.right)
                        2 -> Triple(s.wrongBg, s.wrong, s.wrong)
                        else -> Triple(s.card, s.cardLine, c.primaryText)
                    }
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).alpha(if (state == 3) 0.45f else 1f)
                            .clip(RoundedCornerShape(12.dp)).background(bg)
                            .border(if (state in 1..2) 1.dp else 0.75.dp, line, RoundedCornerShape(12.dp))
                            .clickable(enabled = picked < 0, role = Role.Button) {
                                picked = i
                                val ok = i == q.answer
                                if (ok) right += 1
                                onAnswer(q.word.id, ok)
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            opt,
                            style = if (q.reverse) type.titleM.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal) else type.body.copy(fontSize = type.titleM.fontSize),
                            color = fg, textAlign = TextAlign.Center,
                        )
                    }
                }
                if (picked >= 0) {
                    q.word.note?.let { Text(it, style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText, textAlign = TextAlign.Center) }
                    if (q.reverse) Text("${q.word.lat} [${q.word.phon}]", style = type.bodySm, color = c.secondaryText)
                }
            }
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 22.dp), contentAlignment = Alignment.Center) {
            PrimaryButton(ui("schola.next", "Continue"), enabled = picked >= 0, modifier = Modifier.widthIn(max = 560.dp)) {
                index += 1; picked = -1
            }
        }
    }
}

/** Vocabularium: the words of every passed lesson, by lesson, with when each comes back. */
@Composable
internal fun VocabularyScreen(course: ScholaCourse, progress: ScholaProgress, onClose: () -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val passed = course.lessons.filter { progress.passed(it.id) }

    Column(Modifier.fillMaxSize().background(c.pageBackground)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = ui("schola.back", "Back to Schola") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = c.primaryText) }
            Text(
                ui("schola.vocab", "Vocabularium"),
                style = type.titleM.copy(fontStyle = FontStyle.Italic),
                color = c.primaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Spacer(Modifier.width(48.dp))
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.cardLine))

        if (passed.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    ui("schola.vocab_empty", "Seal a lesson and its words gather here, ready for review."),
                    style = type.bodyIt, color = c.secondaryText, textAlign = TextAlign.Center,
                )
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            item { Spacer(Modifier.height(12.dp)) }
            for (l in passed) {
                item(key = "h-${l.id}") {
                    Pad {
                        Cap(ui("schola.lesson", "Lectio") + " " + roman(l.num) + " · " + l.title, c.sanctuaryRed, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                    }
                }
                item(key = "w-${l.id}") {
                    Pad {
                        ScholaCard {
                            Column {
                                val ws = l.words.mapNotNull { course.word(it) }
                                ws.forEachIndexed { i, w ->
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(w.lat, style = type.body.copy(fontStyle = FontStyle.Italic, fontSize = scaledSp(18f)), color = c.primaryText)
                                            Text("[${w.phon}]", style = type.captionSm.copy(fontStyle = FontStyle.Normal), color = c.tertiaryText)
                                        }
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                            Text(w.eng, style = type.body, color = c.secondaryText, textAlign = TextAlign.End)
                                            w.note?.let { Text(it, style = type.captionSm, color = c.tertiaryText, textAlign = TextAlign.End) }
                                        }
                                    }
                                    if (i < ws.size - 1) Box(Modifier.fillMaxWidth().height(0.5.dp).background(s.rule))
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}
