package com.lampstandhq.introibo.data.schola

import com.lampstandhq.introibo.data.model.ScholaCourse
import com.lampstandhq.introibo.data.model.ScholaLesson
import com.lampstandhq.introibo.data.model.ScholaPage
import com.lampstandhq.introibo.data.model.ScholaWord
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** The Schola progress record, marking, review drawing, and the shipped course files. */
class ScholaTest {
    private val today = LocalDate.of(2026, 12, 17)
    private val json = Json { ignoreUnknownKeys = true }

    private fun lesson(id: String, num: Int, words: List<String>, checks: Int = 6) = ScholaLesson(
        id = id, chapter = "c", num = num, title = id, latin = id, summary = "",
        words = words,
        pages = List(4) { ScholaPage(type = "teach", title = "t", body = "b") },
        check = List(checks) { ScholaPage(kind = "choose", prompt = "p", options = listOf("a", "b", "c"), answer = 0) },
    )

    private val course = ScholaCourse(
        lessons = listOf(lesson("one", 1, listOf("a", "b")), lesson("two", 2, listOf("c"))),
        words = listOf("a", "b", "c").map { ScholaWord(it, it.uppercase(), it, "eng-$it") },
    )

    @Test fun passMarkIsEightyPercentRoundedUp() {
        assertEquals(5, lesson("x", 1, emptyList(), 6).passMark)
        assertEquals(4, lesson("x", 1, emptyList(), 5).passMark)
        assertEquals(6, lesson("x", 1, emptyList(), 7).passMark)
        assertEquals(7, lesson("x", 1, emptyList(), 8).passMark)
    }

    @Test fun passingTheCheckSealsAndQueuesWordsForTomorrow() {
        val one = course.lessons[0]
        val failed = ScholaProgress().reached("one", 2).finishedCheck(one, 4, today)
        assertFalse(failed.passed("one"))
        assertTrue(failed.words.isEmpty())
        assertEquals(4, failed.state("one").best)

        val p = failed.finishedCheck(one, 6, today)
        assertTrue(p.passed("one"))
        assertEquals(6, p.state("one").best)
        assertEquals(setOf("a", "b"), p.words.keys)
        assertTrue(p.dueWords(course, today).isEmpty())
        assertEquals(2, p.dueWords(course, today.plusDays(1)).size)

        // A later, lower score keeps the seal and the best.
        val again = p.finishedCheck(one, 1, today)
        assertTrue(again.passed("one"))
        assertEquals(6, again.state("one").best)
    }

    @Test fun reviewMovesWordsThroughTheBoxes() {
        var p = ScholaProgress().finishedCheck(course.lessons[0], 6, today)
        val d1 = today.plusDays(1)
        p = p.reviewed("a", right = true, today = d1)
        assertEquals(1, p.words["a"]!!.box)
        assertEquals(d1.plusDays(2).toString(), p.words["a"]!!.due)
        p = p.reviewed("a", right = true, today = d1)
        assertEquals(2, p.words["a"]!!.box)
        assertEquals(d1.plusDays(4).toString(), p.words["a"]!!.due)
        p = p.reviewed("a", right = false, today = d1)
        assertEquals(0, p.words["a"]!!.box)
        assertEquals(d1.plusDays(1).toString(), p.words["a"]!!.due)
        // The top box stays the top box.
        repeat(10) { p = p.reviewed("b", right = true, today = d1) }
        assertEquals(5, p.words["b"]!!.box)
        assertEquals(d1.plusDays(32).toString(), p.words["b"]!!.due)
        // Unknown words are ignored.
        assertEquals(p, p.reviewed("zzz", right = true, today = d1))
    }

    @Test fun continueOffersTheLessonInProgressThenTheFirstUnpassed() {
        assertEquals("one", ScholaProgress().continueWith(course)?.id)
        val p = ScholaProgress().reached("two", 1)
        assertEquals("two", p.continueWith(course)?.id)
        val done = p.finishedCheck(course.lessons[1], 6, today)
        assertEquals("one", done.continueWith(course)?.id)
        val all = done.finishedCheck(course.lessons[0], 6, today)
        assertNull(all.continueWith(course))
        assertEquals(listOf("a", "b", "c"), all.knownWords(course).map { it.id })
    }

