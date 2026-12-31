package com.utube.tv.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ProfileEntity::class,
        CategoryEntity::class,
        VideoEntity::class,
        WatchDailyEntity::class,
        VideoWatchStatsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun categoryDao(): CategoryDao
    abstract fun videoDao(): VideoDao
    abstract fun watchDailyDao(): WatchDailyDao
    abstract fun videoWatchStatsDao(): VideoWatchStatsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_watch_stats` (
                        `profileId` INTEGER NOT NULL,
                        `videoId` INTEGER NOT NULL,
                        `videoTitle` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `thumbnailPath` TEXT,
                        `watchCount` INTEGER NOT NULL,
                        `watchedSeconds` INTEGER NOT NULL,
                        `lastWatchedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        PRIMARY KEY(`profileId`, `videoId`),
                        FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_watch_stats_videoId` ON `video_watch_stats` (`videoId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_watch_stats_deletedAt` ON `video_watch_stats` (`deletedAt`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "utube.db"
                ).addMigrations(MIGRATION_1_2).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaults(getInstance(context))
                        }
                    }
                }).build().also { INSTANCE = it }
            }
        }

        private suspend fun seedDefaults(db: AppDatabase) {
            if (db.profileDao().count() == 0) {
                db.profileDao().insert(
                    ProfileEntity(name = "Kid 1", avatarEmoji = "🦊", dailyLimitMinutes = 45)
                )
                db.profileDao().insert(
                    ProfileEntity(name = "Kid 2", avatarEmoji = "🐼", dailyLimitMinutes = 45)
                )
            }
            if (db.categoryDao().count() == 0) {
                listOf("Nature", "Cartoons", "Science", "Music", "Stories").forEachIndexed { idx, name ->
                    db.categoryDao().insert(CategoryEntity(name = name, sortOrder = idx))
                }
            }
        }
    }
}
