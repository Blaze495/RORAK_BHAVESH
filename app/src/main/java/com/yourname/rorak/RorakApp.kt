package com.yourname.rorak

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.yourname.rorak.utils.Constants
import com.yourname.rorak.utils.DebugConfig

class RorakApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Initialize shared prefs
        DebugConfig.init(this)

        // Create notification channel for foreground service
        createServiceNotificationChannel()
    }

    private fun createServiceNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,   // "rorak_foreground_channel"
                "RORAK Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description = "Used for RORAK foreground location & Wi-Fi Direct service."

            val manager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }
}
