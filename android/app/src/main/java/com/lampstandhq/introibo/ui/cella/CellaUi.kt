package com.lampstandhq.introibo.ui.cella

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.ui.components.SmallLabel
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp

/**
 * The look of the Cella tab and its library, in the manner of the other tabs:
 * the dark band of Hodie and the prayers over a page that is prayed or read,
 * small capitals between gold rules over the parts of a list, and plain lines
 * divided by hairlines, no cards. iOS mirror: Introibo/Screens/Cella/CellaUI.swift.
 */
internal fun ui(key: String, en: String): String = CellaDay.ui(key, en)

internal val SIDE = 28.dp

@Composable
internal fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.5.dp).background(IntroiboTheme.colors.goldLeaf.copy(alpha = 0.4f)))
}

/** The head of a page keeps the top; a text too short to fill the rest stands in the middle of it. */
internal object BelowTheHead : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val above = (totalSize - sizes.sum()).coerceAtLeast(0) / 2
        var y = 0
        for (i in sizes.indices) {
            outPositions[i] = if (i == 0) 0 else y + above
            y += sizes[i]
        }
    }
}

/**
 * A page with a title bar over a list, at a readable width on tablets. With
 * [dark] its first item is a [Band], and the bar is part of it. [content] is
 * given the height of the list, for a page that is to fill the screen.
 */
@Composable
internal fun CellaPageFrame(
    title: String,
    onBack: () -> Unit,
    dark: Boolean = false,
    state: LazyListState = rememberLazyListState(),
    footer: (@Composable () -> Unit)? = null,
    content: LazyListScope.(Dp) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(IntroiboTheme.colors.pageBackground)) {
        if (dark) DarkBar(title, onBack) else BackBar(title, onBack)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val height = maxHeight
            LazyColumn(
                Modifier.fillMaxSize(),
                state = state,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (dark) BelowTheHead else Arrangement.Top,
            ) {
                content(height)
                item { Spacer(Modifier.height(36.dp)) }
            }
        }
        footer?.invoke()
    }
}

/** The title over a tab that has no band: the Schola. */
@Composable
internal fun TitleBar(title: String, trailing: String, onTrailing: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(
            title, style = IntroiboType.current.titleM.copy(fontStyle = FontStyle.Italic), color = IntroiboTheme.colors.primaryText,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 96.dp).semantics { heading() },
        )
        TextLink(trailing, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), onClick = onTrailing)
    }
    Hairline()
}

@Composable
private fun BackBar(title: String, onBack: () -> Unit) {
    val c = IntroiboTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, ContentStore.uiString("common.back", "Back"), tint = c.sanctuaryRed) }
        Text(
            title, style = IntroiboType.current.titleM, color = c.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp).semantics { heading() },
        )
    }
}

/** The bar over a [Band]: the way out, what is being read, and [end]. */
@Composable
internal fun DarkBar(title: String, onBack: () -> Unit, close: Boolean = false, end: (@Composable () -> Unit)? = null) {
    val c = IntroiboTheme.colors
    Row(Modifier.fillMaxWidth().background(c.walnut).heightIn(min = 52.dp).padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            if (close) Icon(Icons.Filled.Close, ContentStore.uiString("common.close", "Close"), tint = c.goldLeaf)
            else Icon(Icons.AutoMirrored.Filled.ArrowBack, ContentStore.uiString("common.back", "Back"), tint = c.goldLeaf)
        }
        SmallLabel(title, c.goldLeaf, Modifier.weight(1f).padding(horizontal = 4.dp), TextAlign.Center)
        Box(Modifier.widthIn(min = 40.dp)) { end?.invoke() }
    }
}

/** The dark band at the head of a page, as on Hodie and over every prayer. */
@Composable
internal fun Band(title: String, sub: String = "", numeral: String = "", content: @Composable ColumnScope.() -> Unit = {}) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.walnut, c.walnutHi))).padding(horizontal = SIDE).padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (numeral.isNotEmpty()) Text(numeral, style = type.pageTitle, color = c.goldLeaf)
        // A long title is set smaller, and so is one under its numeral.
        val small = numeral.isNotEmpty() || title.length > 24
        Text(
            title, style = if (small) type.titleL.copy(fontStyle = FontStyle.Italic) else type.pageTitle,
            color = c.ivory, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
        )
        if (sub.isNotBlank()) Text(
            sub.uppercase(), style = type.captionSm.copy(letterSpacing = 2.sp), color = c.muted,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
        content()
        Box(Modifier.padding(top = 12.dp, bottom = 18.dp).width(60.dp).height(0.5.dp).background(c.goldLeaf.copy(alpha = 0.4f)))
    }
}

/** The readable column every row sits in. */
@Composable
internal fun Side(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = SIDE)) { content() }
}

