package com.utube.tv.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY id ASC")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: Long): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ProfileEntity): Long

    @Update
    suspend fun update(profile: ProfileEntity)

    @Delete
    suspend fun delete(profile: ProfileEntity)

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun count(): Int
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("DELETE FROM categories WHERE name = :name")
    suspend fun deleteByName(name: String)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos ORDER BY addedAt DESC")
    suspend fun getAll(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE ownerProfileId IS NULL OR ownerProfileId = :profileId ORDER BY addedAt DESC")
    fun observeForProfile(profileId: Long): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE ownerProfileId IS NULL ORDER BY addedAt DESC")
    fun observeCommon(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun getById(id: Long): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(video: VideoEntity): Long

    @Update
    suspend fun update(video: VideoEntity)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WatchDailyDao {
    @Query("SELECT * FROM watch_daily WHERE profileId = :profileId AND dayEpoch >= :sinceEpoch ORDER BY dayEpoch ASC")
    fun observeSince(profileId: Long, sinceEpoch: Long): Flow<List<WatchDailyEntity>>

    @Query("SELECT * FROM watch_daily WHERE profileId = :profileId AND dayEpoch >= :sinceEpoch ORDER BY dayEpoch ASC")
    suspend fun getSince(profileId: Long, sinceEpoch: Long): List<WatchDailyEntity>

    @Query("SELECT * FROM watch_daily WHERE dayEpoch >= :sinceEpoch")
    fun observeAllSince(sinceEpoch: Long): Flow<List<WatchDailyEntity>>

    @Query("SELECT * FROM watch_daily WHERE profileId = :profileId AND dayEpoch = :dayEpoch")
    suspend fun getForDay(profileId: Long, dayEpoch: Long): WatchDailyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchDailyEntity)

    suspend fun addSeconds(profileId: Long, dayEpoch: Long, deltaSeconds: Long) {
        if (deltaSeconds <= 0) return
        val existing = getForDay(profileId, dayEpoch)
        val total = (existing?.watchedSeconds ?: 0L) + deltaSeconds
        upsert(WatchDailyEntity(profileId = profileId, dayEpoch = dayEpoch, watchedSeconds = total))
    }
}

@Dao
interface VideoWatchStatsDao {
    @Query("SELECT * FROM video_watch_stats ORDER BY watchedSeconds DESC, watchCount DESC")
    suspend fun getAll(): List<VideoWatchStatsEntity>

    @Query("SELECT * FROM video_watch_stats WHERE profileId = :profileId ORDER BY watchedSeconds DESC, watchCount DESC")
    suspend fun getForProfile(profileId: Long): List<VideoWatchStatsEntity>

    @Query("SELECT * FROM video_watch_stats WHERE profileId = :profileId AND videoId = :videoId")
    suspend fun getEntry(profileId: Long, videoId: Long): VideoWatchStatsEntity?

    @Query("SELECT * FROM video_watch_stats WHERE videoId = :videoId")
    suspend fun getByVideoId(videoId: Long): List<VideoWatchStatsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: VideoWatchStatsEntity)

    @Query("UPDATE video_watch_stats SET deletedAt = :deletedAt WHERE videoId = :videoId")
    suspend fun markVideoDeleted(videoId: Long, deletedAt: Long)

    @Query("UPDATE video_watch_stats SET videoTitle = :title WHERE videoId = :videoId")
    suspend fun syncVideoTitle(videoId: Long, title: String)

    @Query("SELECT * FROM video_watch_stats WHERE deletedAt IS NOT NULL AND deletedAt < :cutoffMillis")
    suspend fun getExpiredDeleted(cutoffMillis: Long): List<VideoWatchStatsEntity>

    @Query("DELETE FROM video_watch_stats WHERE deletedAt IS NOT NULL AND deletedAt < :cutoffMillis")
    suspend fun deleteExpiredDeleted(cutoffMillis: Long)

    @Query("SELECT COUNT(*) FROM video_watch_stats WHERE thumbnailPath = :path")
    suspend fun countByThumbnailPath(path: String): Int

    suspend fun recordPlayStart(profileId: Long, video: VideoEntity) {
        val now = System.currentTimeMillis()
        val existing = getEntry(profileId, video.id)
        upsert(
            VideoWatchStatsEntity(
                profileId = profileId,
                videoId = video.id,
                videoTitle = video.title,
                channelName = video.channelName,
                thumbnailPath = video.thumbnailPath ?: existing?.thumbnailPath,
                watchCount = (existing?.watchCount ?: 0) + 1,
                watchedSeconds = existing?.watchedSeconds ?: 0L,
                lastWatchedAt = now,
                deletedAt = null
            )
        )
    }

    suspend fun addWatchedSeconds(profileId: Long, video: VideoEntity, deltaSeconds: Long) {
        if (deltaSeconds <= 0) return
        val now = System.currentTimeMillis()
        val existing = getEntry(profileId, video.id)
        upsert(
            VideoWatchStatsEntity(
                profileId = profileId,
                videoId = video.id,
                videoTitle = video.title,
                channelName = video.channelName,
                thumbnailPath = video.thumbnailPath ?: existing?.thumbnailPath,
                watchCount = existing?.watchCount ?: 1,
                watchedSeconds = (existing?.watchedSeconds ?: 0L) + deltaSeconds,
                lastWatchedAt = now,
                deletedAt = null
            )
        )
    }
}
