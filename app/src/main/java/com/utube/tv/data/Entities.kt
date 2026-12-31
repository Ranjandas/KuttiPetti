package com.utube.tv.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val avatarEmoji: String = "🦊",
    val photoPath: String? = null,
    val dailyLimitMinutes: Int = 45,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "videos",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerProfileId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("ownerProfileId"), Index("categoryName")]
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val channelName: String,
    val categoryName: String = "Nature",
    /** null = Common (visible to all kid profiles) */
    val ownerProfileId: Long? = null,
    val sourceUrl: String = "",
    val filePath: String,
    val thumbnailPath: String? = null,
    val durationSec: Long = 0,
    val qualityLabel: String = "1080p",
    val sizeBytes: Long = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_daily",
    primaryKeys = ["profileId", "dayEpoch"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WatchDailyEntity(
    val profileId: Long,
    /** LocalDate.toEpochDay() */
    val dayEpoch: Long,
    val watchedSeconds: Long = 0
)

@Entity(
    tableName = "video_watch_stats",
    primaryKeys = ["profileId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("videoId"), Index("deletedAt")]
)
data class VideoWatchStatsEntity(
    val profileId: Long,
    val videoId: Long,
    val videoTitle: String,
    val channelName: String,
    val thumbnailPath: String? = null,
    val watchCount: Int = 0,
    val watchedSeconds: Long = 0,
    val lastWatchedAt: Long = System.currentTimeMillis(),
    /** null while video exists; epoch millis when deleted (retained for 30 days) */
    val deletedAt: Long? = null
)
