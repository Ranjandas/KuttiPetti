package com.utube.tv.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ProfileEntity::class,
        CategoryEntity::class,
        VideoEntity::class,
        WatchDailyEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun categoryDao(): CategoryDao
    abstract fun videoDao(): VideoDao
    abstract fun watchDailyDao(): WatchDailyDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "utube.db"
                ).addCallback(object : Callback() {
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
