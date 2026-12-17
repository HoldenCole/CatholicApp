package com.lampstandhq.introibo.data.liturgical

import com.lampstandhq.introibo.storage.settings.MissalRite
import com.lampstandhq.introibo.storage.settings.PenanceDiscipline
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Ember-day regression tests (iOS parity).
 *
 * The original Kotlin port compared ISO Monday-start weeks where iOS uses
 * Sunday-start weeks (Calendar.liturgical), which put the Advent Ember fast a
 * week early, broke September when the 14th fell on a Sunday, and the badge
 * path was missing the Pentecost and September seasons entirely.
 */
class EmberDaysTest {

    private fun ember(date: LocalDate): Boolean =
        LiturgicalContext.forDate(date, PenanceDiscipline.DISCIPLINE_1917)
            .penance.title.startsWith("Ember")

    // ---- Penance path (1917 discipline) ----

    @Test
    fun adventEmberDaysFallInTheThirdWeekOfAdvent2026() {
        // Advent I 2026 = Nov 29; Gaudete = Dec 13; Ember Wed/Fri/Sat = Dec 16/18/19.
        assertTrue(ember(LocalDate.of(2026, 12, 16)))
        assertTrue(ember(LocalDate.of(2026, 12, 18)))
        assertTrue(ember(LocalDate.of(2026, 12, 19)))
        // The week the broken ISO comparison used to flag (one week early):
        assertFalse(ember(LocalDate.of(2026, 12, 9)))
        assertFalse(ember(LocalDate.of(2026, 12, 11)))
        assertFalse(ember(LocalDate.of(2026, 12, 12)))
    }

    @Test
    fun pentecostEmberDaysFallInThePentecostOctave2026() {
        // Pentecost 2026 = May 24; Ember Wed/Fri/Sat = May 27/29/30.
        assertTrue(ember(LocalDate.of(2026, 5, 27)))
        assertTrue(ember(LocalDate.of(2026, 5, 29)))
        assertTrue(ember(LocalDate.of(2026, 5, 30)))
    }

    @Test
    fun septemberEmberDaysWhenSept14IsASunday() {
        // Sept 14 2025 is a Sunday. The ordo's "Quattuor Temporum Septembris"
        // days that year are Sep 24/26/27 — the week AFTER the week containing
        // Sept 14 (the badge path's reckoning; the penance path used to sit a
        // week early, contradicting the calendar's own Ember days).
        assertTrue(ember(LocalDate.of(2025, 9, 24)))
        assertTrue(ember(LocalDate.of(2025, 9, 26)))
        assertTrue(ember(LocalDate.of(2025, 9, 27)))
        assertFalse(ember(LocalDate.of(2025, 9, 17)))
        assertFalse(ember(LocalDate.of(2025, 9, 10)))
    }

    @Test
    fun septemberEmberDaysOrdinaryYear2026() {
        // Sept 14 2026 is a Monday (week Sep 13–19); the ordo's Ember days are
        // Sep 23/25/26 in the following week.
        assertTrue(ember(LocalDate.of(2026, 9, 23)))
        assertTrue(ember(LocalDate.of(2026, 9, 25)))
        assertTrue(ember(LocalDate.of(2026, 9, 26)))
        assertFalse(ember(LocalDate.of(2026, 9, 16)))
    }

    // ---- September reckoning per rite ----

    private fun ember(date: LocalDate, rite: MissalRite): Boolean =
        LiturgicalContext.forDate(date, PenanceDiscipline.DISCIPLINE_1917, rite).penance.title.startsWith("Ember")

    @Test
    fun septemberEmberDaysFollowTheRiteReckoning() {
        // 1960 code: the Sundays of September are counted from the first that
        // falls in the month (Sept 6 2026), so the third is Sept 20 and the
        // Ember days Sept 23/25/26. The older books count from the Sunday
        // nearest Sept 1 (Aug 30 2026): third Sunday Sept 13, Ember days
        // Sept 16/18/19, the week after the Exaltation of the Cross — as the
        // Divinum Officium ordo has them for each rite.
        for (rite in listOf(MissalRite.RITE_1955, MissalRite.PRE_1955)) {
            assertTrue(ember(LocalDate.of(2026, 9, 16), rite))
            assertTrue(ember(LocalDate.of(2026, 9, 18), rite))
            assertTrue(ember(LocalDate.of(2026, 9, 19), rite))
            assertFalse(ember(LocalDate.of(2026, 9, 23), rite))
            assertTrue(ember(LocalDate.of(2025, 9, 17), rite))
            assertFalse(ember(LocalDate.of(2025, 9, 24), rite))
            assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 9, 16), rite = rite).isEmberDay)
            assertFalse(LiturgicalContext.forDate(LocalDate.of(2026, 9, 23), rite = rite).isEmberDay)
        }
        assertTrue(ember(LocalDate.of(2025, 9, 24), MissalRite.RITE_1962))
        assertFalse(ember(LocalDate.of(2025, 9, 17), MissalRite.RITE_1962))
        // When Sept 1 is a Sunday (2024) or the first Sunday is Sept 3 (2028) both reckonings agree.
        assertTrue(ember(LocalDate.of(2024, 9, 18), MissalRite.RITE_1962))
        assertTrue(ember(LocalDate.of(2024, 9, 18), MissalRite.PRE_1955))
        assertTrue(ember(LocalDate.of(2028, 9, 20), MissalRite.RITE_1962))
        assertTrue(ember(LocalDate.of(2028, 9, 20), MissalRite.RITE_1955))
    }

    // ---- Badge path (LiturgicalContext.isEmberDay extension) ----

    @Test
    fun badgeCoversAllFourEmberSeasons() {
        // Advent (season-gated)
        assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 12, 16)).isEmberDay)
        // Lent: the week after Lent I (Ash Wed 2026 = Feb 18; Embers Feb 25, 27, 28),
        // not Ash Wednesday's own week
        assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 2, 25)).isEmberDay)
        assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 2, 27)).isEmberDay)
        assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 2, 28)).isEmberDay)
        assertFalse(LiturgicalContext.forDate(LocalDate.of(2026, 2, 18)).isEmberDay)
        assertFalse(LiturgicalContext.forDate(LocalDate.of(2026, 2, 20)).isEmberDay)
        // Pentecost: same Sunday-start week as Pentecost Sunday (May 24 2026)
        assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 5, 27)).isEmberDay)
        // September: week AFTER the one containing Sept 14 (iOS badge is +1)
        assertTrue(LiturgicalContext.forDate(LocalDate.of(2026, 9, 23)).isEmberDay)
        // Non-ember weekday
        assertFalse(LiturgicalContext.forDate(LocalDate.of(2026, 7, 1)).isEmberDay)
    }
}
