package com.example.lunielanime.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.lunielanime.data.network.AnimeInfo
import com.example.lunielanime.data.network.EpisodeInfo
import com.example.lunielanime.data.network.VideoServer
import com.example.lunielanime.download.DownloadServerResolver
import com.example.lunielanime.ui.theme.*
import com.example.lunielanime.ui.viewmodel.AnimeViewModel
import com.example.lunielanime.ui.viewmodel.DownloadViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    animeUrl: String,
    animeViewModel: AnimeViewModel,
    downloadViewModel: DownloadViewModel,
    onBackClick: () -> Unit,
    onPlayEpisode: (String, String, Float) -> Unit
) {
    val animeInfo by animeViewModel.animeInfo.collectAsState()
    val isLoading by animeViewModel.isLoading.collectAsState()
    val error by animeViewModel.error.collectAsState()

    var isFavorite by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = remember(context) { context as? Activity }

    // Estados para Selección Múltiple
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedEpisodeUrls = remember { mutableStateListOf<String>() }

    // Estado para alerta de capítulo ya descargado
    var episodeToReplace by remember { mutableStateOf<Pair<EpisodeInfo, AnimeInfo>?>(null) }

    // Estados del reproductor integrado
    var activeEpisode by remember { mutableStateOf<EpisodeInfo?>(null) }
    var serversList by remember { mutableStateOf<List<VideoServer>>(emptyList()) }
    var isLoadingServers by remember { mutableStateOf(false) }
    var selectedServer by remember { mutableStateOf<VideoServer?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }

    // Permisos dinámicos para Android
    val permissionsToRequest = remember {
        val list = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            list.add(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            list.add(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        list.toTypedArray()
    }

    var pendingActionOnPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        pendingActionOnPermission?.invoke()
        pendingActionOnPermission = null
    }

    val runWithPermissions: (() -> Unit) -> Unit = { action ->
        if (permissionsToRequest.isEmpty()) {
            action()
        } else {
            pendingActionOnPermission = action
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(isLandscape, activeEpisode) {
        isFullscreen = isLandscape && activeEpisode != null
    }

    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            val window = act.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val window = act.window
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    var selectedLanguage by remember { mutableStateOf("sub") } // "sub" o "dub"

    val loadEpisodeStream: (EpisodeInfo) -> Unit = { episode ->
        activeEpisode = episode
        isLoadingServers = true
        selectedServer = null
        serversList = emptyList()

        animeInfo?.let { info ->
            animeViewModel.updateWatchProgress(
                animeUrl = animeUrl,
                title = info.title,
                cover = info.cover,
                provider = info.provider,
                episodeNum = episode.number,
                episodeUrl = episode.url
            )
        }

        scope.launch {
            animeViewModel.getEpisodeLinks(episode.url)
                .onSuccess { servers ->
                    serversList = servers
                    // Para REPRODUCCIÓN ONLINE: Priorizar servidor HLS predeterminado
                    selectedServer = servers.find { it.server.lowercase().contains("hls") && it.language == selectedLanguage }
                        ?: servers.find { it.server.lowercase().contains("hls") }
                        ?: servers.find { it.language == selectedLanguage }
                        ?: servers.firstOrNull()
                }
                .onFailure {
                    Toast.makeText(context, "Error al cargar servidores: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            isLoadingServers = false
        }
    }

    fun downloadEpisode(episode: EpisodeInfo, info: AnimeInfo, forceOverwrite: Boolean = false) {
        runWithPermissions {
            scope.launch {
                if (!forceOverwrite) {
                    val existing = downloadViewModel.getExistingDownload(episode.url)
                    if (existing != null && existing.status == "COMPLETED") {
                        episodeToReplace = Pair(episode, info)
                        return@launch
                    }
                }

                if (forceOverwrite) {
                    val existing = downloadViewModel.getExistingDownload(episode.url)
                    if (existing != null) {
                        downloadViewModel.deleteDownload(existing)
                    }
                }

                Toast.makeText(context, "Buscando servidor para ${episode.title}...", Toast.LENGTH_SHORT).show()
                animeViewModel.getEpisodeLinks(episode.url)
                    .onSuccess { servers ->
                        val preferred = DownloadServerResolver.selectBestServer(servers, selectedLanguage)

                        if (preferred != null) {
                            val langTag = if (preferred.language.equals("dub", ignoreCase = true)) "DUB" else "SUB"
                            downloadViewModel.startDownload(
                                episodeUrl = episode.url,
                                animeTitle = info.title,
                                episodeTitle = episode.title,
                                animeUrl = animeUrl,
                                streamUrl = preferred.url,
                                serverName = "${preferred.server} ($langTag)"
                            )
                            Toast.makeText(context, "Descarga encolada ($langTag - ${preferred.server}): ${episode.title}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Servidores no disponibles para descarga", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .onFailure {
                        Toast.makeText(context, "Error al obtener servidores: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    fun downloadBatch(episodesToDownload: List<EpisodeInfo>, info: AnimeInfo) {
        if (episodesToDownload.isEmpty()) return
        runWithPermissions {
            scope.launch {
                Toast.makeText(context, "Encolando ${episodesToDownload.size} descargas...", Toast.LENGTH_SHORT).show()
                episodesToDownload.forEach { ep ->
                    animeViewModel.getEpisodeLinks(ep.url)
                        .onSuccess { servers ->
                            val preferred = DownloadServerResolver.selectBestServer(servers, selectedLanguage)
                            if (preferred != null) {
                                val langTag = if (preferred.language.equals("dub", ignoreCase = true)) "DUB" else "SUB"
                                downloadViewModel.startDownload(
                                    episodeUrl = ep.url,
                                    animeTitle = info.title,
                                    episodeTitle = ep.title,
                                    animeUrl = animeUrl,
                                    streamUrl = preferred.url,
                                    serverName = "${preferred.server} ($langTag)"
                                )
                            }
                        }
                }
            }
        }
    }

    LaunchedEffect(animeUrl) {
        animeViewModel.loadAnimeInfo(animeUrl)
        animeViewModel.isAnimeFavorite(animeUrl) {
            isFavorite = it
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                if (!isFullscreen) {
                    TopAppBar(
                        title = { Text("Detalles", fontWeight = FontWeight.Bold, color = Color.White) },
                        navigationIcon = {
                            IconButton(onClick = onBackClick) {
                                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
                    )
                }
            },
            containerColor = BackgroundDark
        ) { innerPadding ->
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryCyan)
                }
            } else if (error != null) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(text = error ?: "Ocurrió un error", color = TertiaryAccent, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            } else {
                animeInfo?.let { info ->
                    val sortedEpisodes = remember(info.episodes) {
                        info.episodes.sortedBy { it.number }
                    }
                    val currentIdx = remember(activeEpisode, sortedEpisodes) {
                        sortedEpisodes.indexOfFirst { it.url == activeEpisode?.url }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isFullscreen) PaddingValues(0.dp) else innerPadding)
                    ) {
                        if (!isFullscreen) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (activeEpisode != null) {
                                    Spacer(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                    )

                                    PlayerControls(
                                        activeEpisode = activeEpisode!!,
                                        serversList = serversList,
                                        selectedServer = selectedServer,
                                        onServerSelected = { selectedServer = it },
                                        onPrevClick = {
                                            if (currentIdx > 0) {
                                                loadEpisodeStream(sortedEpisodes[currentIdx - 1])
                                            }
                                        },
                                        onNextClick = {
                                            if (currentIdx >= 0 && currentIdx < sortedEpisodes.size - 1) {
                                                loadEpisodeStream(sortedEpisodes[currentIdx + 1])
                                            }
                                        },
                                        onFullscreenClick = { isFullscreen = true },
                                        sortedEpisodes = sortedEpisodes,
                                        currentIdx = currentIdx
                                    )
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    if (activeEpisode == null) {
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(240.dp)
                                            ) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(LocalContext.current)
                                                        .data(info.cover)
                                                        .crossfade(true)
                                                        .build(),
                                                    contentDescription = info.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .fillMaxHeight()
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                colors = listOf(Color.Transparent, BackgroundDark),
                                                                startY = 80f
                                                            )
                                                        )
                                                )
                                                val buttonColor by animateColorAsState(
                                                    if (isFavorite) TertiaryAccent else Color.White.copy(alpha = 0.8f),
                                                    label = "Color favorito"
                                                )
                                                FloatingActionButton(
                                                    onClick = {
                                                        animeViewModel.toggleFavorite(animeUrl, info.title, info.cover, info.provider)
                                                        isFavorite = !isFavorite
                                                    },
                                                    containerColor = buttonColor,
                                                    contentColor = if (isFavorite) Color.White else Color.Black,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(16.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                        contentDescription = "Favorito"
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Información del Anime
                                    item {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                text = info.title,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = info.type.uppercase(),
                                                    color = PrimaryCyan,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .border(1.dp, PrimaryCyan, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                                Text(
                                                    text = info.status,
                                                    color = Color.Green,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .border(1.dp, Color.Green, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                                Text(
                                                    text = info.provider,
                                                    color = SecondaryBlue,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .border(1.dp, SecondaryBlue, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            Text(
                                                text = info.synopsis,
                                                color = TextSecondary,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            )

                                            Spacer(modifier = Modifier.height(16.dp))

                                            Text(
                                                text = "Gestión de Descargas",
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    // PANEL DE DESCARGAS (Botón Descargar Todo, Modo Selección y Selector de Idioma)
                                    if (info.episodes.isNotEmpty()) {
                                        item {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(SurfaceDark)
                                                    .padding(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    // BOTÓN 1: Descargar Todo
                                                    Button(
                                                        onClick = {
                                                            downloadBatch(info.episodes, info)
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f).height(42.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Download,
                                                            contentDescription = "Descargar Todo",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "Descargar Todo (${info.episodes.size})",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }

                                                    // BOTÓN 2: Alternar Modo Selección Múltiple
                                                    OutlinedButton(
                                                        onClick = {
                                                            isSelectionMode = !isSelectionMode
                                                            if (!isSelectionMode) {
                                                                selectedEpisodeUrls.clear()
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            contentColor = if (isSelectionMode) PrimaryCyan else Color.White
                                                        ),
                                                        border = androidx.compose.foundation.BorderStroke(
                                                            1.dp,
                                                            if (isSelectionMode) PrimaryCyan else BorderColor
                                                        ),
                                                        modifier = Modifier.height(42.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.SelectAll,
                                                            contentDescription = "Seleccionar",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = if (isSelectionMode) "Cancelar" else "Seleccionar",
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(10.dp))

                                                // SELECTOR DE IDIOMA DE DESCARGA (SUB vs DUB)
                                                Text(
                                                    text = "Idioma preferido de descarga:",
                                                    color = TextSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(bottom = 6.dp)
                                                )

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    FilterChip(
                                                        selected = selectedLanguage == "sub",
                                                        onClick = { selectedLanguage = "sub" },
                                                        label = { Text("Sub Español", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = PrimaryCyan,
                                                            selectedLabelColor = Color.Black,
                                                            containerColor = SurfaceDarkVariant,
                                                            labelColor = Color.White
                                                        ),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f)
                                                    )

                                                    FilterChip(
                                                        selected = selectedLanguage == "dub",
                                                        onClick = { selectedLanguage = "dub" },
                                                        label = { Text("Latino / Doblado", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = PrimaryCyan,
                                                            selectedLabelColor = Color.Black,
                                                            containerColor = SurfaceDarkVariant,
                                                            labelColor = Color.White
                                                        ),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }

                                    // Lista de Episodios
                                    if (info.episodes.isEmpty()) {
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(32.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("No hay episodios disponibles.", color = Color.Gray)
                                            }
                                        }
                                    } else {
                                        items(info.episodes) { episode ->
                                            val isSelected = selectedEpisodeUrls.contains(episode.url)
                                            EpisodeRowItem(
                                                episode = episode,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = isSelected,
                                                onToggleSelection = {
                                                    if (isSelected) {
                                                        selectedEpisodeUrls.remove(episode.url)
                                                    } else {
                                                        selectedEpisodeUrls.add(episode.url)
                                                    }
                                                },
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        if (isSelected) {
                                                            selectedEpisodeUrls.remove(episode.url)
                                                        } else {
                                                            selectedEpisodeUrls.add(episode.url)
                                                        }
                                                    } else {
                                                        loadEpisodeStream(episode)
                                                    }
                                                },
                                                onDownloadClick = {
                                                    downloadEpisode(episode, info)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // BARRA FLOTANTE EN MODO SELECCIÓN MÚLTIPLE
                        if (isSelectionMode && !isFullscreen) {
                            Surface(
                                color = SurfaceDarkVariant,
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedEpisodeUrls.size} seleccionados",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = {
                                                if (selectedEpisodeUrls.size == info.episodes.size) {
                                                    selectedEpisodeUrls.clear()
                                                } else {
                                                    selectedEpisodeUrls.clear()
                                                    selectedEpisodeUrls.addAll(info.episodes.map { it.url })
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = if (selectedEpisodeUrls.size == info.episodes.size) "Deseleccionar" else "Marcar Todos",
                                                color = PrimaryCyan
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                val selectedEps = info.episodes.filter { selectedEpisodeUrls.contains(it.url) }
                                                downloadBatch(selectedEps, info)
                                                isSelectionMode = false
                                                selectedEpisodeUrls.clear()
                                            },
                                            enabled = selectedEpisodeUrls.isNotEmpty(),
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
                                        ) {
                                            Text("Descargar (${selectedEpisodeUrls.size})", color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // DIÁLOGO DE CONFIRMACIÓN PARA REEMPLAZAR DESCARGA EXISTENTE
                        if (episodeToReplace != null) {
                            val epPair = episodeToReplace!!
                            AlertDialog(
                                onDismissRequest = { episodeToReplace = null },
                                containerColor = SurfaceDark,
                                title = {
                                    Text(
                                        text = "Capítulo ya descargado",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                },
                                text = {
                                    Text(
                                        text = "El capítulo '${epPair.first.title}' ya se encuentra descargado en tu dispositivo. ¿Deseas eliminar el archivo existente y reemplazarlo?",
                                        color = TextSecondary,
                                        fontSize = 14.sp
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val (ep, info) = epPair
                                            episodeToReplace = null
                                            downloadEpisode(ep, info, forceOverwrite = true)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
                                    ) {
                                        Text("Reemplazar", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = { episodeToReplace = null }
                                    ) {
                                        Text("Cancelar", color = PrimaryCyan)
                                    }
                                }
                            )
                        }

                        // El Reproductor de Video
                        if (activeEpisode != null) {
                            val playerModifier = if (isFullscreen) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .align(Alignment.TopCenter)
                            }

                            Box(
                                modifier = playerModifier.background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoadingServers) {
                                    CircularProgressIndicator(color = PrimaryCyan)
                                } else {
                                    selectedServer?.let { server ->
                                        WebViewVideoPlayer(
                                            url = server.url,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } ?: Text("Servidores no cargados", color = Color.Gray)
                                }

                                if (isFullscreen) {
                                    IconButton(
                                        onClick = { isFullscreen = false },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(16.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50.dp))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FullscreenExit,
                                            contentDescription = "Salir de pantalla completa",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EpisodeRowItem(
    episode: EpisodeInfo,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelection: () -> Unit,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) PrimaryCyan.copy(alpha = 0.15f) else SurfaceDark
        ),
        shape = RoundedCornerShape(8.dp),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, PrimaryCyan) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelection() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = PrimaryCyan,
                        uncheckedColor = BorderColor
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Presiona para reproducir",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Descargar",
                        tint = AccentRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Reproducir",
                    tint = PrimaryCyan,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun PlayerControls(
    activeEpisode: EpisodeInfo,
    serversList: List<VideoServer>,
    selectedServer: VideoServer?,
    onServerSelected: (VideoServer) -> Unit,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    onFullscreenClick: () -> Unit,
    sortedEpisodes: List<EpisodeInfo>,
    currentIdx: Int
) {
    var isSubExpanded by remember { mutableStateOf(true) }
    var isDubExpanded by remember { mutableStateOf(true) }

    val subServers = remember(serversList) {
        serversList.filter { it.language == "sub" || it.language.isNullOrBlank() }
    }
    val dubServers = remember(serversList) {
        serversList.filter { it.language == "dub" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrevClick,
                enabled = currentIdx > 0,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = Color.White,
                    disabledContentColor = Color.Gray
                )
            ) {
                Icon(imageVector = Icons.Default.SkipPrevious, contentDescription = "Episodio Anterior")
            }

            Text(
                text = activeEpisode.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            IconButton(
                onClick = onFullscreenClick,
                colors = IconButtonDefaults.iconButtonColors(contentColor = PrimaryCyan)
            ) {
                Icon(imageVector = Icons.Default.Fullscreen, contentDescription = "Pantalla Completa")
            }

            IconButton(
                onClick = onNextClick,
                enabled = currentIdx >= 0 && currentIdx < sortedEpisodes.size - 1,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = Color.White,
                    disabledContentColor = Color.Gray
                )
            ) {
                Icon(imageVector = Icons.Default.SkipNext, contentDescription = "Siguiente Episodio")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Servidores de Streaming Online",
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (serversList.isEmpty()) {
            Text(
                text = "Buscando servidores de video...",
                color = Color.Gray,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // SECCIÓN 1: SUBTITULADO ESPAÑOL
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDarkVariant),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isSubExpanded = !isSubExpanded }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "💬 Subtitulado Español (${subServers.size})",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Icon(
                                imageVector = if (isSubExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Desplegar Subtitulado",
                                tint = PrimaryCyan
                            )
                        }

                        if (isSubExpanded) {
                            Spacer(modifier = Modifier.height(4.dp))
                            if (subServers.isEmpty()) {
                                Text(
                                    text = "No hay servidores subtitulados disponibles",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                                )
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(subServers) { server ->
                                        val isSelected = selectedServer?.url == server.url
                                        val borderCol = if (isSelected) PrimaryCyan else BorderColor
                                        val bgCol = if (isSelected) PrimaryCyan.copy(alpha = 0.2f) else BackgroundDark
                                        val textCol = if (isSelected) PrimaryCyan else Color.White

                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(bgCol)
                                                .border(1.dp, borderCol, RoundedCornerShape(6.dp))
                                                .clickable { onServerSelected(server) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${server.server.uppercase()} (Subtitulado)",
                                                color = textCol,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SECCIÓN 2: LATINO DOBLADO
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDarkVariant),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isDubExpanded = !isDubExpanded }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🇲🇽 Latino Doblado (${dubServers.size})",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Icon(
                                imageVector = if (isDubExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Desplegar Doblado",
                                tint = PrimaryCyan
                            )
                        }

                        if (isDubExpanded) {
                            Spacer(modifier = Modifier.height(4.dp))
                            if (dubServers.isEmpty()) {
                                Text(
                                    text = "No hay servidores doblados en latino para este capítulo",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                                )
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(dubServers) { server ->
                                        val isSelected = selectedServer?.url == server.url
                                        val borderCol = if (isSelected) PrimaryCyan else BorderColor
                                        val bgCol = if (isSelected) PrimaryCyan.copy(alpha = 0.2f) else BackgroundDark
                                        val textCol = if (isSelected) PrimaryCyan else Color.White

                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(bgCol)
                                                .border(1.dp, borderCol, RoundedCornerShape(6.dp))
                                                .clickable { onServerSelected(server) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${server.server.uppercase()} (Latino Doblado)",
                                                color = textCol,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WebViewVideoPlayer(
    url: String,
    modifier: Modifier = Modifier
) {
    var loadedUrl by remember { mutableStateOf("") }
    var isPageLoading by remember { mutableStateOf(true) }

    fun loadContent(webView: WebView, targetUrl: String) {
        if (targetUrl.endsWith(".m3u8", ignoreCase = true)) {
            val hlsHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                  <script src="https://cdn.jsdelivr.net/npm/hls.js@latest"></script>
                  <style>
                    * { margin:0; padding:0; box-sizing:border-box; }
                    body, html { width:100%; height:100%; background:#000; overflow:hidden; }
                    video { width:100%; height:100%; object-fit:contain; }
                  </style>
                </head>
                <body>
                  <video id="video" controls autoplay playsinline webkit-playsinline></video>
                  <script>
                    var video = document.getElementById('video');
                    var videoSrc = '$targetUrl';
                    if (Hls.isSupported()) {
                      var hls = new Hls({ enableWorker: true });
                      hls.loadSource(videoSrc);
                      hls.attachMedia(video);
                      hls.on(Hls.Events.MANIFEST_PARSED, function() {
                        video.play().catch(function(e){ console.log(e); });
                      });
                    } else if (video.canPlayType('application/vnd.apple.mpegurl')) {
                      video.src = videoSrc;
                      video.play().catch(function(e){ console.log(e); });
                    }
                  </script>
                </body>
                </html>
            """.trimIndent()
            webView.loadDataWithBaseURL(targetUrl, hlsHtml, "text/html", "UTF-8", null)
        } else {
            // Cargar iframe embebido con referrerpolicy="no-referrer" identico a LunielAnime Web
            val iframeHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                  <style>
                    * { margin:0; padding:0; box-sizing:border-box; }
                    body, html { width:100%; height:100%; background:#000; overflow:hidden; }
                    iframe { width:100%; height:100%; border:none; }
                  </style>
                </head>
                <body>
                  <iframe src="$targetUrl" referrerpolicy="no-referrer" allowfullscreen allow="autoplay; encrypted-media"></iframe>
                </body>
                </html>
            """.trimIndent()
            webView.loadDataWithBaseURL(targetUrl, iframeHtml, "text/html", "UTF-8", null)
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        allowFileAccess = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            isPageLoading = true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isPageLoading = false
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, requestUrl: String?): Boolean {
                            if (requestUrl == null) return false

                            // Permitir libremente reproduccion HLS (.m3u8), segmentos (.ts), dominios de AnimeAV1 (animeav1, zilla, player) y CDN
                            if (requestUrl.endsWith(".m3u8", ignoreCase = true) || 
                                requestUrl.endsWith(".ts", ignoreCase = true) || 
                                requestUrl.contains("hls", ignoreCase = true) ||
                                requestUrl.contains("animeav1", ignoreCase = true) ||
                                requestUrl.contains("zilla", ignoreCase = true) ||
                                requestUrl.contains("player", ignoreCase = true) ||
                                requestUrl.contains("cdn", ignoreCase = true)) {
                                return false
                            }

                            // Bloquear esquemas de intencion no soportados por WebView (intent://, market://, etc.)
                            if (!requestUrl.startsWith("http://") && !requestUrl.startsWith("https://")) {
                                return true
                            }

                            // Permitir la carga interna y bloquear solo popups publicitaros a dominios ajenos
                            val targetUri = Uri.parse(url)
                            val newUri = Uri.parse(requestUrl)
                            if (targetUri.host != null && newUri.host != null) {
                                val targetHost = targetUri.host!!.replace("www.", "")
                                val newHost = newUri.host!!.replace("www.", "")
                                if (!newHost.contains(targetHost) && !targetHost.contains(newHost) && !url.contains(".m3u8") && !url.contains("animeav1")) {
                                    return true // Bloquear redirects emergentes
                                }
                            }
                            return false
                        }
                    }

                    webChromeClient = WebChromeClient()
                    loadContent(this, url)
                    loadedUrl = url
                }
            },
            update = { webView ->
                if (loadedUrl != url) {
                    loadContent(webView, url)
                    loadedUrl = url
                    isPageLoading = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isPageLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryCyan)
            }
        }
    }
}
