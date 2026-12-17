package com.lampstandhq.introibo.ui.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.model.ScholaPage
import com.lampstandhq.introibo.data.schola.ScholaGrading
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import kotlin.random.Random

/**
 * One exercise (choose, match, build, fill). Answers once: [onResult] fires
 * with right or wrong, and the feedback panel appears with `explain`.
 * [key] identifies the exercise so its state survives recomposition but not
 * a move to another exercise. The order of shuffled options is seeded by it.
 */
@Composable
internal fun ExerciseView(page: ScholaPage, key: String, onResult: (Boolean) -> Unit) {
    val seed = key.hashCode().toLong()
    var result by rememberSaveable(key) { mutableStateOf<Boolean?>(null) }
    val answer: (Boolean) -> Unit = { r -> if (result == null) { result = r; onResult(r) } }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Cap(
            ui("schola.exercise", "Exercitium") + " · " + when (page.kind) {
                "match" -> ui("schola.kind.match", "Match")
                "build" -> ui("schola.kind.build", "Build the phrase")
                "fill" -> ui("schola.kind.fill", "Fill the gap")
                else -> ui("schola.kind.choose", "Choose")
            },
            IntroiboTheme.colors.sanctuaryRed,
            align = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        when (page.kind) {
            "match" -> MatchExercise(page, key, seed, result, answer)
            "build" -> BuildExercise(page, key, seed, result, answer)
            "fill" -> OptionsExercise(page, key, seed, result, answer, fill = true)
            else -> OptionsExercise(page, key, seed, result, answer, fill = false)
        }
        AnimatedVisibility(result != null, enter = fadeIn() + slideInVertically { it / 3 }) {
            Feedback(right = result == true, page = page)
        }
    }
}

@Composable
private fun Prompt(md: String?, fallback: String) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val text = md?.takeIf { it.isNotBlank() } ?: fallback
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        scholaParagraphs(text, emphasis = c.sanctuaryRed).forEach {
            Text(it, style = type.titleL.copy(fontWeight = FontWeight.Medium), color = c.primaryText, textAlign = TextAlign.Center)
        }
    }
}

// ---- choose / fill ----------------------------------------------------------

@Composable
private fun OptionsExercise(page: ScholaPage, key: String, seed: Long, result: Boolean?, answer: (Boolean) -> Unit, fill: Boolean) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val options = page.options.orEmpty()
    val order = remember(key) { options.indices.shuffled(Random(seed)) }
    var picked by rememberSaveable(key) { mutableStateOf(-1) }
    val latinOptions = (page.side ?: if (fill) "lat" else "eng") == "lat"

    if (fill) {
        Prompt(page.prompt, ui("schola.fill_prompt", "Choose the missing word"))
        val shown = if (picked >= 0) options[picked] else "＿＿＿"
        ScholaCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(page.before.orEmpty())
                        pushStyle(androidx.compose.ui.text.SpanStyle(
                            color = when (result) { true -> s.right; false -> s.wrong; null -> c.sanctuaryRed },
                            fontWeight = FontWeight.SemiBold,
                        ))
                        append(shown)
                        pop()
                        append(page.after.orEmpty())
                    },
                    style = type.titleL.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal),
                    color = c.primaryText,
                    textAlign = TextAlign.Center,
                )
                page.eng?.let { Text(it, style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText, textAlign = TextAlign.Center) }
            }
        }
    } else {
        Prompt(page.prompt, "")
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (i in order) {
            val state = when {
                result == null -> OptionState.Idle
                i == page.answer -> OptionState.Right
                i == picked -> OptionState.Wrong
                else -> OptionState.Faded
            }
            OptionButton(options[i], latin = latinOptions, state = state, enabled = result == null) {
                picked = i
                answer(ScholaGrading.option(page, i))
            }
        }
    }
}

private enum class OptionState { Idle, Right, Wrong, Faded }

@Composable
private fun OptionButton(text: String, latin: Boolean, state: OptionState, enabled: Boolean, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val (bg, line) = when (state) {
        OptionState.Right -> s.rightBg to s.right
        OptionState.Wrong -> s.wrongBg to s.wrong
        else -> s.card to s.cardLine
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .alpha(if (state == OptionState.Faded) 0.45f else 1f)
            .clip(RoundedCornerShape(12.dp)).background(bg)
            .border(if (state == OptionState.Right || state == OptionState.Wrong) 1.dp else 0.75.dp, line, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { selected = state == OptionState.Right || state == OptionState.Wrong }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (latin) type.titleM.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal) else type.body.copy(fontSize = type.titleM.fontSize),
            color = when (state) { OptionState.Right -> s.right; OptionState.Wrong -> s.wrong; else -> c.primaryText },
            textAlign = TextAlign.Center,
        )
    }
}

// ---- match ------------------------------------------------------------------

