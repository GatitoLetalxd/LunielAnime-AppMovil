package com.example.lunielanime.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.lunielanime.data.db.AppDatabase
import com.example.lunielanime.data.network.RetrofitClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URLEncoder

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
        val serverName = inputData.getString("serverName") ?: "Servidor"

        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = episodeUrl.hashCode()

        createNotificationChannel(notificationManager)

        downloadDao.updateProgress(episodeUrl, 0, "DOWNLOADING")

        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Descargando $animeTitle")
            .setContentText("$episodeTitle ($serverName)")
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
            Log.w("DownloadWorker", "No se pudo establecer Foreground Service: ${e.message}")
        }

        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(180, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(180, java.util.concurrent.TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            // Intentar descargar desde streamUrl directa si es MP4/servidor directo, o usar proxy del servidor si falla
            var response = tryFetchUrl(client, streamUrl)
            if (response == null || !response.isSuccessful) {
                Log.d("DownloadWorker", "Fallo descarga directa desde streamUrl. Intentando proxy stream-download...")
                val encodedUrl = URLEncoder.encode(episodeUrl, "UTF-8")
                val proxyUrl = "${RetrofitClient.BASE_URL}/api/v1/anime/stream-download?url=$encodedUrl"
                response = tryFetchUrl(client, proxyUrl)
            }

            if (response == null || !response.isSuccessful) {
                downloadDao.markFailedWithServer(episodeUrl, "FAILED", serverName)
                showFailedNotification(notificationManager, notificationId, animeTitle, episodeTitle)
                return Result.failure()
            }

            val body = response.body ?: throw Exception("Cuerpo de respuesta vacio")
            val contentLength = body.contentLength()

            val safeAnime = sanitizeFileName(animeTitle)
            val safeEpisode = sanitizeFileName(episodeTitle)
            val fileName = "$safeAnime - $safeEpisode.mp4"

            var finalPath = ""
            var outputStream: OutputStream? = null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/LunielAnime/$safeAnime"
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                }

                val resolver = applicationContext.contentResolver
                val uri: Uri? = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    outputStream = resolver.openOutputStream(uri)
                    finalPath = uri.toString()
                } else {
                    throw Exception("No se pudo crear entrada en MediaStore")
                }
            } else {
                val publicDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "LunielAnime/$safeAnime"
                )
                if (!publicDir.exists()) publicDir.mkdirs()

                val file = File(publicDir, fileName)
                finalPath = file.absolutePath
                outputStream = FileOutputStream(file)
            }

            val buffer = ByteArray(8192)
            var bytesRead: Long = 0
            var lastUpdate = 0L

            body.byteStream().use { input ->
                outputStream.use { output ->
                    if (output == null) throw Exception("No se pudo abrir el stream de salida")
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesRead += read

                        val now = System.currentTimeMillis()
                        if (now - lastUpdate > 1000) {
                            lastUpdate = now
                            if (contentLength > 0) {
                                val progress = ((bytesRead * 100) / contentLength).toInt()
                                downloadDao.updateProgress(episodeUrl, progress, "DOWNLOADING")
                                builder.setProgress(100, progress, false)
                                builder.setContentText("$episodeTitle ($progress%)")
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

            // Escanear archivo en Android para actualizar Galeria/Archivos
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && finalPath.startsWith("/")) {
                MediaScannerConnection.scanFile(
                    applicationContext,
                    arrayOf(finalPath),
                    arrayOf("video/mp4"),
                    null
                )
            }

            downloadDao.updateFilePath(episodeUrl, finalPath, "COMPLETED")

            val completedNotification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setContentTitle("Descarga completada")
                .setContentText("$animeTitle - $episodeTitle")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setAutoCancel(true)
                .build()
            notificationManager.notify(notificationId, completedNotification)

            return Result.success()

        } catch (e: Exception) {
            Log.e("DownloadWorker", "Error al descargar $episodeTitle: ${e.message}")
            downloadDao.markFailedWithServer(episodeUrl, "FAILED", serverName)
            showFailedNotification(notificationManager, notificationId, animeTitle, episodeTitle)
            return Result.failure()
        }
    }

    private fun tryFetchUrl(client: OkHttpClient, url: String): okhttp3.Response? {
        return try {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")

            if (url.contains(RetrofitClient.BASE_URL)) {
                reqBuilder.header("x-api-key", RetrofitClient.API_KEY)
            }

            client.newCall(reqBuilder.build()).execute()
        } catch (e: Exception) {
            null
        }
    }

    private fun showFailedNotification(
        notificationManager: NotificationManager,
        notificationId: Int,
        animeTitle: String,
        episodeTitle: String
    ) {
        val failedNotification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Error al descargar")
            .setContentText("$animeTitle - $episodeTitle (Presiona para reintentar)")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notificationId, failedNotification)
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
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