    @Test fun progressSurvivesASaveAndLoad() {
        val p = ScholaProgress().reached("one", 3).finishedCheck(course.lessons[0], 5, today).reviewed("a", true, today)
        val back = json.decodeFromString<ScholaProgress>(json.encodeToString(ScholaProgress.serializer(), p))
        assertEquals(p, back)
        // The iOS encoder writes every field; that shape reads too.
        val ios = """{"lessons":{"one":{"page":4,"passed":true,"best":6}},"words":{"a":{"box":2,"due":"2026-12-20"}},"current":"one"}"""
        val q = json.decodeFromString<ScholaProgress>(ios)
        assertTrue(q.passed("one"))
        assertEquals(2, q.words["a"]!!.box)
    }

    @Test fun grading() {
        val choose = ScholaPage(kind = "choose", options = listOf("x", "y", "z"), answer = 1)
        assertTrue(ScholaGrading.option(choose, 1))
        assertFalse(ScholaGrading.option(choose, 0))
        val build = ScholaPage(kind = "build", tiles = listOf("Advéniat", "regnum", "tuum."), extra = listOf("venit"))
        assertTrue(ScholaGrading.build(build, listOf("Advéniat", "regnum", "tuum.")))
        assertFalse(ScholaGrading.build(build, listOf("regnum", "Advéniat", "tuum.")))
        val match = ScholaPage(kind = "match", pairs = listOf(listOf("Pater", "Father"), listOf("nomen", "name")))
        assertTrue(ScholaGrading.match(match, mapOf("Pater" to "Father", "nomen" to "name")))
        assertFalse(ScholaGrading.match(match, mapOf("Pater" to "name", "nomen" to "Father")))
    }

    @Test fun reviewQuestionsHaveOneRightAnswerAmongDistinctOptions() {
        val words = (1..12).map { ScholaWord("w$it", "lat$it", "p", "eng$it") }
        val qs = ScholaReview.questions(words.take(7), words, seed = 42)
        assertEquals(7, qs.size)
        for (q in qs) {
            assertEquals(4, q.options.size)
            assertEquals(q.options.size, q.options.toSet().size)
            assertEquals(if (q.reverse) q.word.lat else q.word.eng, q.options[q.answer])
        }
        assertTrue(qs.any { it.reverse })
        // With only one known word there are no distractors, but the question still works.
        val lone = ScholaReview.questions(words.take(1), words.take(1), seed = 1).single()
        assertEquals(listOf(lone.word.eng), lone.options)
        assertEquals(0, lone.answer)
        // The limit holds.
        assertEquals(5, ScholaReview.questions(words, words, limit = 5, seed = 3).size)
    }

    /** Every shipped course file decodes and every exercise can be answered. */
    @Test fun shippedCoursesAreAnswerable() {
        val dir = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val files = dir.listFiles { f -> f.name.matches(Regex("schola(_[a-z]{2})?\\.json")) }!!.toList()
        assertTrue("schola.json ships", files.any { it.name == "schola.json" })
        for (f in files) {
            val c = json.decodeFromString<ScholaCourse>(f.readText())
            assertEquals(16, c.lessons.size)
            val wordIds = c.words.map { it.id }.toSet()
            for (l in c.lessons) {
                assertTrue("${f.name} ${l.id}: check size", l.check.size in 5..8)
                assertTrue("${f.name} ${l.id}: words", l.words.all { it in wordIds })
                for (e in l.pages.filter { it.isExercise } + l.check) {
                    val where = "${f.name} ${l.id} ${e.kind}"
                    when (e.kind) {
                        "choose", "fill" -> assertTrue(where, e.answer != null && e.answer!! in e.options.orEmpty().indices)
                        "build" -> assertTrue(where, e.tiles.orEmpty().size >= 2 && ScholaGrading.build(e, e.tiles!!))
                        "match" -> assertTrue(where, ScholaGrading.match(e, e.pairs!!.associate { it[0] to it[1] }))
                        else -> throw AssertionError("$where: unknown kind")
                    }
                }
            }
        }
    }
}