/** What a list is, over it: its Latin name, and a line about it. */
@Composable
internal fun ListHead(latin: String, about: String = "") {
    val c = IntroiboTheme.colors
    Side(Modifier.padding(top = 10.dp, bottom = 14.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            SmallLabel(latin, c.sanctuaryRed, align = TextAlign.Center)
            if (about.isNotBlank()) Text(
                about, style = IntroiboType.current.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** The heading of a part of a list, between two rules. */
@Composable
internal fun SectionHead(text: String, modifier: Modifier = Modifier) {
    Side(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Hairline(Modifier.weight(1f))
            SmallLabel(text, IntroiboTheme.colors.sanctuaryRed, Modifier.widthIn(max = 220.dp).semantics { heading() }, TextAlign.Center)
            Hairline(Modifier.weight(1f))
        }
    }
}

/**
 * A line of a list: an optional tick, title, a quiet second line, and something
 * at the end. [long]: the second line is a text to read, not a name.
 */
@Composable
internal fun ListRow(
    title: String,
    sub: String = "",
    done: Boolean = false,
    long: Boolean = false,
    height: Dp = 56.dp,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    Side {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                    .heightIn(min = height).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Column(Modifier.weight(1f)) {
                    Text(title, style = type.titleM.copy(fontStyle = FontStyle.Italic), color = if (done) c.tertiaryText else c.primaryText)
                    if (sub.isNotBlank()) Text(
                        sub, style = if (long) type.bodySm.copy(fontStyle = FontStyle.Italic) else type.captionSm,
                        color = c.secondaryText, modifier = Modifier.padding(top = 1.dp),
                    )
                }
                if (trailing != null) Box(Modifier.padding(start = 12.dp)) { trailing() }
            }
            Hairline()
        }
    }
}

/** The gold mark at the end of a line that opens something. */
@Composable
internal fun Chevron() {
    Text("›", style = IntroiboType.current.titleL, color = IntroiboTheme.colors.goldLeaf, modifier = Modifier.clearAndSetSemantics { })
}

/** The round tick before a row. [onToggle] null: shown, but not for that day. */
@Composable
internal fun Tick(done: Boolean, label: String, onToggle: (() -> Unit)?) {
    val c = IntroiboTheme.colors
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .then(if (onToggle != null) Modifier.clickable(role = Role.Checkbox, onClick = onToggle) else Modifier)
            .semantics {
                contentDescription = label
                stateDescription = if (done) ui("done", "Done") else ui("not_done", "Not done")
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (done) c.goldLeaf else Color.Transparent)
                .border(1.2.dp, c.goldLeaf.copy(alpha = if (onToggle == null) 0.35f else 0.9f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (done) Icon(Icons.Filled.Check, null, tint = c.pageBackground, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
internal fun SwitchRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = IntroiboTheme.colors
    ListRow(title, trailing = {
        Switch(
            checked = on, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.sanctuaryRed, checkedTrackColor = c.sanctuaryRed.copy(alpha = 0.3f),
                uncheckedThumbColor = c.goldLeaf, uncheckedTrackColor = Color.Transparent, uncheckedBorderColor = c.goldLeaf,
            ),
        )
    }, onClick = { onChange(!on) })
}

/** Words side by side, the chosen one underlined: the times of day, English and Latin. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Choices(options: List<Pair<String, String>>, chosen: String, modifier: Modifier = Modifier, onChoose: (String) -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for ((id, label) in options) {
            val on = id == chosen
            Column(
                Modifier.clickable(role = Role.Tab) { onChoose(id) }.heightIn(min = 44.dp).padding(horizontal = 6.dp)
                    .semantics { stateDescription = if (on) ui("chosen", "Selected") else "" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(label, style = type.titleM.copy(fontSize = scaledSp(16f), fontStyle = FontStyle.Italic), color = if (on) c.sanctuaryRed else c.secondaryText, maxLines = 1)
                Box(Modifier.padding(top = 4.dp).size(width = 34.dp, height = 1.dp).background(if (on) c.sanctuaryRed else Color.Transparent))
            }
        }
    }
}

/** The wide red button that goes on, as in the Rosary; [quiet], only its outline, as on a saint's page. */
@Composable
internal fun RedButton(text: String, modifier: Modifier = Modifier, quiet: Boolean = false, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(if (quiet) Modifier.border(0.5.dp, c.sanctuaryRed.copy(alpha = 0.6f)) else Modifier.background(c.sanctuaryRed))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        SmallLabel(text, if (quiet) c.sanctuaryRed else if (c.pageBackground.luminance() < 0.3f) c.walnut else c.parchment, align = TextAlign.Center)
    }
}

@Composable
internal fun TextLink(text: String, modifier: Modifier = Modifier, color: Color = IntroiboTheme.colors.sanctuaryRed, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        SmallLabel(text, color, align = TextAlign.Center)
    }
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Side(modifier) {
        Text(text, style = IntroiboType.current.bodySm.copy(fontStyle = FontStyle.Italic), color = IntroiboTheme.colors.secondaryText, textAlign = align, modifier = Modifier.fillMaxWidth())
    }
}
