package com.lampstandhq.introibo.ui.cella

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lampstandhq.introibo.data.cella.CellaDay
import com.lampstandhq.introibo.data.cella.CellaItem
import com.lampstandhq.introibo.data.cella.CellaPlan
import com.lampstandhq.introibo.data.cella.Library
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.liturgical.LiturgicalContext
import com.lampstandhq.introibo.data.liturgical.LiturgicalNames
import com.lampstandhq.introibo.data.liturgical.LongDateFormatter
import com.lampstandhq.introibo.data.liturgical.VernacularDates
import com.lampstandhq.introibo.storage.progress.UserProgressRepository
import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.SettingsRepository
import com.lampstandhq.introibo.ui.components.SmallLabel
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.IntroiboType
import com.lampstandhq.introibo.ui.theme.scaledSp
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

    LazyColumn(Modifier.fillMaxSize().background(IntroiboTheme.colors.pageBackground), horizontalAlignment = Alignment.CenterHorizontally) {
        item { DayBand(date, today, CellaDay.dayName(date, rite, latin), latin, onCustomize) { day = it.toEpochDay() } }
        if (kept == null) return@LazyColumn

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
                Side { Choices(listOf("morning", "midday", "evening").map { it to timeName(it) }, time, Modifier.padding(top = 14.dp, bottom = 2.dp)) { time = it } }
                Side { Hairline() }
            }
            val now = items.filter { it.at == time }
            for (i in now) item(key = i.id) { Row(i) }
            if (now.isEmpty()) item { Quiet(ui("empty", "Nothing is set for this time of day."), Modifier.padding(vertical = 28.dp), TextAlign.Center) }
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
        item { ListRow(ui("year", "The Liturgical Year"), "Dom Prosper Guéranger", trailing = { Chevron() }) { onOpen("year:") } }
        item { Spacer(Modifier.height(36.dp)) }
    }
}

private fun timeNow(): String = LocalTime.now().hour.let { if (it < 12) "morning" else if (it < 17) "midday" else "evening" }

/** "Continue at Matthew 5", or what the Bible is. */
internal fun bibleSub(last: String?): String {
    val at = last?.split(":")?.takeIf { it.size == 2 && Library.info(it[0]) != null }
        ?: return Library.bibleSource
    return ui("continue_at", "Continue at {0}").replace("{0}", Library.title(com.lampstandhq.introibo.data.cella.BibleRef(at[0], at[1].toIntOrNull() ?: 1)))
}

/** The button under the list; it opens what is not yet done, except what has a screen of its own. */
private fun androidx.compose.foundation.lazy.LazyListScope.begin(items: List<CellaItem>, label: String, onRead: (List<String>) -> Unit) {
    if (items.isNotEmpty()) item {
        Side(Modifier.padding(top = 22.dp)) { RedButton(label) { onRead(items.map { it.id }) } }
    }
}

/** The day, in the dark band of Hodie: its name, and the week to choose another from. */
@Composable
private fun DayBand(date: LocalDate, today: LocalDate, name: String, latin: Boolean, onCustomize: () -> Unit, onPick: (LocalDate) -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val dow = LiturgicalNames.dow(date)
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.walnut, c.walnutHi))).padding(bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = SIDE, end = SIDE - 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallLabel("Cella", c.goldLeaf, Modifier.weight(1f))
            TextLink(ui("customize", "Customize"), color = c.goldLeaf, onClick = onCustomize)
        }
        Text(
            if (latin) LiturgicalContext.feriaLatinNames[dow] else LiturgicalNames.weekday(dow).replaceFirstChar { it.uppercase() },
            style = type.pageTitle, color = c.ivory, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
        )
        Text(LongDateFormatter.format(date), style = type.bodySm.copy(fontStyle = FontStyle.Italic), color = c.muted, textAlign = TextAlign.Center)
        Text(name, style = type.captionSm, color = c.goldLeaf, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = SIDE).padding(top = 6.dp))
        WeekStrip(date, today, onPick)
        if (date != today) TextLink(ui("today", "Back to today"), color = c.goldLeaf) { onPick(today) }
    }
}

@Composable
private fun WeekStrip(date: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    val c = IntroiboTheme.colors
    val type = IntroiboType.current
    val sunday = date.minusDays(LiturgicalNames.dow(date).toLong())
    @Composable
    fun Turn(mark: String, label: String, weeks: Long) {
        Box(
            Modifier.width(32.dp).heightIn(min = 52.dp).clickable(role = Role.Button) { onPick(date.plusWeeks(weeks)) }.semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { Text(mark, style = type.titleL, color = c.goldLeaf, modifier = Modifier.clearAndSetSemantics { }) }
    }
    val round = with(LocalDensity.current) { scaledSp(30f).toDp() }.coerceIn(30.dp, 42.dp)
    Box(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Turn("‹", ui("week_before", "The week before"), -1)
            for (i in 0L..6L) {
                val d = sunday.plusDays(i)
                val on = d == date
                Column(
                    Modifier.weight(1f).clickable(role = Role.Button) { onPick(d) }.heightIn(min = 52.dp)
                        .clearAndSetSemantics { contentDescription = VernacularDates.weekdayDayMonth(d); selected = on; onClick { onPick(d); true } },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(LiturgicalNames.weekdayAbbrev(i.toInt()).take(1).uppercase(), style = type.captionSm.copy(fontStyle = FontStyle.Normal), color = c.muted)
                    Box(Modifier.padding(top = 2.dp).size(round).clip(CircleShape).background(if (on) c.sanctuaryRed else Color.Transparent), contentAlignment = Alignment.Center) {
                        Text("${d.dayOfMonth}", style = type.titleM.copy(fontSize = scaledSp(16f)), color = if (!on && d == today) c.goldLeaf else c.ivory)
                    }
                }
            }
            Turn("›", ui("week_after", "The week after"), 1)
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
