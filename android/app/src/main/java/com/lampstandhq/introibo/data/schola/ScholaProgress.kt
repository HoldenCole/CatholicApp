package com.lampstandhq.introibo.data.schola

import com.lampstandhq.introibo.data.model.ScholaCourse
import com.lampstandhq.introibo.data.model.ScholaLesson
import com.lampstandhq.introibo.data.model.ScholaPage
import com.lampstandhq.introibo.data.model.ScholaWord
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * What the reader has done in the Schola tab, kept as one JSON record (key
 * "schola.progress", same shape on iOS). Pure values: every change returns
 * a new record. Nothing here is shown outside the Schola tab, and there are
 * no streaks. iOS mirror: Introibo/Data/ScholaProgress.swift.
 */
@Serializable
data class ScholaProgress(
    val lessons: Map<String, LessonState> = emptyMap(),
    val words: Map<String, WordState> = emptyMap(),
    /** The lesson last opened, for the Continue card. */
    val current: String? = null,
) {
    @Serializable
    data class LessonState(val page: Int = 0, val passed: Boolean = false, val best: Int = 0)

    /** A word in review: its box (0–5) and the day it is next due (yyyy-mm-dd). */
    @Serializable
    data class WordState(val box: Int = 0, val due: String)

    fun state(lesson: String): LessonState = lessons[lesson] ?: LessonState()
    fun passed(lesson: String): Boolean = lessons[lesson]?.passed == true

    /** The reader opened [lesson] and reached [page]. */
    fun reached(lesson: String, page: Int): ScholaProgress {
        val s = state(lesson)
        return copy(lessons = lessons + (lesson to s.copy(page = maxOf(s.page, page))), current = lesson)
    }

    /** The check of [lesson] was finished with [score] right; passing puts its words into review, due tomorrow. */
    fun finishedCheck(lesson: ScholaLesson, score: Int, today: LocalDate): ScholaProgress {
        val s = state(lesson.id)
        val passed = s.passed || score >= lesson.passMark
        var w = words
        if (score >= lesson.passMark) {
            val due = today.plusDays(1).toString()
            for (id in lesson.words) if (id !in w) w = w + (id to WordState(0, due))
        }
        return copy(
            lessons = lessons + (lesson.id to s.copy(passed = passed, best = maxOf(s.best, score), page = lesson.pages.size)),
            words = w,
        )
    }

    /** The lesson the Continue card offers: the one in progress, else the first not passed. */
    fun continueWith(course: ScholaCourse): ScholaLesson? {
        current?.let { id -> course.lesson(id)?.takeIf { !passed(it.id) }?.let { return it } }
        return course.lessons.firstOrNull { !passed(it.id) }
    }

    fun dueWords(course: ScholaCourse, today: LocalDate): List<ScholaWord> =
        words.filter { (_, s) -> s.due <= today.toString() }.keys
            .mapNotNull { course.word(it) }

    /** The words met so far: those of every passed lesson, in course order. */
    fun knownWords(course: ScholaCourse): List<ScholaWord> =
        course.lessons.filter { passed(it.id) }.flatMap { it.words }.mapNotNull { course.word(it) }

    /** A review answer: right moves the word up a box, wrong sends it back to box 0, due tomorrow. */
    fun reviewed(word: String, right: Boolean, today: LocalDate): ScholaProgress {
        val s = words[word] ?: return this
        val box = if (right) minOf(s.box + 1, INTERVALS.size - 1) else 0
        val days = if (right) INTERVALS[box] else 1
        return copy(words = words + (word to WordState(box, today.plusDays(days.toLong()).toString())))
    }

    companion object {
        /** Days until a word is due again, by box. */
        val INTERVALS = listOf(1, 2, 4, 8, 16, 32)
    }
}

/** Marking one exercise. Pure, shared by the lesson pages, the check and review. */
object ScholaGrading {
    /** choose / fill: the option index picked. */
    fun option(page: ScholaPage, picked: Int): Boolean = page.answer == picked

    /** build: the tiles in the order placed (decoys never count as right). */
    fun build(page: ScholaPage, placed: List<String>): Boolean = placed == page.tiles

    /** match: each Latin item paired with its own meaning. */
    fun match(page: ScholaPage, chosen: Map<String, String>): Boolean =
        page.pairs.orEmpty().all { chosen[it[0]] == it[1] }
}

/**
 * A review question for one word. Forward: its Latin is shown and its meaning
 * picked from up to four; [reverse]: the meaning is shown and the Latin picked.
 */
data class ReviewQuestion(val word: ScholaWord, val options: List<String>, val answer: Int, val reverse: Boolean)

object ScholaReview {
    /** The meanings in a gloss ("to grant, to bestow" → to grant, to bestow): a distractor may share none. */
    fun senses(w: ScholaWord): Set<String> =
        w.eng.lowercase().split(',', ';', '/').map { it.trim().removePrefix("(").removeSuffix(")") }.filter { it.isNotEmpty() }.toSet()

    /** Up to [limit] of the [due] words, shuffled; distractors come from the words the reader [known]s. */
    fun questions(due: List<ScholaWord>, known: List<ScholaWord>, limit: Int = 20, seed: Long = System.nanoTime()): List<ReviewQuestion> {
        val rnd = java.util.Random(seed)
        return due.shuffled(rnd).take(limit).mapIndexed { i, w ->
            val reverse = i % 3 == 2
            val face: (ScholaWord) -> String = if (reverse) { x -> x.lat } else { x -> x.eng }
            val others = known.asSequence().filter { it.id != w.id && face(it) != face(w) && senses(it).none { s -> s in senses(w) } }
                .map(face).distinct().toList().shuffled(rnd).take(3)
            val options = (others + face(w)).shuffled(rnd)
            ReviewQuestion(w, options, options.indexOf(face(w)), reverse)
        }
    }
}
