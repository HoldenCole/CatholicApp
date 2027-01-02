package com.lampstandhq.introibo.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.first
import com.lampstandhq.introibo.data.content.ContentStore
import com.lampstandhq.introibo.ui.confession.ConfessionScreen
import com.lampstandhq.introibo.ui.learn.LearnScreen
import com.lampstandhq.introibo.ui.missal.MissalScreen
import com.lampstandhq.introibo.ui.missal.ProperScreen
import com.lampstandhq.introibo.ui.office.HourSheet
import com.lampstandhq.introibo.ui.office.OfficeScreen
import com.lampstandhq.introibo.ui.prayers.PrayerDetailSheet
import com.lampstandhq.introibo.ui.prayers.PrayersScreen
import com.lampstandhq.introibo.ui.calendar.CalendarScreen
import com.lampstandhq.introibo.ui.reference.ReferenceDetailScreen
import com.lampstandhq.introibo.ui.cella.cellaGraph
import com.lampstandhq.introibo.ui.cella.openLink
import com.lampstandhq.introibo.ui.rosary.RosaryScreen
import com.lampstandhq.introibo.ui.saints.SaintDetailScreen
import com.lampstandhq.introibo.ui.saints.SaintsScreen
import com.lampstandhq.introibo.ui.search.SearchScreen
import com.lampstandhq.introibo.ui.stations.StationsScreen
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.scaledSp
import com.lampstandhq.introibo.storage.settings.SettingsRepository
import com.lampstandhq.introibo.ui.today.SettingsScreen
import com.lampstandhq.introibo.ui.today.TodayScreen

// ---------------------------------------------------------------------------
// Tab descriptor
// ---------------------------------------------------------------------------

private data class TabItem(
    val label: String,
    val icon: ImageVector,
    val screen: Screen,
)

private val tabs = listOf(
    TabItem("Hodie",  Icons.Filled.WbSunny,    Screen.Today),
    TabItem("Missa",  Icons.Filled.Book,        Screen.Missal),
    TabItem("Oratio", Icons.Filled.AutoStories, Screen.Prayers),
    TabItem("Schola", Icons.Filled.School,      Screen.Learn),
    TabItem("Cella",  Icons.Filled.LocalFireDepartment, Screen.Cella),
)

// ---------------------------------------------------------------------------
// Main nav host
// ---------------------------------------------------------------------------

/**
 * Root composable that hosts the 5-tab BottomNavigation and per-tab NavHosts.
 * Mirrors the iOS ContentView TabView.
 */
