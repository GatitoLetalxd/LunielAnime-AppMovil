package com.example.lunielanime.download

import com.example.lunielanime.data.network.VideoServer

object DownloadServerResolver {

    /**
     * Elige el mejor servidor de descarga descartando los servidores que hayan fallado anteriormente
     * y priorizando el idioma seleccionado (SUB o DUB). Si no hay DUB disponible, se usa SUB.
     * Prioridad de servidor: MP4Upload > YourUpload > Pixeldrain > Direct MP4 > Otros
     */
    fun selectBestServer(
        servers: List<VideoServer>,
        preferredLanguage: String = "sub",
        failedServers: List<String> = emptyList()
    ): VideoServer? {
        val notFailed = servers.filterNot { server ->
            failedServers.any { failed -> 
                server.server.equals(failed, ignoreCase = true) || 
                server.url.equals(failed, ignoreCase = true) 
            }
        }

        if (notFailed.isEmpty()) return null

        // Filtrar por idioma preferido (sub o dub). Si no hay servidores en ese idioma, usar todos
        val langMatched = notFailed.filter { 
            it.language != null && it.language.equals(preferredLanguage, ignoreCase = true)
        }
        val candidates = if (langMatched.isNotEmpty()) langMatched else notFailed

        // 1. MP4Upload
        candidates.find { it.server.lowercase().contains("mp4upload") }?.let { return it }

        // 2. YourUpload
        candidates.find { it.server.lowercase().contains("yourupload") }?.let { return it }

        // 3. Pixeldrain / pdrain
        candidates.find { it.server.lowercase().contains("pdrain") || it.server.lowercase().contains("pixeldrain") }?.let { return it }

        // 4. Servidores con URL terminada o que contiene .mp4
        candidates.find { it.url.lowercase().contains(".mp4") }?.let { return it }

        // 5. Mega / Streamtape / Filemoon / Otros servidores MP4 directos
        candidates.find { 
            it.server.lowercase().contains("mega") || 
            it.server.lowercase().contains("stape") || 
            it.server.lowercase().contains("filemoon")
        }?.let { return it }

        // 6. Retornar el primer servidor candidato disponible
        return candidates.firstOrNull()
    }
}
