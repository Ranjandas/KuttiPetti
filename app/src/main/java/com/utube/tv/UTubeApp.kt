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
import kotlinx.coroutines.launch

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
}
