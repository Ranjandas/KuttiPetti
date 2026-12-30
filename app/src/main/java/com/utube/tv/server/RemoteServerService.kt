package com.utube.tv.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.utube.tv.R
import com.utube.tv.UTubeApp

/**
 * Lightweight background Foreground Service that keeps KuttiPetti's embedded
 * Ktor Phone Remote server reachable even while kids are watching, another TV app
 * is open, or the TV screen is off in standby.
 */
class RemoteServerService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as UTubeApp
        if (!app.settings.alwaysOnServer.value) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not promote RemoteServerService to foreground: ${e.message}")
        }

        runCatching { app.remoteServer.start() }
            .onFailure { Log.e(TAG, "Failed to start EmbeddedRemoteServer", it) }

        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.i(TAG, "Foreground service timeout reached; stopping cleanly")
        stopSelf()
    }

    override fun onDestroy() {
        val app = application as UTubeApp
        if (!app.settings.alwaysOnServer.value) {
            app.remoteServer.stop()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "KuttiPetti Remote Server",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the local KuttiPetti Phone Remote reachable on home Wi-Fi"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KuttiPetti Remote")
            .setContentText("Parent remote ready on home Wi-Fi")
            .setSmallIcon(R.drawable.kuttipetti_logo)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "KuttiPettiServer"
        private const val CHANNEL_ID = "kuttipetti_remote_server"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, RemoteServerService::class.java)
            runCatching {
                context.startForegroundService(intent)
            }.onFailure { e ->
                Log.w(TAG, "startForegroundService failed, starting Ktor in-process: ${e.message}")
                (context.applicationContext as? UTubeApp)?.remoteServer?.start()
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, RemoteServerService::class.java))
            }
            (context.applicationContext as? UTubeApp)?.remoteServer?.stop()
        }
    }
}