@Composable
fun IntroiboNavHost(
    /** Launcher-shortcut destination (a Screen route) to open, or null. */
    shortcutRoute: String? = null,
    onShortcutConsumed: () -> Unit = {},
    /** Widget/deep-link target wire string ("type:id[#pos]" or "widget:…"). */
    deepLinkTarget: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val colors = IntroiboTheme.colors
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }

    // One NavController per tab to preserve back stacks independently.
    // For the initial port we use a single NavHost and swap content;
    // each tab's screen manages its own internal navigation.
    val navController = rememberNavController()

    // Launcher shortcuts (Today's Mass / Divine Office / Rosary). Tab routes
    // also sync the bottom-bar selection; stacked routes ride on Today.
    LaunchedEffect(shortcutRoute) {
        val route = shortcutRoute ?: return@LaunchedEffect
        tabs.indexOfFirst { it.screen.route == route }.let { tabIndex ->
            if (tabIndex >= 0) selectedIndex = tabIndex
        }
        navController.navigate(route) { launchSingleTop = true }
        onShortcutConsumed()
    }

    // Widget taps and other deep links. "widget:office" / "widget:prayer" are
    // resolved against the clock AT TAP TIME (never a stale render payload);
    // anything else is a standard "type:id#pos" wire string.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(deepLinkTarget) {
        val raw = deepLinkTarget ?: return@LaunchedEffect
        // Day widget: land on the Today tab, nothing stacked.
        if (raw == "widget:day") {
            selectedIndex = 0
            navController.navigate(Screen.Today.route) { launchSingleTop = true }
            onDeepLinkConsumed()
            return@LaunchedEffect
        }
        // Reading widget: open today's Mass, resolved at tap time.
        if (raw == "widget:reading") {
            val rite = SettingsRepository(appContext).missalRite.first()
            val proper = com.lampstandhq.introibo.data.content.ContentStore
                .properForDate(java.time.LocalDate.now(), rite)
            if (proper != null) {
                navController.navigate(Screen.ProperDetail.createRoute(proper.slug))
            }
            onDeepLinkConsumed()
            return@LaunchedEffect
        }
        val target = when (raw) {
            "widget:office" -> {
                val slug = com.lampstandhq.introibo.data.liturgical.OfficeSchedule
                    .currentHourSlug(com.lampstandhq.introibo.data.content.ContentStore.hours)
                com.lampstandhq.introibo.data.search.DeepLinkTarget(
                    com.lampstandhq.introibo.data.search.ContentType.OFFICE, slug,
                )
            }
            "widget:prayer" -> {
                val slot = com.lampstandhq.introibo.data.widget.WidgetConfig.currentSlot(
                    appContext,
                    com.lampstandhq.introibo.data.liturgical.OfficeSchedule.currentMinuteOfDay(),
                )
                com.lampstandhq.introibo.data.search.DeepLinkTarget(
                    com.lampstandhq.introibo.data.search.ContentType.PRAYER,
                    com.lampstandhq.introibo.data.widget.WidgetConfig.slotPrayer(appContext, slot),
                )
            }
            else -> com.lampstandhq.introibo.data.links.LinkTarget.parse(raw)
        }
        if (target != null) {
            DeepLinkRouter.open(navController, target)
        }
        onDeepLinkConsumed()
    }

    Scaffold(
        // The status-bar band above the content takes the page colour, not
        // Material's default background.
        containerColor = colors.pageBackground,
        bottomBar = {
            NavigationBar(
                containerColor = colors.pageBackground,
                tonalElevation = 0.dp,
            ) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = {
                            if (selectedIndex != index) {
                                selectedIndex = index
                                navController.navigate(tab.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                // At the largest text the five names must still fit side by side.
                                fontSize = scaledSp(11f).value.coerceAtMost(17f).sp,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.sanctuaryRed,
                            selectedTextColor = colors.sanctuaryRed,
                            unselectedIconColor = colors.tertiaryText,
                            unselectedTextColor = colors.tertiaryText,
                            indicatorColor = colors.sanctuaryRed.copy(alpha = 0.08f),
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        androidx.compose.runtime.CompositionLocalProvider(
            LocalLinkOpener provides { target: com.lampstandhq.introibo.data.search.DeepLinkTarget -> DeepLinkRouter.open(navController, target) },
        ) {
        NavHost(
            navController = navController,
            startDestination = Screen.Today.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
        ) {
            composable(Screen.Today.route) {
                TodayScreen(
                    onNavigateSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateOffice = { navController.navigate(Screen.Office.route) },
                    onNavigateStations = { navController.navigate(Screen.Stations.route) },
                    onNavigateConfession = { navController.navigate(Screen.Confession.route) },
                    onNavigateRosary = { navController.navigate(Screen.Rosary.route) },
                    onNavigateSaints = { navController.navigate(Screen.Saints.route) },
                    onNavigateSearch = { navController.navigate(Screen.Search.route) },
                    onNavigateCalendar = { navController.navigate(Screen.Calendar.route) },
                    onOpenLink = { navController.openLink(it) },
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onDismiss = { navController.popBackStack() },
                    onOpenWidgetSettings = {
                        navController.navigate(Screen.WidgetSettings.route)
                    },
                )
            }
            composable(Screen.WidgetSettings.route) {
                com.lampstandhq.introibo.ui.widget.WidgetSettingsScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Screen.Calendar.route) {
                CalendarScreen(
                    onBack = { navController.popBackStack() },
                    onOpenProper = { slug ->
                        navController.navigate(Screen.ProperDetail.createRoute(slug))
                    },
                )
            }
            composable(Screen.Search.route) {
                SearchScreen(
                    onDismiss = { navController.popBackStack() },
                    onSelectTarget = { target ->
                        // Close search, then deep-link to the resolved destination.
                        navController.popBackStack()
                        DeepLinkRouter.open(navController, target)
                    },
                )
            }
            composable(Screen.Office.route) { OfficeScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Stations.route) { StationsScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Confession.route) { ConfessionScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Rosary.route) { RosaryScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Saints.route) { SaintsScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Missal.route) {
                MissalScreen()
            }
            composable(Screen.Prayers.route) {
                PrayersScreen()
            }
            composable(Screen.Learn.route) {
                LearnScreen()
            }
            cellaGraph(navController)

            // ---- Deep-link detail destinations ----
            // Each resolves its slug (+ optional `pos` anchor) against
            // ContentStore and renders the existing detail composable. Mirrors
            // the iOS DeepLinkRouter → .sheet(item:) flow.

            composable(
                route = Screen.ProperDetail.route,
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType },
                    navArgument("pos") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                val slug = entry.arguments?.getString("slug") ?: return@composable
                val pos = entry.arguments?.getString("pos")
                ContentStore.anyProper(slug)?.let { proper ->
                    ProperScreen(
                        proper = proper,
                        onDismiss = { navController.popBackStack() },
                        scrollToAnchor = pos,
                        onLinkTap = { DeepLinkRouter.open(navController, it) },
                    )
                }
            }

            composable(
                route = Screen.PrayerDetail.route,
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType },
                    navArgument("pos") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                val slug = entry.arguments?.getString("slug") ?: return@composable
                ContentStore.prayer(slug)?.let { prayer ->
                    PrayerDetailSheet(
                        prayer = prayer,
                        onDismiss = { navController.popBackStack() },
                        onLinkTap = { DeepLinkRouter.open(navController, it) },
                    )
                }
            }

            composable(
                route = Screen.SaintDetail.route,
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType },
                    navArgument("pos") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                val slug = entry.arguments?.getString("slug") ?: return@composable
                val pos = entry.arguments?.getString("pos")
                ContentStore.saint(slug)?.let { saint ->
                    SaintDetailScreen(
                        saint = saint,
                        onDismiss = { navController.popBackStack() },
                        scrollToAnchor = pos,
                        onLinkTap = { DeepLinkRouter.open(navController, it) },
                    )
                }
            }

            composable(
                route = Screen.ReferenceDetail.route,
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType },
                ),
            ) { entry ->
                val slug = entry.arguments?.getString("slug") ?: return@composable
                ContentStore.referenceEntry(slug)?.let { entryModel ->
                    ReferenceDetailScreen(
                        entry = entryModel,
                        onDismiss = { navController.popBackStack() },
                        onLinkTap = { DeepLinkRouter.open(navController, it) },
                    )
                }
            }

            composable(
                route = Screen.HourDetail.route,
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType },
                    navArgument("pos") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                val slug = entry.arguments?.getString("slug") ?: return@composable
                val pos = entry.arguments?.getString("pos")
                // Anchored targets ("part:<i>" from search) must open the raw
                // TEMPLATE hour — the anchors index its parts. Anchor-free
                // targets (the widget, contextual links) open today's
                // ASSEMBLED office under the user's rite, ready to pray.
                val hourCtx = androidx.compose.ui.platform.LocalContext.current
                val hourRite by remember { SettingsRepository(hourCtx.applicationContext) }
                    .missalRite.collectAsState(initial = com.lampstandhq.introibo.storage.settings.MissalRite.RITE_1962)
                val anchorIndex = pos?.removePrefix("part:")?.toIntOrNull()
                // The Office of the Dead is the same text every day: an anchored
                // target opens the reader's book too, the anchor (indexed on the
                // 1962 book) carried across to the same part.
                val dead = if (slug == com.lampstandhq.introibo.data.content.DeadOffice.SLUG) ContentStore.officeOfTheDead(hourRite) else null
                val hour = if (pos == null || dead != null) {
                    dead ?: ContentStore.hourForToday(slug, hourRite) ?: ContentStore.hour(slug)
                } else {
                    ContentStore.hour(slug)
                }
                val scrollIndex = if (dead != null && anchorIndex != null) {
                    ContentStore.hour(slug)?.let { com.lampstandhq.introibo.data.content.DeadOffice.anchor(anchorIndex, it, dead) } ?: anchorIndex
                } else {
                    anchorIndex
                }
                hour?.let { h ->
                    HourSheet(
                        hour = h,
                        onDismiss = { navController.popBackStack() },
                        scrollToPartIndex = scrollIndex,
                        onLinkTap = { DeepLinkRouter.open(navController, it) },
                    )
                }
            }
        }
        }
    }
}
