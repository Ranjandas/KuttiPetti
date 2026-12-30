package com.utube.tv.server

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.utube.tv.UTubeApp

/**
 * Starts [RemoteServerService] automatically when the Google TV Streamer boots
 * or after an in-place app upgrade, if Always-On Remote Server is enabled.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val app = context.applicationContext as? UTubeApp ?: return
            if (app.settings.alwaysOnServer.value) {
                Log.i("KuttiPettiServer", "Auto-starting RemoteServerService on $action")
                RemoteServerService.start(context)
            }
        }
    }
}
