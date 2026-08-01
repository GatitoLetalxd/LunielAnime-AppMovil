package com.example.lunielanime.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PlayArrow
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
import com.example.lunielanime.data.network.EpisodeInfo
import com.example.lunielanime.data.network.VideoServer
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

    var rangeStart by remember { mutableStateOf("") }
    var rangeEnd by remember { mutableStateOf("") }

    // Estados del reproductor integrado
    var activeEpisode by remember { mutableStateOf<EpisodeInfo?>(null) }
    var serversList by remember { mutableStateOf<List<VideoServer>>(emptyList()) }
    var isLoadingServers by remember { mutableStateOf(false) }
    var selectedServer by remember { mutableStateOf<VideoServer?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // Sincronizar el estado fullscreen con la rotación física del dispositivo
    LaunchedEffect(isLandscape, activeEpisode) {
        isFullscreen = isLandscape && activeEpisode != null
    }

    // Manejar el cambio de orientación e insets de pantalla completa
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

    // Limpieza al salir de la pantalla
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

    val loadEpisodeStream: (EpisodeInfo) -> Unit = { episode ->
        activeEpisode = episode
        isLoadingServers = true
        selectedServer = null
        serversList = emptyList()

        // Guardar progreso en el historial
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
                    selectedServer = servers.find { it.server.lowercase().contains("hls") && it.language == "sub" }
                        ?: servers.find { it.server.lowercase().contains("hls") && it.language == "dub" }
                        ?: servers.find { it.server.lowercase().contains("hls") }
                        ?: servers.find { it.server.lowercase() == "yourupload" }
                        ?: servers.find { it.server.lowercase() == "pdrain" }
                        ?: servers.firstOrNull()
                }
                .onFailure {
                    Toast.makeText(context, "Error al cargar servidores: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            isLoadingServers = false
        }
    }

    fun downloadEpisode(episode: EpisodeInfo, info: com.example.lunielanime.data.network.AnimeInfo) {
        scope.launch {
            Toast.makeText(context, "Buscando enlace para ${episode.title}...", Toast.LENGTH_SHORT).show()
            animeViewModel.getEpisodeLinks(episode.url)
                .onSuccess { servers ->
                    val preferred = servers.find { it.server.lowercase() == "yourupload" }
                        ?: servers.find { it.server.lowercase() == "pdrain" }
                        ?: servers.firstOrNull()

                    if (preferred != null) {
                        downloadViewModel.startDownload(
                            episodeUrl = episode.url,
                            animeTitle = info.title,
                            episodeTitle = episode.title,
                            animeUrl = animeUrl,
                            streamUrl = preferred.url
                        )
                        Toast.makeText(context, "Descarga iniciada: ${episode.title}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Servidores no disponibles para descarga", Toast.LENGTH_SHORT).show()
                    }
                }
                .onFailure {
                    Toast.makeText(context, "Error al obtener servidores: ${it.message}", Toast.LENGTH_SHORT).show()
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
                        // Contenido principal: se dibuja normal si NO estamos en fullscreen
                        if (!isFullscreen) {
                            Column(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                // Espacio reservado para el video arriba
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

                                // Lista de detalles y capítulos
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    if (activeEpisode == null) {
                                        // Banner y Portada original (solo si no se está reproduciendo)
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(260.dp)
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
                                                                startY = 100f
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
                                                fontSize = 24.sp,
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
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .border(1.dp, PrimaryCyan, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                                Text(
                                                    text = info.status,
                                                    color = Color.Green,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .border(1.dp, Color.Green, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                                Text(
                                                    text = info.provider,
                                                    color = SecondaryBlue,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .border(1.dp, SecondaryBlue, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            Text(
                                                text = info.synopsis,
                                                color = TextSecondary,
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp
                                            )

                                            Spacer(modifier = Modifier.height(20.dp))

                                            Text(
                                                text = "Episodios",
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(bottom = 12.dp)
                                            )
                                        }
                                    }

                                    // Selector por Lotes (Batch Descarga)
                                    if (info.episodes.isNotEmpty()) {
                                        item {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(SurfaceDark)
                                                    .padding(12.dp)
                                            ) {
                                                Text(
                                                    text = "Descargar Lote",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = rangeStart,
                                                        onValueChange = { rangeStart = it },
                                                        placeholder = { Text("Desde", color = TextSecondary, fontSize = 12.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(8.dp),
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = AccentRed,
                                                            unfocusedBorderColor = BorderColor,
                                                            focusedTextColor = Color.White,
                                                            unfocusedTextColor = Color.White,
                                                            focusedContainerColor = SurfaceDarkVariant,
                                                            unfocusedContainerColor = SurfaceDarkVariant
                                                        ),
                                                        modifier = Modifier.weight(1f).height(50.dp)
                                                    )
                                                    OutlinedTextField(
                                                        value = rangeEnd,
                                                        onValueChange = { rangeEnd = it },
                                                        placeholder = { Text("Hasta", color = TextSecondary, fontSize = 12.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(8.dp),
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = AccentRed,
                                                            unfocusedBorderColor = BorderColor,
                                                            focusedTextColor = Color.White,
                                                            unfocusedTextColor = Color.White,
                                                            focusedContainerColor = SurfaceDarkVariant,
                                                            unfocusedContainerColor = SurfaceDarkVariant
                                                        ),
                                                        modifier = Modifier.weight(1f).height(50.dp)
                                                    )
                                                    Button(
                                                        onClick = {
                                                            val startVal = rangeStart.toIntOrNull()
                                                            val endVal = rangeEnd.toIntOrNull()
                                                            if (startVal != null && endVal != null && startVal <= endVal) {
                                                                val episodesToDownload = info.episodes.filter { ep ->
                                                                    val num = ep.number.toInt()
                                                                    num in startVal..endVal
                                                                }
                                                                if (episodesToDownload.isNotEmpty()) {
                                                                    Toast.makeText(context, "Encolando ${episodesToDownload.size} descargas...", Toast.LENGTH_SHORT).show()
                                                                    episodesToDownload.forEach { ep ->
                                                                        downloadEpisode(ep, info)
                                                                    }
                                                                } else {
                                                                    Toast.makeText(context, "No hay episodios en ese rango", Toast.LENGTH_SHORT).show()
                                                                }
                                                            } else {
                                                                Toast.makeText(context, "Rango inválido", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.height(42.dp)
                                                    ) {
                                                        Text("Descargar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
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
                                            EpisodeRowItem(
                                                episode = episode,
                                                onClick = {
                                                    loadEpisodeStream(episode)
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

                        // El Reproductor de Video (único nodo en la composición)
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
            .padding(12.dp)
    ) {
        // Fila de navegación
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

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Servidor de Streaming:",
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Lista de chips de Servidores
        if (serversList.isEmpty()) {
            Text(
                text = "Buscando enlaces...",
                color = Color.Gray,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(serversList) { server ->
                    val isSelected = selectedServer?.url == server.url
                    val borderCol = if (isSelected) PrimaryCyan else BorderColor
                    val bgCol = if (isSelected) PrimaryCyan.copy(alpha = 0.15f) else SurfaceDarkVariant
                    val textCol = if (isSelected) PrimaryCyan else Color.White

                    val label = when (server.language) {
                        "sub" -> "${server.server.uppercase()} (SUB)"
                        "dub" -> "${server.server.uppercase()} (DUB)"
                        else -> server.server.uppercase()
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bgCol)
                            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .clickable { onServerSelected(server) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = textCol,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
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
                        databaseEnabled = true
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
                            if (requestUrl != null && (requestUrl.startsWith("http") || requestUrl.startsWith("https"))) {
                                val targetUri = Uri.parse(url)
                                val newUri = Uri.parse(requestUrl)
                                if (newUri.host != targetUri.host) {
                                    return true // Bloquear redirects no deseados
                                }
                            }
                            return false
                        }
                    }

                    webChromeClient = WebChromeClient()
                    loadUrl(url)
                    loadedUrl = url
                }
            },
            update = { webView ->
                if (loadedUrl != url) {
                    webView.loadUrl(url)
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

@Composable
fun EpisodeRowItem(
    episode: EpisodeInfo,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Presiona para reproducir en el reproductor superior",
                    color = Color.Gray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Descargar",
                        tint = AccentRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Reproducir",
                    tint = PrimaryCyan,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
