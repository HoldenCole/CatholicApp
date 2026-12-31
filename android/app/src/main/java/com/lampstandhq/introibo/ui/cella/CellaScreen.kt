package com.lampstandhq.introibo.ui.cella

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.cella.CellaItem
import com.lampstandhq.introibo.data.cella.CellaPlan
import com.lampstandhq.introibo.data.cella.Library
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.liturgical.LiturgicalNames
import com.lampstandhq.introibo.data.liturgical.VernacularDates
import com.lampstandhq.introibo.storage.progress.UserProgressRepository
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.SettingsRepository
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Links whose own screen is opened at once, with nothing of ours to read first. */
private fun opensElsewhere(id: String) = id.startsWith("prayer:office-") || id.startsWith("open:") || id.startsWith("saint:")

/**
 * The Cella tab: the reader's own prayers, devotions, practices and readings
 * for a day, in one list. iOS mirror: Introibo/Screens/Cella/CellaView.swift.
 */
@Composable
internal fun CellaScreen(
    onOpen: (String) -> Unit,
    onCustomize: () -> Unit,
    onSpirituality: () -> Unit,
    onRead: (LocalDate, List<String>) -> Unit,
) {
    val context = LocalContext.current
    val repo = rememberProgress()
    val settings = remember { SettingsRepository(context) }
    val rite by remember { settings.missalRite }.collectAsState(initial = MissalRite.RITE_1962)
    val latin = latinOnly()
    val scope = rememberCoroutineScope()

    // The day shown, and the day it was chosen on: the next morning opens on the new day.
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var opened by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var time by rememberSaveable { mutableStateOf(timeNow()) }
    LifecycleResumeEffect(Unit) {
        val now = LocalDate.now().toEpochDay()
        if (opened != now) { opened = now; day = now; time = timeNow() }
        onPauseOrDispose { }
    }
    val date = LocalDate.ofEpochDay(day)
    val today = LocalDate.ofEpochDay(opened)

    val kept = rememberKept(repo)
    val saint by remember { repo.followedSaint }.collectAsState(initial = null)
    val prayed by remember(day) { repo.completedPrayers(date) }.collectAsState(initial = emptySet())
    val done by remember(day) { repo.cellaDone(date) }.collectAsState(initial = emptySet())
    val rosary by remember { repo.rosaryLastDate }.collectAsState(initial = null)
    val bibleLast by remember { repo.bibleLast }.collectAsState(initial = null)

    val items = remember(kept, saint, day, rite, latin, ContentStore.currentVernacular) {
        kept?.let { CellaDay.items(date, it.plan, it.rule, saint, rite, latin) } ?: emptyList()
    }
    fun isDone(i: CellaItem): Boolean = when {
        i.prayer != null -> i.prayer in prayed
        i.novena != null -> kept?.plan?.novenaPrayed(i.novena!!, date) == true
        i.id == "open:rosary" -> i.id in done || rosary == date
        else -> i.id in done
    }
    @Composable
    fun Row(i: CellaItem) {
        val ticked = isDone(i)
        ListRow(
            i.title, i.sub, ticked,
            leading = { Tick(ticked, i.title, if (date > today) null else ({ scope.launch { repo.tick(i, date, !ticked) } })) },
            onClick = { if (opensElsewhere(i.id)) onOpen(i.id) else onRead(date, listOf(i.id)) },
        )
    }

    CellaPageFrame("Cella", trailing = ui("customize", "Customize"), onTrailing = onCustomize) {
        item { WeekStrip(date, today) { day = it.toEpochDay() } }
        item {
            Side {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val type = IntroiboType.current
                    val c = IntroiboTheme.colors
                    Text(VernacularDates.weekdayLongDate(date).replaceFirstChar { it.uppercase() }, style = type.body, color = c.primaryText, textAlign = TextAlign.Center)
                    Text(CellaDay.dayName(date, rite, latin), style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.secondaryText, textAlign = TextAlign.Center)
                    if (date != today) TextLink(ui("today", "Back to today")) { day = opened }
                }
            }
        }
        if (kept == null) return@CellaPageFrame

        if (kept.plan.arrange == "kind") {
            for ((kind, name) in listOf(
                CellaItem.Kind.DEVOTION to ui("devotions", "Devotions"),
                CellaItem.Kind.PRACTICE to ui("practices", "Practices"),
                CellaItem.Kind.READING to ui("readings", "Readings"),
            )) {
                val of = items.filter { it.kind == kind }
                if (of.isEmpty()) continue
                item { SectionHead(name) }
                for (i in of) item(key = i.id) { Row(i) }
            }
            begin(items.filter { it.at != "allday" && !isDone(it) }, ui("begin", "Begin")) { onRead(date, it) }
        } else {
            item {
                Side { Choices(listOf("morning", "midday", "evening").map { it to timeName(it) }, time, Modifier.padding(top = 4.dp)) { time = it } }
                Side { Hairline() }
            }
            val now = items.filter { it.at == time }
            for (i in now) item(key = i.id) { Row(i) }
            if (now.isEmpty()) item { Quiet(ui("empty", "Nothing is set for this time of day."), Modifier.padding(vertical = 22.dp), TextAlign.Center) }
            begin(now.filter { !isDone(it) }, when (time) {
                "morning" -> ui("begin_morning", "Begin morning prayer")
                "midday" -> ui("begin_midday", "Begin midday prayer")
                else -> ui("begin_evening", "Begin evening prayer")
            }) { onRead(date, it) }
            val all = items.filter { it.at == "allday" }
            if (all.isNotEmpty()) {
                item { SectionHead(timeName("allday")) }
                for (i in all) item(key = i.id) { Row(i) }
            }
        }

        if (kept.plan.shows(CellaPlan.NOTES)) {
            item { SectionHead(ui("notes", "Notes")) }
            item(key = "note:$day") { NoteField(repo, date) }
        }
        if (kept.isEmpty) item {
            Spacer(Modifier.height(18.dp))
            ListRow(ui("choose", "Choose your spirituality"), ui("choose_sub", "Carmelite, Benedictine, Dominican and others"), trailing = { Chevron() }, onClick = onSpirituality)
        }

        item { SectionHead(ui("library", "Library")) }
        item { ListRow(ui("bible", "The Holy Bible"), bibleSub(bibleLast), trailing = { Chevron() }) { onOpen("bible:") } }
        item { ListRow(ui("imitation", "The Imitation of Christ"), "Thomas a Kempis", trailing = { Chevron() }) { onOpen("imitation:") } }
        if (Library.hasVernacular) item {
            ListRow(ui("year", "The Liturgical Year"), "Dom Prosper Guéranger", trailing = { Chevron() }) { onOpen("year:") }
        }
    }
}

