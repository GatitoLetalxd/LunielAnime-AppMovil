package com.example.lunielanime.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val animeUrl: String,
    val animeTitle: String,
    val animeCover: String?,
    val provider: String?,
    val addedAt: String?
)

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val animeUrl: String,
    val animeTitle: String,
    val animeCover: String?,
    val provider: String?,
    val episodeNum: Float,
    val episodeUrl: String,
    val updatedAt: String?
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val episodeUrl: String,
    val animeTitle: String,
    val episodeTitle: String,
    val animeUrl: String,
    val localFilePath: String?,
    val progress: Int,
    val status: String, // PENDING, DOWNLOADING, COMPLETED, FAILED
    val lastServer: String? = null,
    val failedServers: String? = null
)
