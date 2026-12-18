package com.cinema

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cinema.data.AppPrefs
import com.cinema.data.UiPrefs
import com.cinema.data.api.TmdbConfig
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.BottomBarItem
import com.cinema.ui.components.CinemaBottomBar
import com.cinema.ui.screens.CollectionScreen
import com.cinema.ui.screens.DetailScreen
import com.cinema.ui.screens.HomeScreen
import com.cinema.ui.screens.PersonScreen
import com.cinema.ui.screens.PlayerScreen
import com.cinema.ui.screens.ServerSelectionScreen
import com.cinema.ui.screens.SettingsScreen
import com.cinema.ui.theme.CinemaTheme
import com.cinema.viewmodel.BrowseKind

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TmdbConfig.key = AppPrefs.tmdbKey(this)
        UiPrefs.load(this)
        com.cinema.data.I18n.init(this)
        com.cinema.data.UserProfile.load(this)
        com.cinema.data.WatchHistory.load(this)
        com.cinema.data.Favorites.load(this)
        com.cinema.data.internal.InternalLibrary.load(this)
        com.cinema.data.SeriesTracker.load(this)
        com.cinema.data.NetworkMonitor.start(this)
        com.cinema.data.HlsDownloader.restorePendingQueue(this)
        com.cinema.data.TorrentDownloadService.restore(this)
        com.cinema.ui.theme.AppTheme.load(this)
        enableEdgeToEdge(
            statusBarStyle     = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent { CinemaTheme { CinemaNavigation() } }
    }
}

// ── Routes ────────────────────────────────────────────────────────────────────

/** Entry screen: the person picks Internal or Global. Nothing else is reachable without this choice. */
private const val ROUTE_SERVER   = "server"
private const val ROUTE_HOME     = "home"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_ACCOUNT  = "account"
private const val ROUTE_DOWNLOADS = "downloads"
private const val ROUTE_HISTORY  = "history"
private const val ROUTE_CALENDAR = "series_calendar"
private const val ROUTE_BROWSE   = "browse?kind={kind}&tv={tv}&id={id}&min={min}&name={name}"
private const val ROUTE_COLLECTION = "collection?id={id}&name={name}"
private const val ROUTE_DETAIL   =
    "detail?imdb={imdb}&tmdb={tmdb}&tv={tv}&title={title}" +
    "&year={year}&poster={poster}&rating={rating}&genre={genre}"
private const val ROUTE_PLAYER   = "player?url={url}&title={title}&tmdb={tmdb}&tv={tv}&season={season}&episode={episode}&internal={internal}"
private const val ROUTE_INTERNAL = "internal"
private const val ROUTE_INTERNAL_DETAIL = "internal_detail?id={id}&series={series}&title={title}"
private const val ROUTE_INTERNAL_LIBRARY = "internal_library"
private const val ROUTE_PERSON   = "person?id={id}&name={name}"
private fun stringArg(name: String): NamedNavArgument =
    navArgument(name) { type = NavType.StringType; defaultValue = "" }

private fun detailRoute(item: MediaItem): String =
    "detail?imdb=${Uri.encode(item.imdbId.orEmpty())}" +
    "&tmdb=${Uri.encode(item.tmdbId.orEmpty())}" +
    "&tv=${item.isTv}" +
    "&title=${Uri.encode(item.title)}" +
    "&year=${Uri.encode(item.year)}" +
    "&poster=${Uri.encode(item.posterUrl.orEmpty())}" +
    "&rating=${Uri.encode(item.rating)}" +
    "&genre=${Uri.encode(item.genre)}"

private fun browseRoute(kind: BrowseKind, isTv: Boolean, id: Int, min: Int, name: String) =
    "browse?kind=${kind.name}&tv=$isTv&id=$id&min=$min&name=${Uri.encode(name)}"

private fun personRoute(id: Int, name: String) =
    "person?id=$id&name=${Uri.encode(name)}"

private fun internalDetailRoute(id: Int, isSeries: Boolean, title: String) =
    "internal_detail?id=$id&series=$isSeries&title=${Uri.encode(title)}"

// ── Navigation ────────────────────────────────────────────────────────────────

