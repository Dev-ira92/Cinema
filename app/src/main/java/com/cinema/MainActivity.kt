package com.cinema

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cinema.data.AppPrefs
import com.cinema.data.UiPrefs
import com.cinema.data.api.TmdbConfig
import com.cinema.data.model.AnimeItem
import com.cinema.data.model.MediaItem
import com.cinema.ui.screens.AnimeDetailScreen
import com.cinema.ui.screens.CollectionScreen
import com.cinema.ui.screens.DetailScreen
import com.cinema.ui.screens.HomeScreen
import com.cinema.ui.screens.PersonScreen
import com.cinema.ui.screens.PlayerScreen
import com.cinema.ui.screens.SettingsScreen
import com.cinema.ui.theme.CinemaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TmdbConfig.key = AppPrefs.tmdbKey(this)
        UiPrefs.load(this)
        enableEdgeToEdge(
            statusBarStyle     = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent { CinemaTheme { CinemaNavigation() } }
    }
}

// ── Routes ────────────────────────────────────────────────────────────────────

private const val ROUTE_HOME     = "home"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_COLLECTION = "collection?id={id}&name={name}"
private const val ROUTE_DETAIL   =
    "detail?imdb={imdb}&tmdb={tmdb}&tv={tv}&title={title}" +
    "&year={year}&poster={poster}&rating={rating}&genre={genre}"
private const val ROUTE_PLAYER   = "player?url={url}&title={title}"
private const val ROUTE_PERSON   = "person?id={id}&name={name}"
private const val ROUTE_ANIME    =
    "anime?id={id}&title={title}&poster={poster}" +
    "&rating={rating}&episodes={episodes}&year={year}"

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

private fun animeRoute(anime: AnimeItem): String =
    "anime?id=${anime.anilistId}" +
    "&title=${Uri.encode(anime.title)}" +
    "&poster=${Uri.encode(anime.posterUrl.orEmpty())}" +
    "&rating=${Uri.encode(anime.rating)}" +
    "&episodes=${anime.episodes}" +
    "&year=${Uri.encode(anime.year)}"

private fun personRoute(id: Int, name: String) =
    "person?id=$id&name=${Uri.encode(name)}"

// ── Navigation ────────────────────────────────────────────────────────────────

@Composable
fun CinemaNavigation() {
    val navController = rememberNavController()

    // Short fades instead of the default 700ms transition: quicker, no heavy motion.
    NavHost(
        navController       = navController,
        startDestination    = ROUTE_HOME,
        enterTransition     = { fadeIn(tween(220)) },
        exitTransition      = { fadeOut(tween(160)) },
        popEnterTransition  = { fadeIn(tween(220)) },
        popExitTransition   = { fadeOut(tween(160)) }
    ) {

        // Home
        composable(ROUTE_HOME) {
            HomeScreen(
                onMediaClick    = { item  -> navController.navigate(detailRoute(item)) },
                onAnimeClick    = { anime -> navController.navigate(animeRoute(anime)) },
                onPersonClick   = { id, name -> navController.navigate(personRoute(id, name)) },
                onCollectionClick = { id, name -> navController.navigate("collection?id=$id&name=${Uri.encode(name)}") },
                onSettingsClick = { navController.navigate(ROUTE_SETTINGS) }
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

        // Settings
        composable(ROUTE_SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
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
                    onPlay        = { url, title ->
                        navController.navigate(
                            "player?url=${Uri.encode(url)}&title=${Uri.encode(title)}"
                        )
                    },
                    onPersonClick = { id, name ->
                        navController.navigate(personRoute(id, name))
                    },
                    onMediaClick  = { other -> navController.navigate(detailRoute(other)) }
                )
            }
        }

        // Anime Detail
        composable(
            route     = ROUTE_ANIME,
            arguments = listOf(
                navArgument("id")       { type = NavType.IntType; defaultValue = 0 },
                stringArg("title"), stringArg("poster"), stringArg("rating"),
                navArgument("episodes") { type = NavType.IntType; defaultValue = 0 },
                stringArg("year")
            )
        ) { entry ->
            val args  = entry.arguments
            val anime = AnimeItem(
                anilistId = args?.getInt("id") ?: 0,
                title     = args?.getString("title").orEmpty(),
                posterUrl = args?.getString("poster")?.ifBlank { null },
                rating    = args?.getString("rating").orEmpty(),
                episodes  = args?.getInt("episodes") ?: 0,
                year      = args?.getString("year").orEmpty()
            )
            AnimeDetailScreen(
                anime  = anime,
                onBack = { navController.popBackStack() },
                onPlay = { url, title ->
                    navController.navigate(
                        "player?url=${Uri.encode(url)}&title=${Uri.encode(title)}"
                    )
                },
                onAnimeClick = { other -> navController.navigate(animeRoute(other)) }
            )
        }

        // Player
        composable(
            route     = ROUTE_PLAYER,
            arguments = listOf(stringArg("url"), stringArg("title"))
        ) { entry ->
            PlayerScreen(
                url   = entry.arguments?.getString("url").orEmpty(),
                title = entry.arguments?.getString("title").orEmpty(),
                onBack = { navController.popBackStack() }
            )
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
    }
}
