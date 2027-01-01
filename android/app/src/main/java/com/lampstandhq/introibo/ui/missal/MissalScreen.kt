package com.lampstandhq.introibo.ui.missal

import com.lampstandhq.introibo.ui.navigation.LocalLinkOpener
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.content.MassPart
import com.lampstandhq.introibo.data.content.MassPlan
import com.lampstandhq.introibo.data.content.MassStep
import com.lampstandhq.introibo.export.MassHTMLExporter
import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.model.AddedPrayer
import com.lampstandhq.introibo.data.model.MassProper
import com.lampstandhq.introibo.data.model.MissalSection
import com.lampstandhq.introibo.data.model.ProperReading
import com.lampstandhq.introibo.data.model.ProperText
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.SettingsRepository
import com.lampstandhq.introibo.ui.components.BilingualLine
import com.lampstandhq.introibo.ui.components.SmallLabel
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Missal (Missa) tab screen. Displays the interleaved Ordinary + Propers
 * of the Mass of [date]. Ported from iOS MissalView.swift.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissalScreen(date: LocalDate = LocalDate.now()) {
    val context = LocalContext.current
    val colors = IntroiboTheme.colors
    val type = IntroiboType.current

    val settingsRepo = remember { SettingsRepository(context) }
    val rite by settingsRepo.missalRite.collectAsState(initial = MissalRite.RITE_1962)
    val showLeonine by settingsRepo.showLeoninePrayers.collectAsState(initial = true)

    var showProperDetail by rememberSaveable { mutableStateOf(false) }

    // Rebuild context and proper whenever the rite setting changes so a
    // 1955/pre-1955 user sees their rite's Mass (iOS parity).
    val ctx = remember(date, rite) { LiturgicalContext.forDate(date, rite = rite) }
    val todayProper = remember(date, rite) {
        ContentStore.properForDate(ctx.date, rite) ?: ctx.properSlug?.let { ContentStore.proper(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground),
    ) {
        // Top app bar
        TopAppBar(
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = todayProper?.englishTitle ?: "Ordo Missae",
                        style = type.titleM.copy(fontStyle = FontStyle.Italic),
                        color = colors.primaryText,
                    )
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallLabel(text = rite.short, color = colors.goldLeaf)
                        if (todayProper != null) {
                            Text(
                                text = "  ·  ",
                                style = type.captionSm,
                                color = colors.tertiaryText,
                            )
                            Text(
                                text = ContentStore.uiString("missal.view_propers", "View Propers"),
                                style = type.captionSm.copy(fontStyle = FontStyle.Italic),
                                color = colors.sanctuaryRed,
                                modifier = Modifier.clickable { showProperDetail = true },
                            )
                        }
                    }
                }
            },
            actions = {
                var showShareMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { showShareMenu = true }) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = ContentStore.uiString("common.share", "Share"),
                            tint = colors.sanctuaryRed,
                        )
                    }
                    DropdownMenu(expanded = showShareMenu, onDismissRequest = { showShareMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(ContentStore.uiString("share.pdf", "Share as PDF")) },
                            onClick = {
                                showShareMenu = false
                                val items = buildFullMassItems(todayProper, rite, ctx, showLeonine)
                                val html = com.lampstandhq.introibo.export.MassHTMLExporter.massHTML(
                                    title = todayProper?.title ?: "Ordo Miss\u00e6",
                                    englishTitle = todayProper?.englishTitle ?: rite.short,
                                    sections = items.map { it.toHtmlSection() },
                                )
                                com.lampstandhq.introibo.export.PDFExporter.sharePDF(
                                    context, html,
                                    fileName = todayProper?.title ?: "Ordo Missae",
                                    title = ContentStore.uiString("missal.share_mass", "Share Mass"),
                                )
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(ContentStore.uiString("share.text", "Share as Text")) },
                            onClick = {
                                showShareMenu = false
                                val shareText = buildFullMassText(todayProper, rite, ctx, showLeonine)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    this.type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, ContentStore.uiString("missal.share_mass", "Share Mass")))
                            },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.pageBackground,
            ),
        )

        // Mass content
        val steps = remember(todayProper, ctx, rite, showLeonine) {
            todayProper?.let { MassPlan.steps(it, ctx, rite, showLeonine) }.orEmpty()
        }
        val parts = remember(steps) { MassPlan.contents(steps) }
        val list = rememberLazyListState()
        val scope = rememberCoroutineScope()
        LazyColumn(
            state = list,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            if (todayProper != null) {
                // The parts of a day with ceremonies, to go to them by. The
                // steps follow the spacer and this list.
                if (parts.isNotEmpty()) item(key = "parts") {
                    MassPartsList(parts.map { it.first }) { i -> scope.launch { list.animateScrollToItem(parts[i].second + 2) } }
                }
                // Interleaved Mass: Ordinary + Propers
                interleavedMassItems(steps)
            } else {
                // Ordinary only — hide sections that appear only when selected
                // for a specific season/feast/rite (iOS parity).
                items(
                    items = MassPlan.ordinaryOnly(),
                    key = { it.slug },
                ) { section ->
                    OrdinarySectionBlock(section = section)
                }
            }

            item { Spacer(Modifier.height(40.dp)) }
        }
    }

    // Proper detail dialog
    if (showProperDetail && todayProper != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showProperDetail = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val openLink = LocalLinkOpener.current
            ProperScreen(
                proper = todayProper,
                onDismiss = { showProperDetail = false },
                onLinkTap = { showProperDetail = false; openLink(it) },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Interleaved Mass content
// ---------------------------------------------------------------------------

/** The Latin half of a proper section's label. iOS mirror: MissalView.latinLabel. */
internal fun latinLabel(part: MassPart): String = when (part) {
    MassPart.INTROIT -> "Introitus"
    MassPart.COLLECT -> "Orátio"
    MassPart.LESSON -> "Léctio"
    MassPart.EPISTLE -> "Léctio"
    MassPart.GRADUAL -> "Graduále"
    MassPart.ALLELUIA -> "Allelúja"
    MassPart.TRACT -> "Tractus"
    MassPart.SEQUENCE -> "Sequéntia"
    MassPart.GOSPEL -> "Evangélium"
    MassPart.OFFERTORY -> "Offertórium"
    MassPart.SECRET -> "Secréta"
    MassPart.COMMUNION -> "Commúnio"
    MassPart.POSTCOMMUNION -> "Postcommúnio"
    MassPart.SUPER_POPULUM -> "Orátio super pópulum"
    MassPart.HYMN -> "Hymnus"
}

/** The vernacular half of a proper section's label. */
internal fun partName(part: MassPart): String = when (part) {
    MassPart.INTROIT -> MassPartName.introit
    MassPart.COLLECT -> MassPartName.collect
    MassPart.LESSON -> MassPartName.lesson
    MassPart.EPISTLE -> MassPartName.epistle
    MassPart.GRADUAL -> MassPartName.gradual
    MassPart.ALLELUIA -> MassPartName.alleluia
    MassPart.TRACT -> MassPartName.tract
    MassPart.SEQUENCE -> MassPartName.sequence
    MassPart.GOSPEL -> MassPartName.gospel
    MassPart.OFFERTORY -> MassPartName.offertory
    MassPart.SECRET -> MassPartName.secret
    MassPart.COMMUNION -> MassPartName.communion
    MassPart.POSTCOMMUNION -> MassPartName.postcommunion
    MassPart.SUPER_POPULUM -> MassPartName.superPopulum
    MassPart.HYMN -> MassPartName.hymn
}

/**
 * The day's Mass, Ordinary and propers interleaved. The order and every
 * rubric (Psalm 42, Glória, Credo, preface, Canon, dismissal, Last Gospel,
 * the Triduum) live in MassPlan, shared with the share/PDF walk below.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.interleavedMassItems(
    steps: List<MassStep>,
) {
    steps.forEachIndexed { i, step ->
        when (step) {
            is MassStep.Ordinary -> item(key = "ordinary_${i}_${step.section.slug}") {
                OrdinarySectionBlock(section = step.section)
            }
            is MassStep.Proper -> item(key = "proper_$i") {
                ProperSection(latin = latinLabel(step.part), subtitle = partName(step.part), text = step.text)
            }
            is MassStep.Reading -> item(key = "reading_$i") {
                ReadingSection(latin = latinLabel(step.part), subtitle = partName(step.part), reading = step.reading)
            }
            is MassStep.Added -> item(key = "added_$i") {
                AddedPrayerSection(step.prayer)
            }
        }
    }
}

/** The names of the day's parts, one to a line; a tap goes to the part. */
@Composable
internal fun MassPartsList(names: List<String>, onTap: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        names.forEachIndexed { i, name ->
            Text(
                text = name,
                style = IntroiboType.current.titleM,
                color = IntroiboTheme.colors.sanctuaryRed,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTap(i) }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Ordinary section
// ---------------------------------------------------------------------------

@Composable
fun OrdinarySectionBlock(section: MissalSection) {
    val colors = IntroiboTheme.colors
    val type = IntroiboType.current

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Section label with gold dividers
        section.label?.let { label ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(0.5.dp)
                        .background(colors.goldLeaf.copy(alpha = 0.4f)),
                )
                SmallLabel(
                    text = label,
                    color = colors.sanctuaryRed,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(0.5.dp)
                        .background(colors.goldLeaf.copy(alpha = 0.4f)),
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        // Title + English subtitle
        Text(
            text = section.title,
            style = type.titleL.copy(fontStyle = FontStyle.Italic),
            color = colors.primaryText,
        )
        section.english?.let { eng ->
            Text(
                text = eng,
                style = type.captionSm.copy(fontStyle = FontStyle.Italic),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Spacer(Modifier.height(8.dp))

        // Body lines
        section.body.forEach { line ->
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                // Rubric in red italic
                line.rubric?.let { rubric ->
                    Text(
                        text = rubric,
                        style = type.captionSm.copy(fontStyle = FontStyle.Italic),
                        color = colors.sanctuaryRed,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                BilingualLine(lat = line.lat, eng = line.eng, sideBySide = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Proper section
// ---------------------------------------------------------------------------

@Composable
fun ProperSection(
    latin: String,
    subtitle: String,
    text: ProperText,
) {
    val colors = IntroiboTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .padding(start = 4.dp),
    ) {
        // Header with red dividers
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(colors.sanctuaryRed.copy(alpha = 0.5f)),
            )
            SmallLabel(
                text = "$latin  ·  $subtitle",
                color = colors.sanctuaryRed,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(colors.sanctuaryRed.copy(alpha = 0.5f)),
            )
        }

        Spacer(Modifier.height(8.dp))

        // Red left bar accent
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .background(colors.sanctuaryRed.copy(alpha = 0.15f)),
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                BilingualLine(lat = text.lat, eng = text.eng, sideBySide = true)
            }
        }
    }
}

/** A commemoration or other second prayer, under the Collect, Secret or Postcommunion. */
@Composable
fun AddedPrayerSection(prayer: AddedPrayer) {
    val colors = IntroiboTheme.colors
    val type = IntroiboType.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .padding(start = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .background(colors.sanctuaryRed.copy(alpha = 0.15f)),
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(text = MassPartName.heading(prayer).uppercase(), style = type.smallLabel, color = colors.sanctuaryRed)
            MassPartName.underHeading(prayer).forEach { line ->
                Text(
                    text = line,
                    style = type.captionSm.copy(fontStyle = FontStyle.Italic),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            BilingualLine(lat = prayer.text.lat, eng = prayer.text.eng, sideBySide = true)
        }
    }
}

// ---------------------------------------------------------------------------
// Reading section (has a scripture reference)
// ---------------------------------------------------------------------------

@Composable
fun ReadingSection(
    latin: String,
    subtitle: String,
    reading: ProperReading,
) {
    val colors = IntroiboTheme.colors
    val type = IntroiboType.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .padding(start = 4.dp),
    ) {
        // Header with red dividers
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(colors.sanctuaryRed.copy(alpha = 0.5f)),
            )
            SmallLabel(
                text = "$latin  ·  $subtitle",
                color = colors.sanctuaryRed,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(colors.sanctuaryRed.copy(alpha = 0.5f)),
            )
        }

        Spacer(Modifier.height(8.dp))

        // Red left bar accent
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .background(colors.sanctuaryRed.copy(alpha = 0.15f)),
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                if (reading.ref.isNotEmpty()) {
                    Text(
                        text = reading.ref,
                        style = type.captionSm,
                        color = colors.goldLeaf,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                BilingualLine(lat = reading.lat, eng = reading.eng, sideBySide = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Full Mass text export
// ---------------------------------------------------------------------------

/**
 * One shared walk of the interleaved Mass (Ordinary + Propers). The text
 * share and the PDF render from the same items so they can never drift.
 */
private sealed class MassShareItem {
    /** An Ordinary section; canonStyle marks the Canon's bespoke text layout. */
    data class Ordinary(
        val title: String,
        val english: String?,
        val pairs: List<Pair<String, String>>,
        val canonStyle: Boolean = false,
    ) : MassShareItem()

    data class ProperText(
        val label: String,
        val lat: String,
        val eng: String,
        val ref: String? = null,
    ) : MassShareItem()

    fun toHtmlSection(): MassHTMLExporter.MassSection = when (this) {
        is Ordinary -> MassHTMLExporter.MassSection(
            label = english?.let { "$title  ·  $it" } ?: title,
            lat = pairs.joinToString("\n") { it.first },
            eng = pairs.joinToString("\n") { it.second },
        )
        is ProperText -> MassHTMLExporter.MassSection(label, lat, eng, ref)
    }
}

private fun buildFullMassItems(
    proper: MassProper?,
    rite: MissalRite,
    ctx: LiturgicalContext,
    showLeonine: Boolean = true,
): List<MassShareItem> {
    if (proper == null) {
        return MassPlan.ordinaryOnly().map { section ->
            val body = section.body.map { MassPlan.withJosephClause(it, rite) }
            MassShareItem.Ordinary(
                title = section.title,
                english = section.english,
                pairs = body.map { it.lat to it.eng },
                canonStyle = section.slug == "canon",
            )
        }
    }
    return MassPlan.steps(proper, ctx, rite, showLeonine).map { step ->
        when (step) {
            is MassStep.Ordinary -> MassShareItem.Ordinary(
                title = step.section.title,
                english = step.section.english,
                pairs = step.section.body.map { it.lat to it.eng },
                canonStyle = step.canon,
            )
            is MassStep.Proper -> MassShareItem.ProperText(
                label = if (step.part == MassPart.ALLELUIA) latinLabel(step.part)
                else "${latinLabel(step.part)} · ${partName(step.part)}",
                lat = step.text.lat,
                eng = step.text.eng,
            )
            is MassStep.Reading -> MassShareItem.ProperText(
                label = "${latinLabel(step.part)} · ${partName(step.part)}",
                lat = step.reading.lat,
                eng = step.reading.eng,
                ref = step.reading.ref,
            )
            is MassStep.Added -> MassShareItem.ProperText(
                label = MassPartName.heading(step.prayer),
                lat = step.prayer.text.lat,
                eng = step.prayer.text.eng,
                ref = MassPartName.underHeading(step.prayer).joinToString("; "),
            )
        }
    }
}

private fun buildFullMassText(
    proper: MassProper?,
    rite: MissalRite,
    ctx: LiturgicalContext,
    showLeonine: Boolean = true,
): String {
    val lines = mutableListOf<String>()

    if (proper != null) {
        lines.add("✠ ${proper.title}")
        lines.add("  ${proper.englishTitle}")
        lines.add("  ${rite.short}")
    } else {
        lines.add("✠ Ordo Missæ")
        lines.add("  ${rite.short}")
    }
    lines.add("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
    lines.add("")

    buildFullMassItems(proper, rite, ctx, showLeonine).forEach { item ->
        when (item) {
            is MassShareItem.Ordinary -> {
                if (item.canonStyle) {
                    lines.add("=== ${item.title} ===")
                    item.english?.let { lines.add(it) }
                } else {
                    var header = "══ ${item.title.uppercase()}"
                    item.english?.let { header += " · $it" }
                    lines.add("$header ══")
                }
                lines.add("")
                item.pairs.forEach { (lat, eng) ->
                    lines.add(lat)
                    lines.add(eng)
                    lines.add("")
                }
            }
            is MassShareItem.ProperText -> {
                lines.add("┌ ${item.label.uppercase()}")
                if (!item.ref.isNullOrEmpty()) lines.add("│ ${item.ref}")
                lines.add("│")
                item.lat.lines().filter { it.isNotEmpty() }.forEach { lines.add("│  $it") }
                lines.add("│")
                item.eng.lines().filter { it.isNotEmpty() }.forEach { lines.add("│  $it") }
                lines.add("└─────")
                lines.add("")
            }
        }
    }

    lines.add("— Introibo (app.introibo) —")
    return lines.joinToString("\n")
}
