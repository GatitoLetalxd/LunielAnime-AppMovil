package com.example.lunielanime.data.network

import retrofit2.Response
import retrofit2.http.*

// ─── MODELOS DE DATOS ────────────────────────────────────────────────────────

data class UserResponse(
    val id: String,
    val username: String,
    val email: String,
    val role: String,
    val avatar: String?,
    val expires_at: String?,
    val is_banned: Boolean? = false,
    val created_at: String? = null,
    val last_seen: String? = null
)

data class AuthResponse(
    val success: Boolean,
    val accessToken: String?,
    val user: UserResponse?,
    val message: String?
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class GenericResponse(
    val success: Boolean,
    val message: String?
)

data class PasswordRequest(
    val currentPassword: String,
    val newPassword: String,
    val confirmPassword: String
)

data class ProfileUpdateRequest(
    val avatar: String
)

data class ProfileUpdateResponse(
    val success: Boolean,
    val user: UserResponse
)

// ─── MODELOS DE ANIME (la API envuelve en { success, data: { results: [] } }) ──

data class AnimeItemRaw(
    val title: String?,
    val url: String?,
    val image: String?,
    val type: String?,
    val year: String?,
    val source: String?,
    val description: String?,
    val genres: List<GenreItem>?,
    val episodes: List<EpisodeRaw>?
)

data class EpisodeRaw(
    val title: String?,
    val number: Float?,
    val url: String?
)

data class AnimeResultsWrapper(
    val results: List<AnimeItemRaw>?
)

data class AnimeApiResponse(
    val success: Boolean?,
    val data: AnimeResultsWrapper?
)

data class AnimeInfoApiResponse(
    val success: Boolean?,
    val data: AnimeItemRaw?
)

// Modelos de presentación (para los ViewModels y pantallas)
data class AnimeRecommendation(
    val title: String,
    val url: String,
    val cover: String,
    val type: String?,
    val latest_episodes: List<String>?,
    val provider: String?
)

data class AnimeSearchResult(
    val title: String,
    val url: String,
    val cover: String,
    val provider: String?
)

data class EpisodeInfo(
    val title: String,
    val number: Float,
    val url: String
)

data class AnimeInfo(
    val title: String,
    val cover: String,
    val synopsis: String,
    val status: String,
    val type: String,
    val genres: List<String>,
    val episodes: List<EpisodeInfo>,
    val provider: String
)

// ─── MODELO SERVIDORES DE EPISODIO ────────────────────────────────────────────

data class VideoServer(
    val server: String,
    val url: String,
    val originalUrl: String?,
    val language: String? = null
)

data class ServersData(
    val sub: List<VideoServer>?,
    val dub: List<VideoServer>?
)

data class EpisodeLinksData(
    val servers: ServersData?,
    val data: List<VideoServer>?
)

data class EpisodeLinksApiResponse(
    val success: Boolean?,
    val data: EpisodeLinksData?
)

// ─── MODELOS DE GÉNEROS ───────────────────────────────────────────────────────

data class GenreItem(
    val name: String,
    val slug: String
)

data class GenresApiResponse(
    val success: Boolean?,
    val data: List<GenreItem>?
)

// ─── MODELOS FAVORITOS ────────────────────────────────────────────────────────

data class FavoriteItem(
    val id: String?,
    val anime_url: String,
    val anime_title: String,
    val anime_cover: String?,
    val provider: String?,
    val added_at: String?
)

data class FavoriteListResponse(
    val success: Boolean,
    val data: List<FavoriteItem>
)

data class FavoriteAddRequest(
    val anime_url: String,
    val anime_title: String,
    val anime_cover: String?,
    val provider: String?
)

// ─── MODELOS PROGRESO ─────────────────────────────────────────────────────────

data class ProgressItem(
    val id: String?,
    val anime_url: String,
    val anime_title: String,
    val anime_cover: String?,
    val provider: String?,
    val episode_num: Float,
    val episode_url: String,
    val updated_at: String?
)

data class ProgressListResponse(
    val success: Boolean,
    val data: List<ProgressItem>
)

data class ProgressAddRequest(
    val anime_url: String,
    val anime_title: String,
    val anime_cover: String?,
    val provider: String?,
    val episode_num: Float,
    val episode_url: String
)

// ─── MODELOS DE ADMINISTRACIÓN ──────────────────────────────────────────────

data class AdminStats(
    val total_users: Int,
    val new_today: Int,
    val new_this_week: Int,
    val active_last_week: Int,
    val total_banned: Int,
    val total_favorites: Int,
    val total_progress_entries: Int
)

data class AdminStatsResponse(
    val success: Boolean,
    val data: AdminStats
)

data class PaginationInfo(
    val total: Int,
    val page: Int,
    val limit: Int,
    val pages: Int
)

data class UserListWrapper(
    val users: List<UserResponse>,
    val pagination: PaginationInfo
)

data class AdminUsersResponse(
    val success: Boolean,
    val data: UserListWrapper
)

data class CreateUserRequest(
    val username: String,
    val email: String,
    val password: String,
    val role: String,
    val durationDays: Int?
)

data class EditUserRequest(
    val username: String? = null,
    val email: String? = null,
    val role: String? = null,
    val password: String? = null,
    val expires_at: String? = null
)

// ─── INTERFAZ DE API ─────────────────────────────────────────────────────────

interface ApiService {

    // ── Autenticación
    @POST("/api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("/api/auth/refresh")
    suspend fun refreshSession(): Response<AuthResponse>

    @POST("/api/auth/logout")
    suspend fun logout(): Response<GenericResponse>

    @GET("/api/auth/me")
    suspend fun getCurrentUser(): Response<AuthResponse>

    // ── Catálogo de Anime (rutas correctas del backend: /api/v1/anime/...)
    @GET("/api/v1/anime/recommendations")
    suspend fun getRecommendations(@Query("domain") domain: String? = null): Response<AnimeApiResponse>

    @GET("/api/v1/anime/search")
    suspend fun searchAnime(
        @Query("q") query: String,
        @Query("domain") domain: String? = null,
        @Query("genre") genre: String? = null
    ): Response<AnimeApiResponse>

    @GET("/api/v1/anime/info")
    suspend fun getAnimeInfo(@Query("url") url: String): Response<AnimeInfoApiResponse>

    @GET("/api/v1/anime/episode")
    suspend fun getEpisodeLinks(
        @Query("url") url: String,
        @Query("includeMega") includeMega: String = "true"
    ): Response<EpisodeLinksApiResponse>

    @GET("/api/v1/anime/genres")
    suspend fun getGenres(): Response<GenresApiResponse>

    // ── Favoritos del Usuario
    @GET("/api/user/favorites")
    suspend fun getFavorites(): Response<FavoriteListResponse>

    @POST("/api/user/favorites")
    suspend fun addFavorite(@Body request: FavoriteAddRequest): Response<GenericResponse>

    @HTTP(method = "DELETE", path = "/api/user/favorites", hasBody = true)
    suspend fun deleteFavorite(@Body request: FavoriteAddRequest): Response<GenericResponse>

    // ── Historial y Progreso del Usuario
    @GET("/api/user/progress")
    suspend fun getProgress(): Response<ProgressListResponse>

    @POST("/api/user/progress")
    suspend fun updateProgress(@Body request: ProgressAddRequest): Response<GenericResponse>

    @HTTP(method = "DELETE", path = "/api/user/progress", hasBody = true)
    suspend fun deleteProgress(@Body request: ProgressAddRequest): Response<GenericResponse>

    // ── Perfil y Contraseña
    @PATCH("/api/user/profile")
    suspend fun updateProfile(@Body request: ProfileUpdateRequest): Response<ProfileUpdateResponse>

    @PATCH("/api/user/password")
    suspend fun changePassword(@Body request: PasswordRequest): Response<GenericResponse>

    // ── Endpoints de Administración (Requieren Rol Admin)
    @GET("/api/admin/stats")
    suspend fun getAdminStats(): Response<AdminStatsResponse>

    @GET("/api/admin/users")
    suspend fun getAdminUsers(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("filter") filter: String?,
        @Query("search") search: String?
    ): Response<AdminUsersResponse>

    @POST("/api/admin/users")
    suspend fun createAdminUser(@Body request: CreateUserRequest): Response<GenericResponse>

    @PATCH("/api/admin/users/{id}")
    suspend fun editAdminUser(@Path("id") id: String, @Body request: EditUserRequest): Response<GenericResponse>

    @PATCH("/api/admin/users/{id}/ban")
    suspend fun banAdminUser(@Path("id") id: String): Response<GenericResponse>

    @PATCH("/api/admin/users/{id}/unban")
    suspend fun unbanAdminUser(@Path("id") id: String): Response<GenericResponse>

    @DELETE("/api/admin/users/{id}")
    suspend fun deleteAdminUser(@Path("id") id: String): Response<GenericResponse>
}
