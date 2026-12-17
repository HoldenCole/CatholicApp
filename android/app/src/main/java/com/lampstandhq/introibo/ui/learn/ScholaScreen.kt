package com.lampstandhq.introibo.ui.learn

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.data.schola.ScholaProgress
import com.lampstandhq.introibo.storage.progress.UserProgressRepository
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The Schola Latina tab (1.4): the hub, a lesson, the word review and the
 * vocabulary list. Everything it records stays inside this tab.
 * iOS mirror: Introibo/Screens/Learn/ScholaView.swift.
 */
@Composable
fun LearnScreen() {
    val context = LocalContext.current
    val repo = remember { UserProgressRepository(context) }
    val progress by repo.schola.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val course = ContentStore.schola

    // "hub", "lesson:<id>", "review", "vocab"
    var route by rememberSaveable { mutableStateOf("hub") }
    BackHandler(enabled = route != "hub") { route = "hub" }

    fun update(change: (ScholaProgress) -> ScholaProgress) {
        scope.launch { repo.updateSchola(change) }
    }

    val p = progress ?: return Box(Modifier.fillMaxSize().background(IntroiboTheme.colors.pageBackground))

    AnimatedContent(
        targetState = route,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "schola",
        modifier = Modifier.fillMaxSize().background(IntroiboTheme.colors.pageBackground),
    ) { r ->
        when {
            r.startsWith("lesson:") -> {
                val lesson = course.lesson(r.removePrefix("lesson:"))
                if (lesson == null) { route = "hub"; return@AnimatedContent }
                LessonScreen(
                    course = course,
                    lesson = lesson,
                    progress = p,
                    onReached = { page -> update { it.reached(lesson.id, page) } },
                    onCheckDone = { score -> update { it.finishedCheck(lesson, score, LocalDate.now()) } },
                    onOpen = { id -> update { it.reached(id, 0) }; route = "lesson:$id" },
                    onClose = { route = "hub" },
                )
            }
            r == "review" -> ReviewScreen(
                course = course,
                progress = p,
                onAnswer = { word, right -> update { it.reviewed(word, right, LocalDate.now()) } },
                onClose = { route = "hub" },
            )
            r == "vocab" -> VocabularyScreen(course = course, progress = p, onClose = { route = "hub" })
            else -> ScholaHub(
                course = course,
                progress = p,
                onOpen = { id -> update { it.reached(id, 0) }; route = "lesson:$id" },
                onReview = { route = "review" },
                onVocabulary = { route = "vocab" },
            )
        }
    }
}
