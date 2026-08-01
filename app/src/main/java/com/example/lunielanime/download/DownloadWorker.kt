package com.example.lunielanime.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.lunielanime.data.db.AppDatabase
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class DownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val downloadDao = AppDatabase.getInstance(context).downloadDao()

    override suspend fun doWork(): Result {
        val episodeUrl = inputData.getString("episodeUrl") ?: return Result.failure()
        val streamUrl = inputData.getString("streamUrl") ?: return Result.failure()
        val animeTitle = inputData.getString("animeTitle") ?: "Anime"
        val episodeTitle = inputData.getString("episodeTitle") ?: "Episodio"

        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = episodeUrl.hashCode()

        createNotificationChannel(notificationManager)

        downloadDao.updateProgress(episodeUrl, 0, "DOWNLOADING")

        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Descargando $animeTitle")
            .setContentText(episodeTitle)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, 0, false)

        try {
            val foregroundInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ForegroundInfo(notificationId, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                ForegroundInfo(notificationId, builder.build())
            }
            setForeground(foregroundInfo)
        } catch (e: Exception) {
            // Log setting foreground info error (non-fatal on older Android versions or some environments)
            Log.w("DownloadWorker", "No se pudo establecer como servicio en primer plano: ${e.message}")
        }

        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(180, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(180, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            val encodedEpisodeUrl = java.net.URLEncoder.encode(episodeUrl, "UTF-8")
            val downloadUrl = "${com.example.lunielanime.data.network.RetrofitClient.BASE_URL}/api/v1/anime/stream-download?url=$encodedEpisodeUrl"

            val request = Request.Builder()
                .url(downloadUrl)
                .header("x-api-key", com.example.lunielanime.data.network.RetrofitClient.API_KEY)
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                downloadDao.updateProgress(episodeUrl, 0, "FAILED")
                return Result.failure()
            }

            val body = response.body ?: throw Exception("Cuerpo de respuesta nulo")
            val contentLength = body.contentLength()

            val dir = applicationContext.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                ?: File(applicationContext.filesDir, "downloads")
            if (!dir.exists()) dir.mkdirs()

            val fileName = "${episodeUrl.hashCode()}.mp4"
            val file = File(dir, fileName)

            val buffer = ByteArray(8192)
            var bytesRead: Long = 0
            var lastUpdate = 0L

            body.byteStream().use { input ->
                FileOutputStream(file).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesRead += read

                        if (System.currentTimeMillis() - lastUpdate > 1000) {
                            lastUpdate = System.currentTimeMillis()
                            if (contentLength > 0) {
                                val progress = ((bytesRead * 100) / contentLength).toInt()
                                downloadDao.updateProgress(episodeUrl, progress, "DOWNLOADING")
                                builder.setProgress(100, progress, false)
                            } else {
                                val mb = (bytesRead / (1024 * 1024)).toInt()
                                val progress = -mb - 1
                                downloadDao.updateProgress(episodeUrl, progress, "DOWNLOADING")
                                builder.setProgress(0, 0, true)
                                builder.setContentText("$episodeTitle (${mb} MB)")
                            }
                            notificationManager.notify(notificationId, builder.build())
                        }
                    }
                }
            }

            downloadDao.updateFilePath(episodeUrl, file.absolutePath, "COMPLETED")
            
            val completedNotification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setContentTitle("Descarga completada")
                .setContentText("$animeTitle - $episodeTitle")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .build()
            notificationManager.notify(notificationId, completedNotification)

            return Result.success()

        } catch (e: Exception) {
            Log.e("DownloadWorker", "Error al descargar: ${e.message}")
            downloadDao.updateProgress(episodeUrl, 0, "FAILED")
            
            val failedNotification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setContentTitle("Error al descargar")
                .setContentText("$animeTitle - $episodeTitle")
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .build()
            notificationManager.notify(notificationId, failedNotification)
            
            return Result.failure()
        }
    }

    private fun createNotificationChannel(notificationManager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Descargas de Anime",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "downloads_channel"
    }
}
