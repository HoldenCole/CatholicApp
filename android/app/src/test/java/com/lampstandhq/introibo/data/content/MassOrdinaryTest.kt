package com.lampstandhq.introibo.data.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The Prayers at the Foot of the Altar, whole: Psalm 42 left out only in
 * Passiontide and at Requiems, and the versicles and the ascending prayers
 * (Aufer a nobis, Orámus te) after the absolution, which the Mass once
 * skipped (straight from the Indulgéntiam to the Introit).
 */
class MassOrdinaryTest {

    private val assets: File by lazy {
        listOf("src/main/assets", "app/src/main/assets", "android/app/src/main/assets")
            .map { File(it) }
            .firstOrNull { it.isDirectory } ?: error("no assets")
    }

    private fun section(slug: String) =
        ContentStore.missal.firstOrNull { it.slug == slug } ?: error("no section $slug")

    @Test
    fun passiontideKeepsAllButPsalm42() {
        ContentStore.initFromDirectory(assets)
        val short = section("preces").withoutPsalm42().body.map { it.lat }
        assertEquals(5, short.size)
        assertTrue(short[0].startsWith("In nómine Patris"))
        assertTrue(short[1].startsWith("℣. Introíbo ad altáre Dei"))
        assertTrue(short[2].startsWith("℟. Ad Deum qui lætíficat"))
        assertTrue(short[3].startsWith("℣. Adjutórium nostrum"))
        assertTrue(short[4].startsWith("℟. Qui fecit cælum"))
        assertTrue(short.none { "Júdica me" in it || "Sicut erat" in it })
        // the full form keeps the psalm
        assertTrue(section("preces").body.any { "Júdica me, Deus" in it.lat })
        // other sections pass through unchanged
        assertEquals(section("confiteor"), section("confiteor").withoutPsalm42())
    }

    @Test
    fun theVersiclesAndAscendingPrayersFollowTheConfiteor() {
        ContentStore.initFromDirectory(assets)
        val slugs = ContentStore.missal.map { it.slug }
        val c = slugs.indexOf("confiteor")
        assertEquals(listOf("versiculi", "aufer"), slugs.subList(c + 1, c + 3))
        val v = section("versiculi").body.map { it.lat }
        assertTrue(v.first().contains("Deus, tu convérsus vivificábis nos"))
        assertTrue(v.any { it.contains("Osténde nobis, Dómine") })
        assertTrue(v.any { it.contains("Dóminus vobíscum") })
        val a = section("aufer").body.map { it.lat }
        assertTrue(a[0].startsWith("Aufer a nobis"))
        assertTrue(a[1].startsWith("Orámus te"))
    }
}
