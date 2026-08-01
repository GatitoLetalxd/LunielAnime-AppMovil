package com.example.lunielanime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lunielanime.data.db.DownloadEntity
import com.example.lunielanime.ui.theme.*
import com.example.lunielanime.ui.viewmodel.AnimeViewModel
import com.example.lunielanime.ui.viewmodel.DownloadViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    downloadViewModel: DownloadViewModel,
    animeViewModel: AnimeViewModel,
    onPlayLocalFile: (String) -> Unit
) {
    val downloads by downloadViewModel.downloads.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis Descargas", fontWeight = FontWeight.Bold, color = Color.White) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        },
        containerColor = BackgroundDark
    ) { innerPadding ->
        if (downloads.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tienes descargas iniciadas",
                    color = Color.Gray,
                    fontSize = 16.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = innerPadding,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(downloads) { download ->
                    DownloadRowItem(
                        download = download,
                        onPlayClick = {
                            download.localFilePath?.let { onPlayLocalFile(it) }
                        },
                        onRetryClick = {
                            downloadViewModel.retryDownloadWithSecondaryServer(download, animeViewModel)
                        },
                        onDeleteClick = {
                            downloadViewModel.deleteDownload(download)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadRowItem(
    download: DownloadEntity,
    onPlayClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = download.animeTitle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${download.episodeTitle}${if (download.lastServer != null) " • ${download.lastServer}" else ""}",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (download.status == "COMPLETED") {
                        IconButton(
                            onClick = onPlayClick,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = PrimaryCyan)
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Reproducir")
                        }
                    } else if (download.status == "FAILED") {
                        IconButton(
                            onClick = onRetryClick,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = PrimaryCyan)
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reintentar con otro servidor")
                        }
                    }

                    IconButton(
                        onClick = onDeleteClick,
                        colors = IconButtonDefaults.iconButtonColors(contentColor = TertiaryAccent)
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Eliminar")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (download.status) {
                "DOWNLOADING" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (download.progress >= 0) {
                            LinearProgressIndicator(
                                progress = { download.progress / 100f },
                                color = PrimaryCyan,
                                trackColor = BorderColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .background(Color.Transparent, shape = RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "${download.progress}%",
                                color = PrimaryCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            val mb = -download.progress - 1
                            LinearProgressIndicator(
                                color = PrimaryCyan,
                                trackColor = BorderColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .background(Color.Transparent, shape = RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Descargando (${mb} MB)",
                                color = PrimaryCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                "PENDING" -> {
                    Text(
                        text = "En cola de espera...",
                        color = Color.Yellow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                "FAILED" -> {
                    Column {
                        Text(
                            text = "Fallo la descarga con ${download.lastServer ?: "el servidor"}",
                            color = TertiaryAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Toca el icono de recarga para reintentar con un servidor secundario",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }
                "COMPLETED" -> {
                    Column {
                        Text(
                            text = "Disponible sin conexión",
                            color = Color.Green,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Guardado en: Almacenamiento/Download/LunielAnime/${download.animeTitle}/",
                            color = Color.Gray,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
