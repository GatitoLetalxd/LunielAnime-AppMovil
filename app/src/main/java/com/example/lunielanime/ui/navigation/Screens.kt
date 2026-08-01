package com.example.lunielanime.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    object Login : Screen("login", "Iniciar Sesión")
    object Expired : Screen("expired", "Acceso Expirado")
    
    // Bottom Navigation Screens
    object Home : Screen("home", "Inicio", Icons.Default.Home)
    object Favorites : Screen("favorites", "Favoritos", Icons.Default.Favorite)
    object History : Screen("history", "Historial", Icons.Default.History)
    object Downloads : Screen("downloads", "Descargas", Icons.Default.Download)
    object Profile : Screen("profile", "Perfil", Icons.Default.Person)
    
    // Details & Player
    object Details : Screen("details/{encodedUrl}", "Detalles") {
        fun createRoute(encodedUrl: String) = "details/$encodedUrl"
    }
    object Player : Screen("player/{encodedEpisodeUrl}/{encodedAnimeUrl}/{episodeNum}", "Reproductor") {
        fun createRoute(encodedEpisodeUrl: String, encodedAnimeUrl: String, episodeNum: Float) =
            "player/$encodedEpisodeUrl/$encodedAnimeUrl/$episodeNum"
    }
    object Admin : Screen("admin", "Administración")
}
