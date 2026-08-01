package com.example.lunielanime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.lunielanime.data.network.RetrofitClient
import com.example.lunielanime.ui.navigation.NavGraph
import com.example.lunielanime.ui.navigation.Screen
import com.example.lunielanime.ui.theme.BackgroundDark
import com.example.lunielanime.ui.theme.LunielAnimeTheme
import com.example.lunielanime.ui.viewmodel.AdminViewModel
import com.example.lunielanime.ui.viewmodel.AnimeViewModel
import com.example.lunielanime.ui.viewmodel.AuthViewModel
import com.example.lunielanime.ui.viewmodel.DownloadViewModel

class MainActivity : ComponentActivity() {

    private val authViewModel: AuthViewModel by viewModels()
    private val animeViewModel: AnimeViewModel by viewModels()
    private val downloadViewModel: DownloadViewModel by viewModels()
    private val adminViewModel: AdminViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Inicializar cliente Retrofit al arrancar la app
        RetrofitClient.initialize(applicationContext)

        enableEdgeToEdge()
        setContent {
            LunielAnimeTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
                val isExpired by authViewModel.isExpired.collectAsState()

                // Mostrar barra inferior solo si está logueado, no expirado, y no está en player/login/expired/profile/admin, ni está en modo horizontal
                val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                val showBottomBar = isAuthenticated && !isExpired && !isLandscape && 
                        currentRoute != Screen.Login.route &&
                        currentRoute != Screen.Expired.route &&
                        currentRoute != Screen.Profile.route &&
                        currentRoute != Screen.Admin.route &&
                        currentRoute?.startsWith("player") == false

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = BackgroundDark,
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                val items = listOf(Screen.Home, Screen.Favorites, Screen.History, Screen.Downloads)
                                items.forEach { screen ->
                                    val isSelected = currentRoute == screen.route
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = {
                                            if (currentRoute != screen.route) {
                                                navController.navigate(screen.route) {
                                                    popUpTo(Screen.Home.route) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        label = { Text(screen.title) },
                                        icon = {
                                            screen.icon?.let { icon ->
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = screen.title
                                                )
                                            }
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        NavGraph(
                            navController = navController,
                            authViewModel = authViewModel,
                            animeViewModel = animeViewModel,
                            downloadViewModel = downloadViewModel,
                            adminViewModel = adminViewModel
                        )
                    }
                }
            }
        }
    }
}