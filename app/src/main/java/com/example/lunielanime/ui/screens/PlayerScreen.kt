package com.example.lunielanime.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.Toast
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.lunielanime.data.db.DownloadEntity
import com.example.lunielanime.ui.theme.*
import com.example.lunielanime.ui.viewmodel.DownloadViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    videoUrl: String,
    downloadViewModel: DownloadViewModel,
    onPlaybackEnded: () -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val window = activity?.window

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var isLoading by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var currentVideoUrl by remember { mutableStateOf(videoUrl) }

    // Sincronizar fullscreen con rotación física del dispositivo
    LaunchedEffect(isLandscape) {
        isFullscreen = isLandscape
    }

    // Inicializar ExoPlayer (se recuerda para evitar recreación innecesaria)
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    // Actualizar la fuente del video cuando cambie la URL activa
    LaunchedEffect(currentVideoUrl) {
        val videoUri = if (currentVideoUrl.startsWith("http://") || currentVideoUrl.startsWith("https://") || currentVideoUrl.startsWith("content://") || currentVideoUrl.startsWith("file://")) {
            Uri.parse(currentVideoUrl)
        } else {
            Uri.fromFile(java.io.File(currentVideoUrl))
        }
        val mediaItem = MediaItem.Builder()
            .setUri(videoUri)
            .apply {
                if (currentVideoUrl.contains(".m3u8")) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                } else {
                    setMimeType(MimeTypes.VIDEO_MP4)
                }
            }
            .build()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Configurar listener para estados y carga
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isLoading = (playbackState == Player.STATE_BUFFERING)
                if (playbackState == Player.STATE_ENDED) {
                    onPlaybackEnded()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // Ocultar/mostrar system UI basado en fullscreen y rotación
    LaunchedEffect(isFullscreen) {
        window?.let { win ->
            val controller = WindowCompat.getInsetsController(win, win.decorView)
            if (isFullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Mantener la pantalla encendida y restaurar insets al salir
    DisposableEffect(Unit) {
        activity?.apply {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.apply {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window?.let { win ->
                    val controller = WindowCompat.getInsetsController(win, win.decorView)
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            exoPlayer.release()
        }
    }

    // Obtener descargas de la base de datos local
    val downloads by downloadViewModel.downloads.collectAsState()
    val completedDownloads = remember(downloads) {
        downloads.filter { it.status == "COMPLETED" && it.localFilePath != null }
    }

    val currentDownload = completedDownloads.find { it.localFilePath == currentVideoUrl }
    val currentIndex = completedDownloads.indexOfFirst { it.localFilePath == currentVideoUrl }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (isFullscreen) {
            // VISTA PANTALLA COMPLETA
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        DoubleTapPlayerView(ctx, exoPlayer).apply {
                            player = exoPlayer
                            useController = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isLoading) {
                    CircularProgressIndicator(color = PrimaryCyan)
                }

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
        } else {
            // VISTA NORMAL EMBEBIDA (IGUAL AL REPRODUCTOR ONLINE)
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Reproductor Local", fontWeight = FontWeight.Bold, color = Color.White) },
                        navigationIcon = {
                            IconButton(onClick = onBackClick) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Color.White)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
                    )
                },
                containerColor = BackgroundDark
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Video player a la parte superior (16:9 ratio)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                DoubleTapPlayerView(ctx, exoPlayer).apply {
                                    player = exoPlayer
                                    useController = true
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isLoading) {
                            CircularProgressIndicator(color = PrimaryCyan)
                        }
                    }

                    // Controles debajo del reproductor
                    LocalPlayerControls(
                        currentTitle = currentDownload?.let { "${it.animeTitle} - ${it.episodeTitle}" } ?: "Archivo Local",
                        onPrevClick = {
                            if (currentIndex > 0) {
                                completedDownloads[currentIndex - 1].localFilePath?.let {
                                    currentVideoUrl = it
                                }
                            }
                        },
                        onNextClick = {
                            if (currentIndex >= 0 && currentIndex < completedDownloads.size - 1) {
                                completedDownloads[currentIndex + 1].localFilePath?.let {
                                    currentVideoUrl = it
                                }
                            }
                        },
                        hasPrev = currentIndex > 0,
                        hasNext = currentIndex >= 0 && currentIndex < completedDownloads.size - 1,
                        onFullscreenClick = { isFullscreen = true }
                    )

                    // Lista de otros episodios descargados
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Episodios Descargados",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        if (completedDownloads.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No hay otros episodios descargados.", color = Color.Gray)
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(completedDownloads) { dl ->
                                    LocalEpisodeRowItem(
                                        download = dl,
                                        isActive = dl.localFilePath == currentVideoUrl,
                                        onClick = {
                                            dl.localFilePath?.let {
                                                currentVideoUrl = it
                                            }
                                        }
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

@Composable
fun LocalPlayerControls(
    currentTitle: String,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    hasPrev: Boolean,
    hasNext: Boolean,
    onFullscreenClick: () -> Unit
) {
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
                enabled = hasPrev,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = Color.White,
                    disabledContentColor = Color.Gray
                )
            ) {
                Icon(imageVector = Icons.Default.SkipPrevious, contentDescription = "Episodio Anterior")
            }

            Text(
                text = currentTitle,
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
                enabled = hasNext,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = Color.White,
                    disabledContentColor = Color.Gray
                )
            ) {
                Icon(imageVector = Icons.Default.SkipNext, contentDescription = "Siguiente Episodio")
            }
        }
    }
}

@Composable
fun LocalEpisodeRowItem(
    download: DownloadEntity,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val bgCol = if (isActive) PrimaryCyan.copy(alpha = 0.1f) else SurfaceDark
    val borderCol = if (isActive) PrimaryCyan else Color.Transparent

    Card(
        colors = CardDefaults.cardColors(containerColor = bgCol),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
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
                    text = download.animeTitle,
                    color = if (isActive) PrimaryCyan else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = download.episodeTitle,
                    color = if (isActive) PrimaryCyan.copy(alpha = 0.8f) else TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Reproducir",
                tint = if (isActive) PrimaryCyan else Color.Gray,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

private class DoubleTapPlayerView(
    context: android.content.Context,
    private val exoPlayer: androidx.media3.exoplayer.ExoPlayer
) : androidx.media3.ui.PlayerView(context) {

    private val gestureDetector = android.view.GestureDetector(context, object : android.view.GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
            val viewWidth = width
            if (viewWidth <= 0) return false
            val x = e.x
            if (x < viewWidth / 2) {
                val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                exoPlayer.seekTo(newPos)
                android.widget.Toast.makeText(context, "-10 seg", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                val duration = exoPlayer.duration
                val newPos = if (duration > 0) {
                    (exoPlayer.currentPosition + 10000).coerceAtMost(duration)
                } else {
                    exoPlayer.currentPosition + 10000
                }
                exoPlayer.seekTo(newPos)
                android.widget.Toast.makeText(context, "+10 seg", android.widget.Toast.LENGTH_SHORT).show()
            }
            return true
        }
    })

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.onTouchEvent(event)
    }
}
