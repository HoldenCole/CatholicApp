package com.lampstandhq.introibo.ui.cella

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp

/**
 * The look of the Cella tab and its library: plain lists divided by
 * hairlines, no cards. iOS mirror: Introibo/Screens/Cella/CellaUI.swift.
 */
internal fun ui(key: String, en: String): String = CellaDay.ui(key, en)

internal val SIDE = 22.dp

@Composable
internal fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.5.dp).background(IntroiboTheme.colors.goldLeaf.copy(alpha = 0.45f)))
}

/** A page with a title bar over a list, at a readable width on tablets. */
@Composable
internal fun CellaPageFrame(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: String? = null,
    onTrailing: () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    footer: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val c = IntroiboTheme.colors
    Column(Modifier.fillMaxSize().background(c.pageBackground)) {
        TitleBar(title, onBack, trailing, onTrailing)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = state,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
            item { Spacer(Modifier.height(36.dp)) }
        }
        footer?.invoke()
    }
}

@Composable
internal fun TitleBar(title: String, onBack: (() -> Unit)? = null, trailing: String? = null, onTrailing: () -> Unit = {}) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, ContentStore.uiString("common.back", "Back"), tint = c.sanctuaryRed)
        }
        Text(
            title,
            style = type.titleM.copy(fontStyle = FontStyle.Italic),
            color = c.primaryText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = if (trailing != null) 104.dp else 56.dp).semantics { heading() },
        )
        if (trailing != null) TextLink(trailing, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), onTrailing)
    }
    Hairline()
}

/** The readable column every row sits in. */
@Composable
internal fun Side(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = SIDE)) { content() }
}

@Composable
internal fun SectionHead(text: String, modifier: Modifier = Modifier) {
    Side(modifier) {
        Text(
            text,
            style = IntroiboType.current.titleM.copy(fontStyle = FontStyle.Italic, fontSize = scaledSp(19f)),
            color = IntroiboTheme.colors.sanctuaryRed,
            modifier = Modifier.padding(top = 26.dp, bottom = 6.dp).semantics { heading() },
        )
    }
}

/** A line of a list: an optional tick or number, title, a quiet second line, and something at the end. */
@Composable
internal fun ListRow(
    title: String,
    sub: String = "",
    done: Boolean = false,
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
                    .heightIn(min = 52.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Column(Modifier.weight(1f)) {
                    Text(title, style = type.body.copy(fontSize = scaledSp(18f)), color = if (done) c.tertiaryText else c.primaryText)
                    if (sub.isNotBlank()) Text(sub, style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText)
                }
                trailing?.invoke()
            }
            Hairline()
        }
    }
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
@Composable
internal fun Choices(options: List<Pair<String, String>>, chosen: String, modifier: Modifier = Modifier, onChoose: (String) -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for ((id, label) in options) {
            val on = id == chosen
            Column(
                Modifier.clickable(role = Role.Tab) { onChoose(id) }.heightIn(min = 44.dp).padding(horizontal = 8.dp)
                    .semantics { stateDescription = if (on) ui("chosen", "Selected") else "" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(label, style = type.body.copy(fontSize = scaledSp(17f), fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) c.sanctuaryRed else c.secondaryText)
                Box(Modifier.padding(top = 3.dp).size(width = 34.dp, height = 2.dp).background(if (on) c.sanctuaryRed else Color.Transparent))
            }
        }
    }
}

/** The wide red button. */
@Composable
internal fun RedButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = IntroiboTheme.colors
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(c.sanctuaryRed)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = IntroiboType.current.body.copy(fontSize = scaledSp(18f)),
            color = if (c.pageBackground.luminance() < 0.3f) c.walnut else c.parchment, textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun TextLink(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, style = IntroiboType.current.body.copy(fontSize = scaledSp(16f)), color = IntroiboTheme.colors.sanctuaryRed)
    }
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Side(modifier) {
        Text(text, style = IntroiboType.current.bodySm.copy(fontStyle = FontStyle.Italic), color = IntroiboTheme.colors.secondaryText, textAlign = align, modifier = Modifier.fillMaxWidth())
    }
}