@Composable
private fun MatchExercise(page: ScholaPage, key: String, seed: Long, result: Boolean?, answer: (Boolean) -> Unit) {
    val pairs = page.pairs.orEmpty().filter { it.size == 2 }
    val right = remember(key) { pairs.indices.shuffled(Random(seed)) }
    var selected by rememberSaveable(key) { mutableStateOf(-1) }       // left index waiting for a partner
    var matched by rememberSaveable(key) { mutableStateOf(listOf<Int>()) }
    var mistakes by rememberSaveable(key) { mutableStateOf(0) }
    var flash by rememberSaveable(key) { mutableStateOf(-1) }          // right index just tried wrongly

    Prompt(page.prompt, ui("schola.match_prompt", "Match each word to its meaning."))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            pairs.forEachIndexed { i, p ->
                MatchCell(
                    p[0], latin = true,
                    state = when { i in matched -> OptionState.Right; i == selected -> OptionState.Idle; else -> OptionState.Idle },
                    chosen = i == selected,
                    enabled = result == null && i !in matched,
                ) { selected = if (selected == i) -1 else i; flash = -1 }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (j in right) {
                MatchCell(
                    pairs[j][1], latin = false,
                    state = when { j in matched -> OptionState.Right; j == flash -> OptionState.Wrong; else -> OptionState.Idle },
                    chosen = false,
                    enabled = result == null && j !in matched && selected >= 0,
                ) {
                    if (selected == j) {
                        matched = matched + j; selected = -1; flash = -1
                        if (matched.size == pairs.size) answer(mistakes == 0)
                    } else { mistakes += 1; flash = j }
                }
            }
        }
    }
}

@Composable
private fun MatchCell(text: String, latin: Boolean, state: OptionState, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val (bg, line) = when {
        state == OptionState.Right -> s.rightBg to s.rightLine
        state == OptionState.Wrong -> s.wrongBg to s.wrong
        chosen -> s.highlight to c.sanctuaryRed
        else -> s.card to s.cardLine
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp)).background(bg)
            .border(if (chosen) 1.5.dp else 0.75.dp, line, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { selected = chosen }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (latin) type.body.copy(fontStyle = FontStyle.Italic, fontSize = type.titleM.fontSize) else type.body,
            color = when (state) { OptionState.Right -> s.right; OptionState.Wrong -> s.wrong; else -> c.primaryText },
            textAlign = TextAlign.Center,
        )
    }
}

// ---- build ------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildExercise(page: ScholaPage, key: String, seed: Long, result: Boolean?, answer: (Boolean) -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val type = IntroiboType.current
    val target = page.tiles.orEmpty()
    val bank = remember(key) { (target + page.extra.orEmpty()).shuffled(Random(seed)) }
    var placed by rememberSaveable(key) { mutableStateOf(listOf<Int>()) }   // indices into bank

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(ui("schola.build_prompt", "Put the Latin in order:"), style = type.body, color = c.secondaryText)
        scholaParagraphs(page.prompt.orEmpty(), emphasis = c.sanctuaryRed).forEach {
            Text(it, style = type.titleL.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium), color = c.primaryText, textAlign = TextAlign.Center)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(c.goldLeaf))
        FlowRow(
            Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            placed.forEach { bi ->
                val tone = when (result) { true -> s.right; false -> s.wrong; null -> null }
                Tile(bank[bi], tone = tone, enabled = result == null) { placed = placed - bi }
            }
        }
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(c.goldLeaf))
    }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        bank.forEachIndexed { bi, w ->
            val used = bi in placed
            Box(Modifier.alpha(if (used || result != null) 0.35f else 1f)) {
                Tile(w, tone = null, enabled = !used && result == null) {
                    val next = placed + bi
                    placed = next
                    if (next.size == target.size) answer(ScholaGrading.build(page, next.map { bank[it] }))
                }
            }
        }
    }
}

@Composable
private fun Tile(text: String, tone: Color?, enabled: Boolean, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    val s = scholaColors()
    val line = tone ?: s.cardLine
    Box(
        Modifier.heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp)).background(s.card)
            .border(if (tone != null) 1.dp else 0.75.dp, line, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = IntroiboType.current.titleM.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), color = tone ?: c.primaryText)
    }
}

// ---- feedback ---------------------------------------------------------------

@Composable
private fun Feedback(right: Boolean, page: ScholaPage) {
    val s = scholaColors()
    val type = IntroiboType.current
    val tone = if (right) s.right else s.wrong
    val correct: String? = if (right) null else when (page.kind) {
        "build" -> page.tiles.orEmpty().joinToString(" ")
        "match" -> null
        else -> page.answer?.let { page.options?.getOrNull(it) }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (right) s.rightBg else s.wrongBg)
            .border(0.5.dp, if (right) s.rightLine else s.wrongLine, RoundedCornerShape(12.dp))
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.padding(top = 2.dp).size(24.dp)) {
            val u = size.width / 24f
            drawCircle(tone, radius = 11f * u)
            val p = Path()
            if (right) { p.moveTo(7.5f * u, 12.3f * u); p.lineTo(10.5f * u, 15.3f * u); p.lineTo(16.5f * u, 9f * u) }
            else { p.moveTo(8.5f * u, 8.5f * u); p.lineTo(15.5f * u, 15.5f * u); p.moveTo(15.5f * u, 8.5f * u); p.lineTo(8.5f * u, 15.5f * u) }
            drawPath(p, if (s.dark) Color(0xFF1A130C) else Color(0xFFFDFAF4), style = Stroke(1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (right) ui("schola.right", "Recte!") else ui("schola.wrong", "Non recte"),
                style = type.titleM.copy(fontWeight = FontWeight.Bold),
                color = tone,
            )
            correct?.let {
                Text(
                    scholaInline(ui("schola.answer_was", "The answer: {0}").replace("{0}", "*$it*")),
                    style = type.body, color = tone,
                )
            }
            page.explain?.let { md ->
                scholaParagraphs(md).forEach { Text(it, style = type.body, color = tone) }
            }
        }
    }
}

@Composable
private fun <T> remember(key: Any?, calc: () -> T): T = androidx.compose.runtime.remember(key) { calc() }
