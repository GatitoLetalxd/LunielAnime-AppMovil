package com.example.lunielanime.ui.navigation

import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.example.lunielanime.ui.screens.*
import com.example.lunielanime.ui.viewmodel.AnimeViewModel
import com.example.lunielanime.ui.viewmodel.AuthViewModel
import com.example.lunielanime.ui.viewmodel.DownloadViewModel
import com.example.lunielanime.ui.viewmodel.AdminViewModel

@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel,
    animeViewModel: AnimeViewModel,
    downloadViewModel: DownloadViewModel,
    adminViewModel: AdminViewModel
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val isExpired by authViewModel.isExpired.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(isAuthenticated, isExpired, currentRoute) {
        if (isExpired && currentRoute != Screen.Expired.route) {
            navController.navigate(Screen.Expired.route) {
                popUpTo(0) { inclusive = true }
            }
        } else if (!isAuthenticated && currentRoute != Screen.Login.route && currentRoute != Screen.Expired.route) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val startDestination = when {
        isExpired -> Screen.Expired.route
        isAuthenticated -> Screen.Home.route
        else -> Screen.Login.route
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Login.route) {
            LoginScreen(
                authViewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Expired.route) {
            ExpiredScreen(
                authViewModel = authViewModel,
                onLogoutSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Expired.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Home.route) {
            HomeScreen(
                animeViewModel = animeViewModel,
                authViewModel = authViewModel,
                onAnimeClick = { animeUrl ->
                    val encoded = Base64.encodeToString(animeUrl.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
                    navController.navigate(Screen.Details.createRoute(encoded))
                },
                onProfileClick = {
                    navController.navigate(Screen.Profile.route)
                },
                onAdminClick = {
                    navController.navigate(Screen.Admin.route)
                }
            )
        }

        composable(Screen.Favorites.route) {
            FavoritesScreen(
                animeViewModel = animeViewModel,
                onAnimeClick = { animeUrl ->
                    val encoded = Base64.encodeToString(animeUrl.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
                    navController.navigate(Screen.Details.createRoute(encoded))
                }
            )
        }

        composable(Screen.History.route) {
            HistoryScreen(
                animeViewModel = animeViewModel,
                onAnimeClick = { animeUrl ->
                    val encoded = Base64.encodeToString(animeUrl.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
                    navController.navigate(Screen.Details.createRoute(encoded))
                }
            )
        }

        composable(Screen.Downloads.route) {
            DownloadsScreen(
                downloadViewModel = downloadViewModel,
                animeViewModel = animeViewModel,
                onPlayLocalFile = { localPath ->
                    val encodedPath = Base64.encodeToString(localPath.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
                    navController.navigate(Screen.Player.createRoute(encodedPath, "local", 0f))
                }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                authViewModel = authViewModel,
                onLogoutSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                    }
                },
                onAdminClick = {
                    navController.navigate(Screen.Admin.route)
                },
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Screen.Details.route,
            arguments = listOf(navArgument("encodedUrl") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedUrl = backStackEntry.arguments?.getString("encodedUrl") ?: ""
            val animeUrl = String(Base64.decode(encodedUrl, Base64.URL_SAFE or Base64.NO_WRAP))
            DetailsScreen(
                animeUrl = animeUrl,
                animeViewModel = animeViewModel,
                downloadViewModel = downloadViewModel,
                onBackClick = { navController.popBackStack() },
                onPlayEpisode = { videoUrl, animeUrlArg, episodeNum ->
                    val encodedVideoUrl = Base64.encodeToString(videoUrl.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
                    val encodedAnimeUrl = Base64.encodeToString(animeUrlArg.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
                    navController.navigate(Screen.Player.createRoute(encodedVideoUrl, encodedAnimeUrl, episodeNum))
                }
            )
        }

        composable(
            route = Screen.Player.route,
            arguments = listOf(
                navArgument("encodedEpisodeUrl") { type = NavType.StringType },
                navArgument("encodedAnimeUrl") { type = NavType.StringType },
                navArgument("episodeNum") { type = NavType.FloatType }
            )
        ) { backStackEntry ->
            val encodedUrl = backStackEntry.arguments?.getString("encodedEpisodeUrl") ?: ""
            val videoUrl = String(Base64.decode(encodedUrl, Base64.URL_SAFE or Base64.NO_WRAP))

            PlayerScreen(
                videoUrl = videoUrl,
                downloadViewModel = downloadViewModel,
                onPlaybackEnded = {
                    navController.popBackStack()
                },
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Admin.route) {
            AdminScreen(
                adminViewModel = adminViewModel,
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }
    }
}
