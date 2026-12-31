package com.lampstandhq.introibo.data.cella

import com.lampstandhq.introibo.data.liturgical.Computus
import com.lampstandhq.introibo.data.model.YearChapter
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Which chapters of Dom Guéranger's Liturgical Year belong to a date: the
 * day's own, else its Sunday's, and the saint of the date after it.
 * iOS mirror: Introibo/Data/Cella/GuerangerYear.swift.
 */
object GuerangerYear {
    private val DAYS = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")

    /** The keys of the season for [date], the best first; the first with a chapter is used. */
    fun seasonKeys(date: LocalDate): List<String> {
        val dow = date.dayOfWeek.value % 7
        val sunday = date.minusDays(dow.toLong())
        val own = dayKey(date)
        val out = mutableListOf<String>()
        if (own != null) out += own
        if (dow != 0) {
            week(date)?.let { out += it }
            // The Sunday stands in for a weekday without a chapter, but not
            // across the start of a season (Ash Wednesday, Christmas).
            if (own?.startsWith("feast:") != true) dayKey(sunday)?.let { out += it }
        } else if (own != null && own.startsWith("sun:advent")) week(date)?.let { out += it }
        return out
    }

    private fun week(date: LocalDate): String? {
        val a = ChronoUnit.DAYS.between(Computus.firstSundayOfAdvent(date.year), date).toInt()
        return if (a >= 0 && date < LocalDate.of(date.year, 12, 24)) "week:advent:${a / 7 + 1}" else null
    }

    /** The key of the day itself in the season, or null (the days of Christmas go by their date). */
    fun dayKey(date: LocalDate): String? {
        val y = date.year
        val dow = date.dayOfWeek.value % 7
        val advent = Computus.firstSundayOfAdvent(y)
        if (date.monthValue == 12 && date.dayOfMonth >= 24) return when (date.dayOfMonth) {
            24 -> "feast:christmas-eve"
            25 -> "feast:christmas"
            else -> null
        }
        if (date >= advent) {
            val n = ChronoUnit.DAYS.between(advent, date).toInt() / 7 + 1
            return if (dow == 0) "sun:advent:$n" else "wd:advent:$n:${DAYS[dow]}"
        }
        if (date.monthValue == 1 && date.dayOfMonth <= 6) return if (date.dayOfMonth == 6) "feast:epiphany" else null

        val easter = Computus.easterSunday(y)
        val d = ChronoUnit.DAYS.between(easter, date).toInt()
        if (d < -63) {
            // The first Sunday after the Epiphany falls on 7–13 January.
            val first = LocalDate.of(y, 1, 7).let { it.plusDays(((7 - it.dayOfWeek.value % 7) % 7).toLong()) }
            if (date < first) return null
            val n = ChronoUnit.DAYS.between(first, date).toInt() / 7 + 1
            return if (dow == 0) "sun:epiphany:$n" else null
        }
        FEASTS[d]?.let { return "feast:$it" }
        return when {
            d < -46 -> null
            d < -42 -> "wd:ash:${DAYS[dow]}"
            d < -7 -> { val n = (d + 42) / 7 + 1; if (dow == 0) "sun:lent:$n" else "wd:lent:$n:${DAYS[dow]}" }
            d < 0 -> "wd:holy:0:${DAYS[dow]}"
            d < 7 -> "wd:easter:0:${DAYS[dow]}"
            d < 49 -> if (dow == 0) "sun:easter:${d / 7}" else null
            d < 56 -> "wd:pentecost:0:${DAYS[dow]}"
            dow != 0 -> null
            else -> {
                val n = (d - 49) / 7
                // After the 23rd Sunday those left over from the Epiphany are
                // resumed, and the 24th is kept for the last of the year.
                val toAdvent = ChronoUnit.DAYS.between(date, advent).toInt() / 7
                when {
                    toAdvent == 1 -> "sun:pentecost:24"
                    n >= 24 -> "sun:epiphany:${7 - (toAdvent - 1)}"
                    else -> "sun:pentecost:$n"
                }
            }
        }
    }

    private val FEASTS = mapOf(
        -63 to "septuagesima", -56 to "sexagesima", -49 to "quinquagesima", -46 to "ash-wednesday",
        -7 to "palm-sunday", -3 to "holy-thursday", -2 to "good-friday", -1 to "holy-saturday",
        0 to "easter", 7 to "low-sunday", 39 to "ascension", 49 to "pentecost", 56 to "trinity",
        60 to "corpus-christi", 68 to "sacred-heart",
    )

    /** The chapters for [date], in reading order. */
    fun chapters(date: LocalDate, index: List<YearChapter>): List<YearChapter> {
        val season = seasonKeys(date).firstNotNullOfOrNull { k -> index.filter { it.key == k }.takeIf { it.isNotEmpty() } }
            ?: emptyList()
        // No saint is kept from Palm Sunday to Low Sunday.
        val e = ChronoUnit.DAYS.between(Computus.easterSunday(date.year), date).toInt()
        val md = "%02d-%02d".format(date.monthValue, date.dayOfMonth)
        // St. Andrew is in two volumes, and is read from the one in use.
        val saint = if (e in -7..7) emptyList() else index.filter { it.key == md }.let { found ->
            if (found.size < 2) found
            else if (md == "11-30") listOf(if (date >= Computus.firstSundayOfAdvent(date.year)) found.first() else found.last())
            else found
        }
        return (season + saint).distinctBy { it.id }
    }
}
