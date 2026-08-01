package com.example.lunielanime.download

import com.example.lunielanime.data.network.VideoServer

object DownloadServerResolver {

    /**
     * Elige el mejor servidor de descarga descartando los servidores que hayan fallado anteriormente.
     * Prioridad: MP4Upload > YourUpload > Pixeldrain > Direct MP4 > Otros
     */
    fun selectBestServer(
        servers: List<VideoServer>,
        failedServers: List<String> = emptyList()
    ): VideoServer? {
        val available = servers.filterNot { server ->
            failedServers.any { failed -> 
                server.server.equals(failed, ignoreCase = true) || 
                server.url.equals(failed, ignoreCase = true) 
            }
        }

        if (available.isEmpty()) return null

        // 1. MP4Upload
        available.find { it.server.lowercase().contains("mp4upload") }?.let { return it }

        // 2. YourUpload
        available.find { it.server.lowercase().contains("yourupload") }?.let { return it }

        // 3. Pixeldrain / pdrain
        available.find { it.server.lowercase().contains("pdrain") || it.server.lowercase().contains("pixeldrain") }?.let { return it }

        // 4. Servidores con URL terminada o que contiene .mp4
        available.find { it.url.lowercase().contains(".mp4") }?.let { return it }

        // 5. Mega / Streamtape / Filemoon / Otros servidores MP4 directos
        available.find { 
            it.server.lowercase().contains("mega") || 
            it.server.lowercase().contains("stape") || 
            it.server.lowercase().contains("filemoon")
        }?.let { return it }

        // 6. Retornar el primer servidor disponible
        return available.firstOrNull()
    }
}
