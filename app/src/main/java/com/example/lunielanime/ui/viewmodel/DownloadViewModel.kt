package com.example.lunielanime.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.lunielanime.data.db.AppDatabase
import com.example.lunielanime.data.db.DownloadEntity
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

    fun startDownload(
        episodeUrl: String,
        animeTitle: String,
        episodeTitle: String,
        animeUrl: String,
        streamUrl: String
    ) {
        viewModelScope.launch {
            val download = DownloadEntity(
                episodeUrl = episodeUrl,
                animeTitle = animeTitle,
                episodeTitle = episodeTitle,
                animeUrl = animeUrl,
                localFilePath = null,
                progress = 0,
                status = "PENDING"
            )
            downloadDao.insert(download)

            val inputData = Data.Builder()
                .putString("episodeUrl", episodeUrl)
                .putString("streamUrl", streamUrl)
                .putString("animeTitle", animeTitle)
                .putString("episodeTitle", episodeTitle)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(inputData)
                .build()

            workManager.enqueue(workRequest)
        }
    }

    fun deleteDownload(download: DownloadEntity) {
        viewModelScope.launch {
            downloadDao.delete(download.episodeUrl)
            // Borrar el archivo del disco del dispositivo móvil
            download.localFilePath?.let { path ->
                try {
                    val file = File(path)
                    if (file.exists()) {
                        file.delete()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
