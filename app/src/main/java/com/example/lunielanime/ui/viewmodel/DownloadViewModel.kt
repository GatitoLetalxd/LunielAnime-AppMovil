package com.example.lunielanime.ui.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.lunielanime.data.db.AppDatabase
import com.example.lunielanime.data.db.DownloadEntity
import com.example.lunielanime.download.DownloadServerResolver
import com.example.lunielanime.download.DownloadWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class DownloadViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val downloadDao = db.downloadDao()
    private val workManager = WorkManager.getInstance(application)

    val downloads: StateFlow<List<DownloadEntity>> = downloadDao.getAllFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    suspend fun getExistingDownload(episodeUrl: String): DownloadEntity? {
        return downloadDao.getDownload(episodeUrl)
    }

    fun startDownload(
        episodeUrl: String,
        animeTitle: String,
        episodeTitle: String,
        animeUrl: String,
        streamUrl: String,
        serverName: String = "MP4"
    ) {
        viewModelScope.launch {
            val existing = downloadDao.getDownload(episodeUrl)
            val failedServers = existing?.failedServers

            val download = DownloadEntity(
                episodeUrl = episodeUrl,
                animeTitle = animeTitle,
                episodeTitle = episodeTitle,
                animeUrl = animeUrl,
                localFilePath = null,
                progress = 0,
                status = "PENDING",
                lastServer = serverName,
                failedServers = failedServers
            )
            downloadDao.insert(download)

            val inputData = Data.Builder()
                .putString("episodeUrl", episodeUrl)
                .putString("streamUrl", streamUrl)
                .putString("animeTitle", animeTitle)
                .putString("episodeTitle", episodeTitle)
                .putString("serverName", serverName)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(inputData)
                .build()

            workManager.enqueue(workRequest)
        }
    }

    fun retryDownloadWithSecondaryServer(
        download: DownloadEntity,
        animeViewModel: AnimeViewModel
    ) {
        viewModelScope.launch {
            Toast.makeText(getApplication(), "Buscando servidor secundario para reintentar...", Toast.LENGTH_SHORT).show()
            animeViewModel.getEpisodeLinks(download.episodeUrl)
                .onSuccess { servers ->
                    val failedList = download.failedServers?.split(",")?.map { it.trim() } ?: emptyList()
                    val secondaryServer = DownloadServerResolver.selectBestServer(servers, preferredLanguage = "sub", failedServers = failedList)

                    if (secondaryServer != null) {
                        Toast.makeText(
                            getApplication(),
                            "Reintentando con servidor: ${secondaryServer.server}",
                            Toast.LENGTH_SHORT
                        ).show()

                        startDownload(
                            episodeUrl = download.episodeUrl,
                            animeTitle = download.animeTitle,
                            episodeTitle = download.episodeTitle,
                            animeUrl = download.animeUrl,
                            streamUrl = secondaryServer.url,
                            serverName = secondaryServer.server
                        )
                    } else {
                        Toast.makeText(
                            getApplication(),
                            "No se encontraron más servidores alternativos para este episodio",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                .onFailure {
                    Toast.makeText(getApplication(), "Error al obtener servidores: ${it.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    fun deleteDownload(download: DownloadEntity) {
        viewModelScope.launch {
            downloadDao.delete(download.episodeUrl)
            // Borrar el archivo si es una URI de archivo local o ruta fisica
            download.localFilePath?.let { path ->
                try {
                    if (path.startsWith("/")) {
                        val file = File(path)
                        if (file.exists()) {
                            file.delete()
                        }
                    } else if (path.startsWith("content://")) {
                        try {
                            getApplication<Application>().contentResolver.delete(android.net.Uri.parse(path), null, null)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
