package com.example.lunielanime.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lunielanime.data.db.AppDatabase
import com.example.lunielanime.data.db.FavoriteEntity
import com.example.lunielanime.data.db.WatchProgressEntity
import com.example.lunielanime.data.network.AnimeInfo
import com.example.lunielanime.data.network.AnimeRecommendation
import com.example.lunielanime.data.network.AnimeSearchResult
import com.example.lunielanime.data.network.GenreItem
import com.example.lunielanime.data.network.RetrofitClient
import com.example.lunielanime.data.repository.AnimeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AnimeViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val animeRepository = AnimeRepository(
        RetrofitClient.getApiService(),
        db.favoriteDao(),
        db.progressDao()
    )

    private val _recommendations = MutableStateFlow<List<AnimeRecommendation>>(emptyList())
    val recommendations: StateFlow<List<AnimeRecommendation>> = _recommendations.asStateFlow()

    private val _searchResult = MutableStateFlow<List<AnimeSearchResult>>(emptyList())
    val searchResult: StateFlow<List<AnimeSearchResult>> = _searchResult.asStateFlow()

    private val _genres = MutableStateFlow<List<GenreItem>>(emptyList())
    val genres: StateFlow<List<GenreItem>> = _genres.asStateFlow()

    private val _animeInfo = MutableStateFlow<AnimeInfo?>(null)
    val animeInfo: StateFlow<AnimeInfo?> = _animeInfo.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val favorites: StateFlow<List<FavoriteEntity>> = animeRepository.favoritesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val progressList: StateFlow<List<WatchProgressEntity>> = animeRepository.progressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        loadRecommendations()
        loadGenres()
        viewModelScope.launch {
            animeRepository.syncFavorites()
            animeRepository.syncProgress()
        }
    }

    fun loadGenres() {
        viewModelScope.launch {
            animeRepository.getGenres()
                .onSuccess {
                    _genres.value = it
                }
        }
    }

    fun loadRecommendations(domain: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            animeRepository.getRecommendations(domain)
                .onSuccess {
                    _recommendations.value = it
                }
                .onFailure {
                    _error.value = it.message ?: "Error al cargar recomendaciones"
                }
            _isLoading.value = false
        }
    }

    fun searchAnime(query: String, domain: String? = null, genre: String? = null) {
        if (query.isBlank() && genre == null) {
            _searchResult.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            animeRepository.searchAnime(query, domain, genre)
                .onSuccess {
                    _searchResult.value = it
                }
                .onFailure {
                    _error.value = it.message ?: "Error al buscar anime"
                }
            _isLoading.value = false
        }
    }

    fun loadAnimeInfo(url: String) {
        viewModelScope.launch {
            _animeInfo.value = null
            _isLoading.value = true
            _error.value = null
            animeRepository.getAnimeInfo(url)
                .onSuccess {
                    _animeInfo.value = it
                }
                .onFailure {
                    _error.value = it.message ?: "Error al obtener detalles del anime"
                }
            _isLoading.value = false
        }
    }

    fun toggleFavorite(animeUrl: String, title: String, cover: String?, provider: String?) {
        viewModelScope.launch {
            val isFav = animeRepository.isFavorite(animeUrl)
            if (isFav) {
                animeRepository.removeFavorite(animeUrl)
            } else {
                animeRepository.addFavorite(animeUrl, title, cover, provider)
            }
        }
    }

    fun isAnimeFavorite(animeUrl: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(animeRepository.isFavorite(animeUrl))
        }
    }

    fun updateWatchProgress(
        animeUrl: String,
        title: String,
        cover: String?,
        provider: String?,
        episodeNum: Float,
        episodeUrl: String
    ) {
        viewModelScope.launch {
            animeRepository.updateProgress(animeUrl, title, cover, provider, episodeNum, episodeUrl)
        }
    }

    suspend fun getEpisodeLinks(url: String): Result<List<com.example.lunielanime.data.network.VideoServer>> {
        return animeRepository.getEpisodeLinks(url)
    }
}
