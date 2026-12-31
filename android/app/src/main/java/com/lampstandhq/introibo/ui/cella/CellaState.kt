package com.lampstandhq.introibo.ui.cella

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.lampstandhq.introibo.data.cella.CellaItem
import com.lampstandhq.introibo.data.cella.CellaPlan
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.storage.progress.PrayerRule
import com.lampstandhq.introibo.storage.progress.UserProgressRepository
import com.lampstandhq.introibo.storage.settings.LanguageMode
import com.lampstandhq.introibo.ui.components.currentLanguageMode
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** The reader's plan and prayer rule together: a devotion may be kept in either. */
internal data class Kept(val plan: CellaPlan, val rule: PrayerRule) {
    /** When [id] is prayed, or null when it has not been added. */
    fun timeOf(id: String): String? {
        val slug = id.removePrefix("prayer:")
        return when {
            id.startsWith("prayer:") && slug in rule.morning -> "morning"
            id.startsWith("prayer:") && slug in rule.midday -> "midday"
            id.startsWith("prayer:") && slug in rule.evening -> "evening"
            else -> plan.items.firstOrNull { it.id == id }?.at
        }
    }

    val isEmpty: Boolean get() = rule.isEmpty && plan.items.isEmpty() && plan.spirituality == null
}

/** Null until both have been read from the store. */
@Composable
internal fun rememberKept(repo: UserProgressRepository): Kept? {
    val plan by remember { repo.cellaPlan }.collectAsState(initial = null)
    val rule by remember { repo.prayerRule }.collectAsState(initial = null)
    return plan?.let { p -> rule?.let { Kept(p, it) } }
}

@Composable
internal fun rememberProgress(): UserProgressRepository {
    val context = LocalContext.current
    return remember { UserProgressRepository(context) }
}

@Composable
internal fun latinOnly(): Boolean = currentLanguageMode() == LanguageMode.LATIN_ONLY

/** Adds [id] at [at], or moves it there. A prayer with a time of day belongs to the prayer rule. */
internal suspend fun UserProgressRepository.keep(id: String, at: String) {
    val slug = id.removePrefix("prayer:")
    if (id.startsWith("prayer:")) removeFromRule(slug)
    if (id.startsWith("prayer:") && at != "allday") {
        updateCella { it.removed(id) }
        addToRule(slug, at)
    } else updateCella { it.added(id, at) }
}

internal suspend fun UserProgressRepository.drop(id: String) {
    if (id.startsWith("prayer:")) removeFromRule(id.removePrefix("prayer:"))
    updateCella { it.removed(id) }
}

/** Ticks [item] on [date], or takes the tick away, wherever its tick is kept. */
internal suspend fun UserProgressRepository.tick(item: CellaItem, date: LocalDate, done: Boolean) {
    val prayer = item.prayer
    val novena = item.novena
    when {
        prayer != null -> if ((prayer in completedPrayers(date).first()) != done) togglePrayer(prayer, date)
        novena != null -> updateCella { it.prayedNovena(novena, date, done) }
        else -> setCellaDone(item.id, date, done)
    }
}

internal val CellaItem.novena: String?
    get() = id.takeIf { it.startsWith("devotion:") }?.removePrefix("devotion:")?.takeIf { ContentStore.devotion(it)?.isNovena == true }

internal fun timeName(at: String): String = when (at) {
    "morning" -> ui("morning", "Morning")
    "midday" -> ui("midday", "Midday")
    "evening" -> ui("evening", "Evening")
    else -> ui("allday", "All day")
}
