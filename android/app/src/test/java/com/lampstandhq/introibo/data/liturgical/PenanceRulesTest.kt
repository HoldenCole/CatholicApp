package com.lampstandhq.introibo.data.liturgical

import com.lampstandhq.introibo.storage.settings.PenanceDiscipline
import com.lampstandhq.introibo.storage.settings.PenanceDiscipline.DISCIPLINE_1917
import com.lampstandhq.introibo.storage.settings.PenanceDiscipline.DISCIPLINE_1962
import com.lampstandhq.introibo.storage.settings.PenanceDiscipline.STRICT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Holy days on Fridays, Ash Wednesday, Advent Saturdays, the Lenten Embers. */
class PenanceRulesTest {
    private fun p(y: Int, m: Int, d: Int, disc: PenanceDiscipline) =
        LiturgicalContext.forDate(LocalDate.of(y, m, d), disc).penance

    @Test fun christmasAndTheCircumcisionOnFridaysLiftAbstinence() {
        for (disc in PenanceDiscipline.entries) {
            assertTrue("$disc Christmas 2026", p(2026, 12, 25, disc).liftsAbstinence)
            assertTrue("$disc 1 Jan 2027", p(2027, 1, 1, disc).liftsAbstinence)
            assertEquals("Festum de Præcépto", p(2026, 12, 25, disc).latin)
        }
        // An ordinary Friday still binds.
        assertEquals("Feria Sexta", p(2027, 1, 8, DISCIPLINE_1962).latin)
    }

    @Test fun only1917HolyDaysOfPreceptLiftAbstinence() {
        // Sacred Heart 2027 (Fri Jun 4) is not a holy day of precept: abstinence binds.
        for (disc in PenanceDiscipline.entries) assertEquals("Feria Sexta", p(2027, 6, 4, disc).latin)
        // St Joseph, Fri 19 Mar 2027, in Lent: the Lenten Friday stands (c.1252 §4).
        for (disc in PenanceDiscipline.entries)
            assertEquals("Feria Sexta in Quadragésima", p(2027, 3, 19, disc).latin)
    }

    @Test fun the1962LawKeepsEmberVigilAndLentenSaturdayFasts() {
        // The law in force in 1962 is the 1917 Code: Ember days, the four
        // vigils and the Saturdays of Lent are fast-and-abstinence days.
        assertEquals("Quattuor Témporum", p(2026, 12, 16, DISCIPLINE_1962).latin)
        assertEquals("Vigília: Ieiúnium", p(2026, 12, 24, DISCIPLINE_1962).latin)
        assertEquals("Vigília: Ieiúnium", p(2027, 8, 14, DISCIPLINE_1962).latin)
        assertEquals("Sábbato in Quadragésima", p(2027, 2, 27, DISCIPLINE_1962).latin)
        // Holy Saturday: until midnight in 1962, until noon under the 1917 Code.
        val hs62 = p(2027, 3, 27, DISCIPLINE_1962)
        assertEquals("Sábbato Sancto", hs62.latin)
        assertTrue(hs62.desc.contains("midnight"))
        assertTrue(p(2027, 3, 27, DISCIPLINE_1917).desc.contains("noon"))
    }

    @Test fun ashWednesdayIsFastAndAbstinenceEverywhere() {
        for (disc in PenanceDiscipline.entries) {
            val ash = p(2027, 2, 10, disc)
            assertEquals("Feria Quarta Cínerum", ash.latin)
            assertTrue(ash.strict)
        }
        // Not an Ember day (the Lenten Embers are the week after Lent I).
        assertFalse(LiturgicalContext.forDate(LocalDate.of(2027, 2, 10)).isEmberDay)
        assertEquals("Quattuor Témporum", p(2027, 2, 17, DISCIPLINE_1917).latin)
        assertFalse(p(2027, 2, 15, DISCIPLINE_1917).desc.contains("Wednesday"))
    }

    @Test fun adventSaturdaysAreNotAbstinenceDaysUnder1917() {
        val sat = p(2026, 12, 12, DISCIPLINE_1917)
        assertFalse(sat.title.contains("Abstinence"))
        assertEquals("Feria Sexta", p(2026, 12, 11, DISCIPLINE_1917).latin)
        // The strict setting keeps its Advent Wednesday/Friday fast.
        assertTrue(p(2026, 12, 9, STRICT).strict)
    }
}
