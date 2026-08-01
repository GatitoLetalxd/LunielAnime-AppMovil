package com.example.lunielanime.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun getAllFlow(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    suspend fun getAll(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE animeUrl = :animeUrl")
    suspend fun delete(animeUrl: String)

    @Query("DELETE FROM favorites")
    suspend fun deleteAll()

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE animeUrl = :animeUrl LIMIT 1)")
    suspend fun isFavorite(animeUrl: String): Boolean
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    fun getAllFlow(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    suspend fun getAll(): List<WatchProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(progress: WatchProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(progressList: List<WatchProgressEntity>)

    @Query("DELETE FROM watch_progress WHERE animeUrl = :animeUrl")
    suspend fun delete(animeUrl: String)

    @Query("DELETE FROM watch_progress")
    suspend fun deleteAll()

    @Query("SELECT * FROM watch_progress WHERE animeUrl = :animeUrl LIMIT 1")
    suspend fun getProgressForAnime(animeUrl: String): WatchProgressEntity?
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY episodeUrl DESC")
    fun getAllFlow(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'PENDING' LIMIT 1")
    suspend fun getNextPending(): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE episodeUrl = :episodeUrl LIMIT 1")
    suspend fun getDownload(episodeUrl: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity)

    @Query("UPDATE downloads SET progress = :progress, status = :status WHERE episodeUrl = :episodeUrl")
    suspend fun updateProgress(episodeUrl: String, progress: Int, status: String)

    @Query("UPDATE downloads SET localFilePath = :filePath, status = :status, progress = 100 WHERE episodeUrl = :episodeUrl")
    suspend fun updateFilePath(episodeUrl: String, filePath: String, status: String)

    @Query("UPDATE downloads SET status = :status, failedServers = CASE WHEN failedServers IS NULL OR failedServers = '' THEN :serverName ELSE failedServers || ',' || :serverName END WHERE episodeUrl = :episodeUrl")
    suspend fun markFailedWithServer(episodeUrl: String, status: String, serverName: String)

    @Query("DELETE FROM downloads WHERE episodeUrl = :episodeUrl")
    suspend fun delete(episodeUrl: String)
}