private fun timeNow(): String = LocalTime.now().hour.let { if (it < 12) "morning" else if (it < 17) "midday" else "evening" }

/** "Continue at Matthew 5", or what the Bible is. */
internal fun bibleSub(last: String?): String {
    val at = last?.split(":")?.takeIf { it.size == 2 && Library.info(it[0]) != null }
        ?: return if (Library.hasVernacular) "Douay-Rheims · Vulgata" else "Biblia Sacra Vulgata"
    return ui("continue_at", "Continue at {0}").replace("{0}", Library.title(com.lampstandhq.introibo.data.cella.BibleRef(at[0], at[1].toIntOrNull() ?: 1)))
}

/** The button under the list; it opens what is not yet done, except what has a screen of its own. */
private fun androidx.compose.foundation.lazy.LazyListScope.begin(items: List<CellaItem>, label: String, onRead: (List<String>) -> Unit) {
    if (items.isNotEmpty()) item {
        Side(Modifier.padding(top = 20.dp)) { RedButton(label) { onRead(items.map { it.id }) } }
    }
}

@Composable
internal fun Chevron() {
    Icon(Icons.Filled.ChevronRight, null, tint = IntroiboTheme.colors.goldLeaf, modifier = Modifier.size(22.dp))
}

@Composable
private fun WeekStrip(date: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val sunday = date.minusDays((date.dayOfWeek.value % 7).toLong())
    Side(Modifier.padding(top = 10.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onPick(date.minusWeeks(1)) }, Modifier.width(32.dp)) { Icon(Icons.Filled.ChevronLeft, ui("week_before", "The week before"), tint = c.goldLeaf) }
            for (i in 0L..6L) {
                val d = sunday.plusDays(i)
                val on = d == date
                Column(
                    Modifier.weight(1f).clip(CircleShape).clickable(role = Role.Button) { onPick(d) }.heightIn(min = 52.dp)
                        .clearAndSetSemantics { contentDescription = VernacularDates.weekdayDayMonth(d); selected = on; onClick { onPick(d); true } },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(LiturgicalNames.weekdayAbbrev(i.toInt()).take(1).uppercase(), style = type.captionSm.copy(fontStyle = FontStyle.Normal), color = c.secondaryText)
                    Box(Modifier.padding(top = 2.dp).size(32.dp).clip(CircleShape).background(if (on) c.sanctuaryRed else Color.Transparent), contentAlignment = Alignment.Center) {
                        Text(
                            "${d.dayOfMonth}",
                            style = type.body.copy(fontWeight = if (on || d == today) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (on) c.pageBackground else if (d == today) c.sanctuaryRed else c.primaryText,
                        )
                    }
                }
            }
            IconButton({ onPick(date.plusWeeks(1)) }, Modifier.width(32.dp)) { Icon(Icons.Filled.ChevronRight, ui("week_after", "The week after"), tint = c.goldLeaf) }
        }
    }
}

/** The day's notes, saved as they are written. */
@Composable
private fun NoteField(repo: UserProgressRepository, date: LocalDate) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(date) { text = repo.cellaNote(date).first() }
    Side {
        Column {
            BasicTextField(
                value = text ?: "",
                onValueChange = { v -> if (text != null) { text = v; scope.launch { repo.setCellaNote(v, date) } } },
                textStyle = type.body.copy(color = c.primaryText, fontSize = scaledSp(17f)),
                cursorBrush = SolidColor(c.sanctuaryRed),
                modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(vertical = 8.dp),
                decorationBox = { field ->
                    Box { if (text.isNullOrEmpty()) Text(ui("note_hint", "Write here"), style = type.body.copy(fontStyle = FontStyle.Italic, fontSize = scaledSp(17f)), color = c.tertiaryText); field() }
                },
            )
            Hairline()
        }
    }
}
