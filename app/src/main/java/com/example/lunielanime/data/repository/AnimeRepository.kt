package com.example.lunielanime.data.repository

import com.example.lunielanime.data.db.FavoriteDao
import com.example.lunielanime.data.db.FavoriteEntity
import com.example.lunielanime.data.db.ProgressDao
import com.example.lunielanime.data.db.WatchProgressEntity
import com.example.lunielanime.data.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

private val IMAGE_PROXY_BASE = "${com.example.lunielanime.data.network.RetrofitClient.BASE_URL}/api/v1/anime/image-proxy?url="

/** Convierte una URL de imagen al proxy del backend para evitar hotlinking */
fun proxiedImage(url: String?): String {
    if (url.isNullOrBlank()) return ""
    return "$IMAGE_PROXY_BASE${android.net.Uri.encode(url)}"
}

/** Convierte AnimeItemRaw en AnimeRecommendation para la UI */
fun AnimeItemRaw.toRecommendation(): AnimeRecommendation = AnimeRecommendation(
    title = title ?: "",
    url = url ?: "",
    cover = proxiedImage(image),
    type = type,
    latest_episodes = null,
    provider = source
)

/** Convierte AnimeItemRaw en AnimeSearchResult para la UI */
fun AnimeItemRaw.toSearchResult(): AnimeSearchResult = AnimeSearchResult(
    title = title ?: "",
    url = url ?: "",
    cover = proxiedImage(image),
    provider = source
)

/** Convierte AnimeItemRaw en AnimeInfo para la UI */
fun AnimeItemRaw.toAnimeInfo(): AnimeInfo = AnimeInfo(
    title = title ?: "",
    cover = proxiedImage(image),
    synopsis = description ?: "",
    status = "",
    type = type ?: "",
    genres = genres?.map { it.name } ?: emptyList(),
    episodes = (episodes ?: emptyList()).map { ep ->
        EpisodeInfo(
            title = ep.title ?: "Episodio ${ep.number?.toInt() ?: 0}",
            number = ep.number ?: 0f,
            url = ep.url ?: ""
        )
    },
    provider = source ?: ""
)

class AnimeRepository(
    private val apiService: ApiService,
    private val favoriteDao: FavoriteDao,
    private val progressDao: ProgressDao
) {
    // ── Catálogo y Buscador
    suspend fun getRecommendations(domain: String? = null): Result<List<AnimeRecommendation>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getRecommendations(domain)
            if (response.isSuccessful) {
                val items = response.body()?.data?.results ?: emptyList()
                Result.success(items.map { it.toRecommendation() })
            } else {
                Result.failure(Exception("Error al obtener recomendaciones: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchAnime(query: String, domain: String? = null, genre: String? = null): Result<List<AnimeSearchResult>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.searchAnime(query, domain, genre)
            if (response.isSuccessful) {
                val items = response.body()?.data?.results ?: emptyList()
                Result.success(items.map { it.toSearchResult() })
            } else {
                Result.failure(Exception("Error en la búsqueda: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAnimeInfo(url: String): Result<AnimeInfo> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getAnimeInfo(url)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!.toAnimeInfo())
            } else {
                Result.failure(Exception("Error al obtener info de anime: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getEpisodeLinks(url: String): Result<List<VideoServer>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getEpisodeLinks(url)
            if (response.isSuccessful && response.body() != null) {
                val d = response.body()!!.data
                // El backend puede devolver servers.sub/dub o data directamente
                val servers = mutableListOf<VideoServer>()
                d?.servers?.sub?.let { subList ->
                    servers.addAll(subList.map { it.copy(language = "sub") })
                }
                d?.servers?.dub?.let { dubList ->
                    servers.addAll(dubList.map { it.copy(language = "dub") })
                }
                if (servers.isEmpty()) {
                    d?.data?.let { servers.addAll(it) }
                }
                Result.success(servers)
            } else {
                Result.failure(Exception("Error al obtener servidores: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getGenres(): Result<List<GenreItem>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getGenres()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.data ?: emptyList())
            } else {
                Result.failure(Exception("Error al obtener géneros: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Favoritos (Local DB + Sincronización Remota)
    val favoritesFlow: Flow<List<FavoriteEntity>> = favoriteDao.getAllFlow()

    suspend fun syncFavorites(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getFavorites()
            if (response.isSuccessful && response.body() != null) {
                val remoteFavorites = response.body()!!.data.map {
                    FavoriteEntity(
                        animeUrl = it.anime_url,
                        animeTitle = it.anime_title,
                        animeCover = it.anime_cover,
                        provider = it.provider,
                        addedAt = it.added_at
                    )
                }
                favoriteDao.deleteAll()
                favoriteDao.insertAll(remoteFavorites)
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al sincronizar favoritos: ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addFavorite(animeUrl: String, title: String, cover: String?, provider: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val favorite = FavoriteEntity(
            animeUrl = animeUrl,
            animeTitle = title,
            animeCover = cover,
            provider = provider,
            addedAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).format(java.util.Date())
        )
        favoriteDao.insert(favorite)

        try {
            val response = apiService.addFavorite(FavoriteAddRequest(animeUrl, title, cover, provider))
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(Exception("Error al guardar favorito en servidor: ${response.message()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeFavorite(animeUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        favoriteDao.delete(animeUrl)
        try {
            val response = apiService.deleteFavorite(FavoriteAddRequest(animeUrl, "", null, null))
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(Exception("Error al eliminar favorito del servidor: ${response.message()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isFavorite(animeUrl: String): Boolean = withContext(Dispatchers.IO) {
        favoriteDao.isFavorite(animeUrl)
    }

    // ── Progreso / Historial (Local DB + Sincronización Remota)
    val progressFlow: Flow<List<WatchProgressEntity>> = progressDao.getAllFlow()

    suspend fun syncProgress(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getProgress()
            if (response.isSuccessful && response.body() != null) {
                val remoteProgress = response.body()!!.data.map {
                    WatchProgressEntity(
                        animeUrl = it.anime_url,
                        animeTitle = it.anime_title,
                        animeCover = it.anime_cover,
                        provider = it.provider,
                        episodeNum = it.episode_num,
                        episodeUrl = it.episode_url,
                        updatedAt = it.updated_at
                    )
                }
                progressDao.deleteAll()
                progressDao.insertAll(remoteProgress)
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al sincronizar historial: ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProgress(
        animeUrl: String,
        title: String,
        cover: String?,
        provider: String?,
        episodeNum: Float,
        episodeUrl: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val progress = WatchProgressEntity(
            animeUrl = animeUrl,
            animeTitle = title,
            animeCover = cover,
            provider = provider,
            episodeNum = episodeNum,
            episodeUrl = episodeUrl,
            updatedAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).format(java.util.Date())
        )
        progressDao.insert(progress)

        try {
            val response = apiService.updateProgress(
                ProgressAddRequest(animeUrl, title, cover, provider, episodeNum, episodeUrl)
            )
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(Exception("Error al subir progreso al servidor: ${response.message()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProgressForAnime(animeUrl: String): WatchProgressEntity? = withContext(Dispatchers.IO) {
        progressDao.getProgressForAnime(animeUrl)
    }

    // ── Perfil y Contraseña
    suspend fun updateProfile(avatar: String): Result<UserResponse> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.updateProfile(ProfileUpdateRequest(avatar))
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.user)
            } else {
                Result.failure(Exception("Error al actualizar perfil: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun changePassword(current: String, new: String, confirm: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.changePassword(PasswordRequest(current, new, confirm))
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al cambiar contraseña: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
