package com.utube.tv

import android.app.Application
import android.util.Log
import com.utube.tv.data.AppDatabase
import com.utube.tv.data.AppSettings
import com.utube.tv.data.AppStorage
import com.utube.tv.download.VideoDownloadManager
import com.utube.tv.server.EmbeddedRemoteServer
import com.utube.tv.server.RemoteServerService
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

class UTubeApp : Application() {
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set
    lateinit var storage: AppStorage
        private set
    lateinit var settings: AppSettings
        private set
    lateinit var downloadManager: VideoDownloadManager
        private set
    lateinit var remoteServer: EmbeddedRemoteServer
        private set

    /**
     * In-memory per-day/app-session video play counter keyed by (profileId to videoId).
     * Automatically resets on app restart or when the calendar day changes.
     */
    private var repeatDayEpoch: Long = LocalDate.now().toEpochDay()
    private val _sessionPlayCounts = MutableStateFlow<Map<Pair<Long, Long>, Int>>(emptyMap())
    val sessionPlayCounts: StateFlow<Map<Pair<Long, Long>, Int>> = _sessionPlayCounts.asStateFlow()

    @Synchronized
    fun recordSessionPlay(profileIds: List<Long>, videoId: Long) {
        val today = LocalDate.now().toEpochDay()
        val current = if (today != repeatDayEpoch) {
            repeatDayEpoch = today
            emptyMap()
        } else {
            _sessionPlayCounts.value
        }
        val updated = current.toMutableMap()
        for (pid in profileIds) {
            val key = pid to videoId
            updated[key] = (updated[key] ?: 0) + 1
        }
        _sessionPlayCounts.value = updated
    }

    @Synchronized
    fun ensureSessionRepeatDayCurrent() {
        val today = LocalDate.now().toEpochDay()
        if (today != repeatDayEpoch) {
            repeatDayEpoch = today
            _sessionPlayCounts.value = emptyMap()
        }
    }

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        storage = AppStorage(this)
        settings = AppSettings(this)
        downloadManager = VideoDownloadManager(this, database, storage)
        remoteServer = EmbeddedRemoteServer(
            appContext = this,
            db = database,
            storage = storage,
            settings = settings,
            downloadManager = downloadManager
        )

        // Keep the Parent Remote reachable in the background if Always-On is enabled
        if (settings.alwaysOnServer.value) {
            RemoteServerService.start(this)
        }

        // Prune deleted video watch stats + orphaned thumbnails older than 30 days
        initScope.launch {
            runCatching {
                val cutoff = System.currentTimeMillis() - DELETED_STATS_RETENTION_MS
                val statsDao = database.videoWatchStatsDao()
                val expired = statsDao.getExpiredDeleted(cutoff)
                if (expired.isNotEmpty()) {
                    val thumbPaths = expired.mapNotNull { it.thumbnailPath }.distinct()
                    statsDao.deleteExpiredDeleted(cutoff)
                    for (path in thumbPaths) {
                        if (statsDao.countByThumbnailPath(path) == 0) {
                            runCatching { File(path).delete() }
                        }
                    }
                    Log.i("KuttiPetti", "Pruned ${expired.size} expired deleted video stat(s)")
                }
            }.onFailure { e ->
                Log.w("KuttiPetti", "Failed to prune expired video stats", e)
            }
        }

        // Warm up & auto-update yt-dlp off the main thread so startup stays instant
        initScope.launch {
            runCatching {
                YoutubeDL.getInstance().init(this@UTubeApp)
                FFmpeg.getInstance().init(this@UTubeApp)
                Log.i("KuttiPettiDL", "yt-dlp & ffmpeg initialized (v${downloadManager.currentYtDlpVersion()})")
                val updateStatus = downloadManager.updateYtDlp()
                Log.i("KuttiPettiDL", "yt-dlp auto-update result: $updateStatus")
            }.onFailure { e ->
                Log.e("KuttiPettiDL", "Failed to initialize/update yt-dlp", e)
            }
        }
    }

    override fun onTerminate() {
        remoteServer.stop()
        super.onTerminate()
    }

    companion object {
        private const val DELETED_STATS_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }
}
