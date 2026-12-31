package com.lampstandhq.introibo.ui.cella

import android.net.Uri
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.lampstandhq.introibo.data.cella.Library
import com.lampstandhq.introibo.ui.navigation.Screen
import java.time.LocalDate

/**
 * The screens of the Cella tab and its library, and the one way to open them:
 * a link such as "bible:MAT:5", "imitation:1-3", "prayer:salve" or
 * "open:rosary", as the content files write them.
 * iOS mirror: CellaRoute in Introibo/Screens/Cella/CellaNav.swift.
 */
internal object CellaRoutes {
    const val CUSTOMIZE = "cella/customize"
    const val DEVOTIONS = "cella/devotions"
    const val SPIRITUALITY = "cella/spirituality"
    const val BIBLE = "bible"
    const val IMITATION = "imitation"
    const val YEAR = "year"

    fun read(date: LocalDate, ids: List<String>) = "cella/read/$date?ids=${Uri.encode(ids.joinToString(","))}"

    /** The route a link opens, or null when it names nothing. */
    fun of(link: String): String? {
        val rest = link.substringAfter(":", "")
        return when (link.substringBefore(":")) {
            "prayer" -> if (rest.startsWith("office-")) Screen.HourDetail.createRoute(rest.removePrefix("office-")) else Screen.PrayerDetail.createRoute(rest)
            "reference" -> Screen.ReferenceDetail.createRoute(rest)
            "saint" -> Screen.SaintDetail.createRoute(rest)
            "devotion" -> read(LocalDate.now(), listOf(link))
            "open" -> when (rest) {
                "rosary" -> Screen.Rosary.route
                "stations" -> Screen.Stations.route
                "confession" -> Screen.Confession.route
                else -> null
            }
            "bible" -> if (rest.isEmpty()) BIBLE else rest.split(":").let { p ->
                Library.info(p[0])?.let { "bible/${p[0]}" + (p.getOrNull(1)?.let { c -> "/$c" } ?: "") + (p.getOrNull(2)?.let { v -> "?verse=$v" } ?: "") }
            }
            "imitation" -> if (rest.isEmpty()) IMITATION else "imitation/$rest"
            "year" -> if (rest.isEmpty()) YEAR else "year/$rest"
            else -> null
        }
    }
}

internal fun NavController.openLink(link: String) { CellaRoutes.of(link)?.let { navigate(it) } }

internal fun NavGraphBuilder.cellaGraph(nav: NavController) {
    val back: () -> Unit = { nav.popBackStack() }
    val open: (String) -> Unit = { nav.openLink(it) }

    composable(Screen.Cella.route) {
        CellaScreen(
            onOpen = open,
            onCustomize = { nav.navigate(CellaRoutes.CUSTOMIZE) },
            onSpirituality = { nav.navigate(CellaRoutes.SPIRITUALITY) },
            onRead = { date, ids -> nav.navigate(CellaRoutes.read(date, ids)) },
        )
    }
    composable(CellaRoutes.CUSTOMIZE) {
        CustomizeScreen(back, onDevotions = { nav.navigate(CellaRoutes.DEVOTIONS) }, onSpirituality = { nav.navigate(CellaRoutes.SPIRITUALITY) })
    }
    composable(CellaRoutes.DEVOTIONS) { DevotionsScreen(back, open) }
    composable(CellaRoutes.SPIRITUALITY) { SpiritualityListScreen(back) { nav.navigate("${CellaRoutes.SPIRITUALITY}/$it") } }
    composable("${CellaRoutes.SPIRITUALITY}/{id}") { e -> SpiritualityScreen(e.arguments?.getString("id") ?: "", back, open) }
    composable(
        "cella/read/{date}?ids={ids}",
        arguments = listOf(navArgument("ids") { type = NavType.StringType; defaultValue = "" }),
    ) { e ->
        CellaReader(
            date = LocalDate.parse(e.arguments?.getString("date") ?: "${LocalDate.now()}"),
            ids = (e.arguments?.getString("ids") ?: "").split(",").filter { it.isNotEmpty() },
            onClose = back, onOpen = open,
        )
    }

    composable(CellaRoutes.BIBLE) { BibleScreen(back, open) }
    composable("bible/{id}") { e -> BibleBookScreen(e.arguments?.getString("id") ?: "", back, open) }
    composable(
        "bible/{id}/{chapter}?verse={verse}",
        arguments = listOf(navArgument("chapter") { type = NavType.IntType }, navArgument("verse") { type = NavType.IntType; defaultValue = 0 }),
    ) { e ->
        BibleChapterScreen(e.arguments?.getString("id") ?: "", e.arguments?.getInt("chapter") ?: 1, e.arguments?.getInt("verse") ?: 0, back)
    }
    composable(CellaRoutes.IMITATION) { ImitationScreen(back, open) }
    composable("imitation/{id}") { e -> ImitationChapterScreen(e.arguments?.getString("id") ?: "1-1", back) }
    composable(CellaRoutes.YEAR) { YearScreen(back, open) }
    composable("year/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> YearChapterScreen(e.arguments?.getInt("id") ?: 0, back) }
}
