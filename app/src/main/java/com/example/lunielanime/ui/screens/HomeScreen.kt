package com.example.lunielanime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.lunielanime.data.network.AnimeRecommendation
import com.example.lunielanime.data.network.AnimeSearchResult
import com.example.lunielanime.ui.theme.*
import com.example.lunielanime.ui.viewmodel.AnimeViewModel
import com.example.lunielanime.ui.viewmodel.AuthViewModel
import com.example.lunielanime.R

// Proveedores disponibles (idénticos al frontend web)
private data class Provider(val label: String, val domain: String?, val isAdult: Boolean = false)
private val PROVIDERS = listOf(
    Provider("Todos", null),
    Provider("AnimeAV1", "animeav1.com"),
    Provider("AnimeFLV", "animeflv.net"),
    Provider("TioAnime", "tioanime.com"),
    Provider("JKAnime", "jkanime.net"),
    Provider("HentaiLA  18+", "hentaila.com", isAdult = true)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    animeViewModel: AnimeViewModel,
    authViewModel: AuthViewModel,
    onAnimeClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    onAdminClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val saludo = when (hour) {
        in 6..12 -> "Buenos días"
        in 13..19 -> "Buenas tardes"
        else -> "Buenas noches"
    }

    var searchQuery by remember { mutableStateOf("") }
    val recommendations by animeViewModel.recommendations.collectAsState()
    val searchResult by animeViewModel.searchResult.collectAsState()
    val genresList by animeViewModel.genres.collectAsState()
    val isLoading by animeViewModel.isLoading.collectAsState()
    val error by animeViewModel.error.collectAsState()

    val remainingDaysText = authViewModel.getRemainingDaysText()
    val user by authViewModel.user.collectAsState()

    var selectedProviderIndex by remember { mutableIntStateOf(0) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var isSearchActive by remember { mutableStateOf(false) }

    // Load recommendations when provider changes
    LaunchedEffect(selectedProviderIndex) {
        val domain = PROVIDERS[selectedProviderIndex].domain
        animeViewModel.loadRecommendations(domain)
    }

    // Trigger search as user types or changes filter with 500ms debounce
    LaunchedEffect(searchQuery, selectedProviderIndex, selectedGenre) {
        val domain = PROVIDERS[selectedProviderIndex].domain
        if (searchQuery.isNotBlank() || selectedGenre != null) {
            isSearchActive = true
            if (searchQuery.isNotBlank()) {
                kotlinx.coroutines.delay(500)
            }
            animeViewModel.searchAnime(searchQuery, domain, selectedGenre)
        } else {
            isSearchActive = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LUNIELANIME",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp,
                                style = LocalTextStyle.current.copy(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(AccentRed, AccentPurple, PrimaryCyan)
                                    )
                                )
                            )
                            user?.let {
                                Text(
                                    text = "$saludo, ${it.username}",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        user?.let { u ->
                            Box {
                                val isExpiringSoon = remainingDaysText.contains("expirado") ||
                                        remainingDaysText.contains("horas") ||
                                        remainingDaysText.contains("1 día")

                                val ringBrush = when {
                                    u.role == "admin" -> Brush.sweepGradient(listOf(AccentPurple, PrimaryCyan, AccentPurple))
                                    isExpiringSoon -> Brush.sweepGradient(listOf(AccentRed, Color.Red, AccentRed))
                                    else -> Brush.sweepGradient(listOf(PrimaryCyan, Color.Green, PrimaryCyan))
                                }

                                val context = androidx.compose.ui.platform.LocalContext.current
                                val avatarRes = remember(u.avatar) {
                                    val raw = u.avatar?.removeSuffix(".png") ?: "avatar1"
                                    val match = Regex("""avatar_?0*(\d+)""").matchEntire(raw)
                                    val cleanName = if (match != null) "avatar${match.groupValues[1]}" else raw
                                    val id = context.resources.getIdentifier(cleanName, "drawable", context.packageName)
                                    if (id != 0) id else R.drawable.avatar1
                                }

                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.res.painterResource(id = avatarRes),
                                    contentDescription = "Avatar",
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(50.dp))
                                        .border(2.dp, ringBrush, RoundedCornerShape(50.dp))
                                        .clickable { showMenu = true }
                                )

                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    modifier = Modifier.background(SurfaceDark)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Mi Perfil", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryCyan) },
                                        onClick = {
                                            showMenu = false
                                            onProfileClick()
                                        }
                                    )
                                    if (u.role == "admin") {
                                        DropdownMenuItem(
                                            text = { Text("Panel Admin", color = Color.White) },
                                            leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AccentPurple) },
                                            onClick = {
                                                showMenu = false
                                                onAdminClick()
                                            }
                                        )
                                    }
                                    HorizontalDivider(color = BorderColor)
                                    DropdownMenuItem(
                                        text = { Text("Cerrar Sesión", color = AccentRed) },
                                        leadingIcon = { Icon(Icons.Default.ExitToApp, contentDescription = null, tint = AccentRed) },
                                        onClick = {
                                            showMenu = false
                                            authViewModel.logout()
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = BackgroundDark
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar anime...", color = TextSecondary, fontSize = 14.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentRed,
                    unfocusedBorderColor = BorderColor,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AccentRed,
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            // Provider selector
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                items(PROVIDERS.size) { index ->
                    val isSelected = selectedProviderIndex == index
                    val provider = PROVIDERS[index]
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected)
                                    Brush.horizontalGradient(
                                        colors = if (provider.isAdult)
                                            listOf(AccentRed, Color(0xFF9B1C1C))
                                        else
                                            listOf(AccentRed, AccentPurple)
                                    )
                                else
                                    Brush.linearGradient(colors = listOf(SurfaceDark, SurfaceDark))
                            )
                            .border(
                                width = if (provider.isAdult && !isSelected) 1.dp else 0.dp,
                                color = if (provider.isAdult && !isSelected) AccentRed.copy(alpha = 0.4f) else Color.Transparent,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedProviderIndex = index }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = provider.label,
                            color = if (isSelected) Color.White
                                    else if (provider.isAdult) AccentRed
                                    else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected || provider.isAdult) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Category/Genre selector
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                item {
                    val isSelected = selectedGenre == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected)
                                    Brush.horizontalGradient(colors = listOf(AccentRed, AccentPurple))
                                else
                                    Brush.linearGradient(colors = listOf(SurfaceDark, SurfaceDark))
                            )
                            .clickable { selectedGenre = null }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Todos los géneros",
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                items(genresList) { genre ->
                    val isSelected = selectedGenre == genre.slug
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected)
                                    Brush.horizontalGradient(colors = listOf(AccentRed, AccentPurple))
                                else
                                    Brush.linearGradient(colors = listOf(SurfaceDark, SurfaceDark))
                            )
                            .clickable { selectedGenre = genre.slug }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = genre.name,
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Main content area
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = AccentRed,
                                modifier = Modifier.size(40.dp),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Cargando...", color = TextSecondary, fontSize = 13.sp)
                        }
                    }
                }

                error != null && recommendations.isEmpty() && !isSearchActive -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = AccentRed,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No se pudieron cargar las recomendaciones.",
                                color = TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { animeViewModel.loadRecommendations(PROVIDERS[selectedProviderIndex].domain) },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Reintentar", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                isSearchActive -> {
                    // Search results grid
                    if (searchResult.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sin resultados para \"$searchQuery\"", color = TextSecondary, fontSize = 14.sp)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(searchResult) { anime ->
                                AnimeGridCard(anime = anime, onClick = { onAnimeClick(anime.url) })
                            }
                        }
                    }
                }

                else -> {
                    // Home: recommendations
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Featured horizontal carousel
                        item {
                            Column {
                                SectionHeader(icon = Icons.Default.Star, title = "Recomendados y Novedades")
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp)
                                ) {
                                    items(recommendations.take(8)) { anime ->
                                        AnimePosterCard(anime = anime, onClick = { onAnimeClick(anime.url) })
                                    }
                                }
                            }
                        }

                        // List section
                        if (recommendations.size > 8) {
                            item {
                                SectionHeader(icon = Icons.Default.Update, title = "Últimas Actualizaciones")
                            }
                            items(recommendations.drop(8)) { anime ->
                                AnimeListItem(anime = anime, onClick = { onAnimeClick(anime.url) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentRed,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun AnimeGridCard(anime: AnimeSearchResult, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column {
            Box {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(anime.cover)
                        .crossfade(true)
                        .build(),
                    contentDescription = anime.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                )
                // Provider badge
                anime.provider?.let {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(AccentRed.copy(alpha = 0.9f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(it, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = anime.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AnimePosterCard(anime: AnimeRecommendation, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.width(140.dp).clickable(onClick = onClick)
    ) {
        Column {
            Box {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(anime.cover)
                        .crossfade(true)
                        .build(),
                    contentDescription = anime.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                )
                // Gradient at bottom for title readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, SurfaceDark)
                            )
                        )
                )
                anime.type?.let {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(AccentPurple.copy(alpha = 0.85f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(it, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = anime.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                anime.provider?.let {
                    Text(it, color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun AnimeListItem(anime: AnimeRecommendation, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceDark)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(anime.cover)
                    .crossfade(true)
                    .build(),
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 72.dp, height = 96.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = anime.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            anime.type?.let {
                Text(
                    text = it,
                    color = AccentPurple,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            anime.latest_episodes?.firstOrNull()?.let {
                Text(
                    text = "Último: $it",
                    color = PrimaryCyan,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            anime.provider?.let {
                Text(text = it, color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(AccentRed.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = AccentRed,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