@Composable
fun CinemaNavigation() {
    val navController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current

    // Bottom bar on the Global main pages: Home, Downloads, History and Series Calendar.
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val barItems = remember {
        listOf(
            BottomBarItem(ROUTE_HOME, "خانه", Icons.Rounded.Home),
            BottomBarItem(ROUTE_DOWNLOADS, "دانلودها", Icons.Rounded.Download),
            BottomBarItem(ROUTE_HISTORY, "سابقه", Icons.Rounded.History),
            BottomBarItem(ROUTE_CALENDAR, "تقویم", Icons.Rounded.CalendarMonth)
        )
    }
    val showBar = barItems.any { it.route == currentRoute }
    val showOffline = !com.cinema.data.NetworkMonitor.online && currentRoute?.startsWith("player") != true

    Column(Modifier.fillMaxSize().background(com.cinema.ui.theme.CinemaBackground)) {
    if (showOffline) {
        com.cinema.ui.components.Text(
            text = "اتصال به اینترنت برقرار نیست. دانلودشده‌ها از صفحه‌ی دانلودها در دسترس‌اند.",
            color = androidx.compose.ui.graphics.Color.White,
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(com.cinema.ui.theme.CinemaRed.copy(alpha = 0.92f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
    Box(
        Modifier.weight(1f)
            .then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)
            .then(if (showOffline) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
    ) {

    // Short fades instead of the default 700ms transition: quicker, no heavy motion.
    NavHost(
        navController       = navController,
        startDestination    = ROUTE_SERVER,
        enterTransition     = { fadeIn(tween(220)) },
        exitTransition      = { fadeOut(tween(160)) },
        popEnterTransition  = { fadeIn(tween(220)) },
        popExitTransition   = { fadeOut(tween(160)) }
    ) {

        // Server choice: the two worlds are separate. Internal never shows Global pages and vice versa.
        composable(ROUTE_SERVER) {
            ServerSelectionScreen(
                onInternalClick = { navController.navigate(ROUTE_INTERNAL) },
                onGlobalClick = { navController.navigate(ROUTE_HOME) }
            )
        }

        // ── Global server ────────────────────────────────────────────────
        // Home
        composable(ROUTE_HOME) {
            HomeScreen(
                onMediaClick    = { item  -> navController.navigate(detailRoute(item)) },
                onPersonClick   = { id, name -> navController.navigate(personRoute(id, name)) },
                onCollectionClick = { id, name -> navController.navigate("collection?id=$id&name=${Uri.encode(name)}") },
                onBrowse        = { kind, isTv, id, min, name -> navController.navigate(browseRoute(kind, isTv, id, min, name)) },
                onSettingsClick = { navController.navigate(ROUTE_SETTINGS) },
                onAccountClick  = { navController.navigate(ROUTE_ACCOUNT) },
                onInternalServerClick = { navController.navigate(ROUTE_INTERNAL) }
            )
        }

        // Collection (e.g. Harry Potter)
        composable(
            route     = ROUTE_COLLECTION,
            arguments = listOf(
                navArgument("id") { type = NavType.IntType; defaultValue = 0 },
                stringArg("name")
            )
        ) { entry ->
            CollectionScreen(
                collectionId = entry.arguments?.getInt("id") ?: 0,
                name         = entry.arguments?.getString("name").orEmpty(),
                onBack       = { navController.popBackStack() },
                onMediaClick = { item -> navController.navigate(detailRoute(item)) }
            )
        }

        // "See all" lists: top 250, a genre, a rating band, all genres, all collections
        composable(
            route     = ROUTE_BROWSE,
            arguments = listOf(
                stringArg("kind"), stringArg("tv"), stringArg("name"),
                navArgument("id")  { type = NavType.IntType; defaultValue = 0 },
                navArgument("min") { type = NavType.IntType; defaultValue = 0 }
            )
        ) { entry ->
            val args = entry.arguments
            com.cinema.ui.screens.BrowseScreen(
                kind  = runCatching { BrowseKind.valueOf(args?.getString("kind").orEmpty()) }.getOrDefault(BrowseKind.TOP250),
                isTv  = args?.getString("tv") == "true",
                id    = args?.getInt("id") ?: 0,
                min   = args?.getInt("min") ?: 0,
                title = args?.getString("name").orEmpty(),
                onBack = { navController.popBackStack() },
                onMediaClick = { item -> navController.navigate(detailRoute(item)) },
                onCollectionClick = { id, name -> navController.navigate("collection?id=$id&name=${Uri.encode(name)}") },
                onBrowse = { kind, isTv, id, min, name -> navController.navigate(browseRoute(kind, isTv, id, min, name)) }
            )
        }

        // Downloads (finished files + the running download)
        composable(ROUTE_DOWNLOADS) {
            com.cinema.ui.screens.DownloadsScreen(
                onPlay = { uri, title ->
                    navController.navigate("player?url=${Uri.encode(uri)}&title=${Uri.encode(title)}")
                }
            )
        }

        // History (what was played)
        composable(ROUTE_HISTORY) {
            com.cinema.ui.screens.HistoryScreen(
                onMediaClick = { item -> navController.navigate(detailRoute(item)) }
            )
        }

        // Series release calendar
        composable(ROUTE_CALENDAR) {
            com.cinema.ui.screens.SeriesCalendarScreen(
                onMediaClick = { item -> navController.navigate(detailRoute(item)) }
            )
        }

        // Settings
        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onAccountClick = { navController.navigate(ROUTE_ACCOUNT) }
            )
        }

        // Account (name, favourite genres and actor)
        composable(ROUTE_ACCOUNT) {
            com.cinema.ui.screens.AccountScreen(onBack = { navController.popBackStack() })
        }

        // Movie / TV Detail
        composable(
            route     = ROUTE_DETAIL,
            arguments = listOf(
                stringArg("imdb"), stringArg("tmdb"),
                navArgument("tv") { type = NavType.BoolType; defaultValue = false },
                stringArg("title"), stringArg("year"),
                stringArg("poster"), stringArg("rating"), stringArg("genre")
            )
        ) { entry ->
            val args = entry.arguments
            val item = MediaItem(
                imdbId    = args?.getString("imdb")?.ifBlank { null },
                tmdbId    = args?.getString("tmdb")?.ifBlank { null },
                title     = args?.getString("title").orEmpty(),
                year      = args?.getString("year").orEmpty(),
                posterUrl = args?.getString("poster")?.ifBlank { null },
                rating    = args?.getString("rating").orEmpty(),
                genre     = args?.getString("genre").orEmpty(),
                isTv      = args?.getBoolean("tv") ?: false
            )
            if (item.embedId == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                DetailScreen(
                    item          = item,
                    onBack        = { navController.popBackStack() },
                    onPlay        = { url, title, tmdbId, isTv, season, episode ->
                        com.cinema.data.WatchHistory.record(context, item, title)
                        navController.navigate(
                            "player?url=${Uri.encode(url)}&title=${Uri.encode(title)}" +
                                "&tmdb=${Uri.encode(tmdbId)}&tv=$isTv&season=$season&episode=$episode"
                        )
                    },
                    onPersonClick = { id, name ->
                        navController.navigate(personRoute(id, name))
                    },
                    onMediaClick  = { other -> navController.navigate(detailRoute(other)) }
                )
            }
        }

        // Person
        composable(
            route     = ROUTE_PERSON,
            arguments = listOf(
                navArgument("id") { type = NavType.IntType; defaultValue = 0 },
                stringArg("name")
            )
        ) { entry ->
            PersonScreen(
                personId     = entry.arguments?.getInt("id") ?: 0,
                fallbackName = entry.arguments?.getString("name").orEmpty(),
                onBack       = { navController.popBackStack() },
                onTitleClick = { item -> navController.navigate(detailRoute(item)) }
            )
        }

        // ── Internal server (separate world: its own catalog and library) ──
        composable(ROUTE_INTERNAL) {
            com.cinema.ui.screens.InternalServerScreen(
                onGlobalClick = {
                    navController.navigate(ROUTE_HOME) {
                        popUpTo(ROUTE_SERVER) { inclusive = true }
                    }
                },
                onLibraryClick = { navController.navigate(ROUTE_INTERNAL_LIBRARY) },
                onMediaClick = { item ->
                    navController.navigate(internalDetailRoute(item.id, item.isSeries, item.title))
                }
            )
        }

        composable(ROUTE_INTERNAL_LIBRARY) {
            com.cinema.ui.screens.InternalLibraryScreen(
                onBack = { navController.popBackStack() },
                onMediaClick = { item -> navController.navigate(internalDetailRoute(item.id, item.isSeries, item.title)) }
            )
        }

        composable(
            route = ROUTE_INTERNAL_DETAIL,
            arguments = listOf(
                navArgument("id") { type = NavType.IntType },
                navArgument("series") { type = NavType.BoolType; defaultValue = false },
                stringArg("title")
            )
        ) { entry ->
            com.cinema.ui.screens.InternalDetailScreen(
                id = entry.arguments?.getInt("id") ?: 0,
                isSeries = entry.arguments?.getBoolean("series") ?: false,
                fallbackTitle = entry.arguments?.getString("title").orEmpty(),
                onBack = { navController.popBackStack() },
                onPlay = { url, title, isSeries, season, episode ->
                    com.cinema.data.internal.InternalCatalogStore.get(
                        entry.arguments?.getInt("id") ?: 0, isSeries
                    )?.let { com.cinema.data.internal.InternalLibrary.recordPlay(context, it) }
                    navController.navigate(
                        "player?url=${Uri.encode(url)}&title=${Uri.encode(title)}&tmdb=&tv=$isSeries" +
                            "&season=${season ?: ""}&episode=${episode ?: ""}&internal=true"
                    )
                }
            )
        }

        // Player (shared by both worlds; `internal=true` keeps its progress separate)
        composable(
            route     = ROUTE_PLAYER,
            arguments = listOf(stringArg("url"), stringArg("title"), stringArg("tmdb"),
                stringArg("tv"), stringArg("season"), stringArg("episode"),
                navArgument("internal") { type = NavType.BoolType; defaultValue = false })
        ) { entry ->
            PlayerScreen(
                url   = entry.arguments?.getString("url").orEmpty(),
                title = entry.arguments?.getString("title").orEmpty(),
                tmdbId = entry.arguments?.getString("tmdb").orEmpty(),
                isTv = entry.arguments?.getString("tv") == "true",
                season = entry.arguments?.getString("season")?.toIntOrNull(),
                episode = entry.arguments?.getString("episode")?.toIntOrNull(),
                allowExternalUrl = entry.arguments?.getBoolean("internal") == true,
                onBack = { navController.popBackStack() }
            )
        }
    }
    }
    if (showBar) {
        CinemaBottomBar(barItems, currentRoute) { route ->
            navController.navigate(route) {
                popUpTo(ROUTE_HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    }
}
