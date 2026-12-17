package com.lampstandhq.introibo.ui.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType

/**
 * Shared look of the Schola tab: the colours the mockups add on top of the
 * app palette (card surface, right/wrong), the small markdown of the lesson
 * file, Roman numerals, and the buttons. iOS mirror: ScholaUI.swift.
 */
@Immutable
internal data class ScholaColors(
    val card: Color,
    val cardLine: Color,
    val rule: Color,
    val highlight: Color,
    val right: Color,
    val rightBg: Color,
    val rightLine: Color,
    val wrong: Color,
    val wrongBg: Color,
    val wrongLine: Color,
    val dark: Boolean,
)

@Composable
internal fun scholaColors(): ScholaColors {
    val c = IntroiboTheme.colors
    val dark = c.pageBackground.luminance() < 0.3f
    return if (dark) ScholaColors(
        card = Color.White.copy(alpha = 0.05f).compositeOver(c.pageBackground),
        cardLine = c.goldLeaf.copy(alpha = 0.28f),
        rule = c.goldLeaf.copy(alpha = 0.16f),
        highlight = c.goldLeaf.copy(alpha = 0.12f).compositeOver(c.pageBackground),
        right = Color(0xFFA9C793), rightBg = Color(0xFF26301F), rightLine = Color(0xFF4F6B3D),
        wrong = Color(0xFFE79A8E), wrongBg = Color(0xFF3A221F), wrongLine = Color(0xFF8C3A2E),
        dark = true,
    ) else ScholaColors(
        card = Color.White.copy(alpha = 0.55f).compositeOver(c.pageBackground),
        cardLine = c.goldLeaf.copy(alpha = 0.32f),
        rule = c.goldLeaf.copy(alpha = 0.18f),
        highlight = c.goldLeaf.copy(alpha = 0.12f).compositeOver(c.pageBackground),
        right = Color(0xFF3E5530), rightBg = Color(0xFFEEF2E6), rightLine = Color(0xFFB9C9A8),
        wrong = Color(0xFF7A2A20), wrongBg = Color(0xFFF7E8E3), wrongLine = Color(0xFFE0B5AA),
        dark = false,
    )
}

internal fun ui(key: String, default: String): String = ContentStore.uiString(key, default)

private val ROMAN = listOf(
    1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
    50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
)

internal fun roman(n: Int): String {
    var x = n
    return buildString { for ((v, s) in ROMAN) while (x >= v) { append(s); x -= v } }
}

/**
 * The lesson file's markdown: `**bold**`, `*italic*`, paragraphs split by a
 * blank line. Returns one AnnotatedString per paragraph.
 */
internal fun scholaParagraphs(md: String, emphasis: Color? = null): List<AnnotatedString> =
    md.trim().split(Regex("\n\\s*\n")).filter { it.isNotBlank() }.map { scholaInline(it.trim().replace('\n', ' '), emphasis) }

internal fun scholaInline(text: String, emphasis: Color? = null): AnnotatedString = buildAnnotatedString {
    // A marker counts only when it has a partner later on; a lone `*` (the
    // psalm asterisk) stays literal.
    val boldAt = mutableSetOf<Int>()
    val italicAt = mutableSetOf<Int>()
    run {
        var i = 0
        var openBold = -1
        var openItalic = -1
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                if (openBold < 0) openBold = i else { boldAt += openBold; boldAt += i; openBold = -1 }
                i += 2
            } else if (text[i] == '*') {
                if (openItalic < 0) openItalic = i else { italicAt += openItalic; italicAt += i; openItalic = -1 }
                i += 1
            } else i += 1
        }
    }
    var bold = false
    var italic = false
    var i = 0
    val buf = StringBuilder()
    fun flush() {
        if (buf.isEmpty()) return
        val style = SpanStyle(
            fontWeight = if (bold) FontWeight.SemiBold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
            color = if (italic && emphasis != null) emphasis else Color.Unspecified,
        )
        if (bold || italic) { pushStyle(style); append(buf.toString()); pop() } else append(buf.toString())
        buf.clear()
    }
    while (i < text.length) {
        when {
            i in boldAt -> { flush(); bold = !bold; i += 2 }
            i in italicAt -> { flush(); italic = !italic; i += 1 }
            text.startsWith("**", i) -> { buf.append("**"); i += 2 }
            else -> { buf.append(text[i]); i += 1 }
        }
    }
    flush()
}

/** A small capitals label, as in the mockups (Cormorant, tracked). */
@Composable
internal fun Cap(text: String, color: Color, modifier: Modifier = Modifier, align: TextAlign? = null, spacing: Float = 0.2f) {
    Text(
        text = text.uppercase(),
        style = IntroiboType.current.smallLabel.copy(fontStyle = FontStyle.Normal, letterSpacing = spacing.em),
        color = color,
        textAlign = align,
        modifier = modifier,
    )
}

/** The gold rule with a diamond, under chapter headings and on the seal page. */
@Composable
internal fun Ornament(modifier: Modifier = Modifier) {
    val gold = IntroiboTheme.colors.goldLeaf
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(48.dp).height(0.75.dp).background(gold))
        Box(Modifier.size(6.dp).rotate(45f).background(gold))
        Box(Modifier.width(48.dp).height(0.75.dp).background(gold))
    }
}

/** The wide maroon button at the foot of lesson pages. */
@Composable
internal fun PrimaryButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    val bg = if (enabled) c.sanctuaryRed else c.sanctuaryRed.copy(alpha = 0.35f)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = IntroiboType.current.smallLabel.copy(fontStyle = FontStyle.Normal, letterSpacing = 0.14.em, fontSize = IntroiboType.current.bodySm.fontSize),
            color = if (scholaColors().dark) c.walnut else c.parchment,
            textAlign = TextAlign.Center,
        )
    }
}

/** A quiet text button (Back to Schola, Read the lesson again). */
@Composable
internal fun QuietButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = IntroiboType.current.bodyIt, color = IntroiboTheme.colors.sanctuaryRed)
    }
}

/** A rounded card with the hairline border of the mockups. */
@Composable
internal fun ScholaCard(modifier: Modifier = Modifier, background: Color? = null, content: @Composable () -> Unit) {
    val s = scholaColors()
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background ?: s.card)
            .border(0.5.dp, s.cardLine, RoundedCornerShape(12.dp)),
    ) { content() }
}

/** Progress segments: done in [done], the current one in [current], the rest in [rest]. */
@Composable
internal fun Segments(count: Int, reached: Int, done: Color, current: Color, rest: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val col = when {
                i < reached -> done
                i == reached -> current
                else -> rest
            }
            Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(col))
        }
    }
}

internal fun TextStyle.latin(): TextStyle = copy(fontStyle = FontStyle.Italic)
